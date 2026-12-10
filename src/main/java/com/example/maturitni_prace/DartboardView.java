package com.example.maturitni_prace;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Interaktivní terč. Kliknutí na pole vyvolá {@code onDartThrown}; terč umí
 * <ul>
 *   <li>zvýraznit doporučené pole (zlatě, pulzuje; další šipky cesty slaběji),</li>
 *   <li>označit šipky zahrané v právě probíhajícím kole (modře, s číslem 1–3),</li>
 *   <li>zvýraznit pole pod myší.</li>
 * </ul>
 * Geometrie (co leží kde) je v {@link Dartboard}; tady je jen kreslení a myš.
 * Dvě vrstvy: spodní (terč) se překresluje jen při změně velikosti, horní (zvýraznění) často.
 */
public class DartboardView extends Pane {

    private static final Color DARK_SINGLE = Color.web("#14224d");
    private static final Color LIGHT_SINGLE = Color.web("#e9eefb");
    private static final Color RED = Color.web("#e63946");
    private static final Color BLUE = Color.web("#1e7bff");
    private static final Color WIRE = Color.web("#7f93c7");
    private static final Color GOLD = Color.web("#ffd166");
    private static final Color CYAN = Color.web("#4cc9f0");
    private static final Color NAVY = Color.web("#060d21");
    private static final Color LABEL = Color.web("#dce6ff");

    private final Canvas boardLayer = new Canvas();
    private final Canvas overlayLayer = new Canvas();
    private final ReadOnlyObjectWrapper<Dart> hovered = new ReadOnlyObjectWrapper<>();
    private final Timeline pulseAnimation;

    private List<Dart> thrown = List.of();
    private List<Dart> recommended = List.of();
    private int target = 0;   // cíl v tréninku přesnosti: 1–20, 25, 50; 0 = žádný
    private boolean interactive = true;
    private double phase = 0;
    private Consumer<Dart> onDartThrown = d -> {
    };

    public DartboardView() {
        getChildren().addAll(boardLayer, overlayLayer);
        setPrefSize(560, 560);
        setMinSize(240, 240);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        pulseAnimation = new Timeline(new KeyFrame(Duration.millis(45), e -> {
            phase += 0.15;
            drawOverlay();
        }));
        pulseAnimation.setCycleCount(Animation.INDEFINITE);
        // po odchodu z obrazovky (návrat do menu) animaci zastavit
        sceneProperty().addListener((obs, oldScene, newScene) -> updateAnimation());

        setOnMouseMoved(e -> updateHover(e.getX(), e.getY()));
        setOnMouseDragged(e -> updateHover(e.getX(), e.getY()));
        setOnMouseExited(e -> updateHover(Double.NaN, Double.NaN));
        setOnMousePressed(e -> {
            if (e.getButton() != MouseButton.PRIMARY || !interactive) return;
            hit(e.getX(), e.getY()).ifPresent(d -> onDartThrown.accept(d));
        });
    }

    // ------------------------------------------------------------- API

    public void setOnDartThrown(Consumer<Dart> handler) {
        this.onDartThrown = handler == null ? d -> {
        } : handler;
    }

    /** Šipky zahrané v právě probíhajícím kole. */
    public void setThrownDarts(List<Dart> darts) {
        this.thrown = List.copyOf(darts);
        drawOverlay();
    }

    /** Doporučená cesta; první šipka je zvýrazněná nejvíc. Prázdný seznam = nic nezvýrazňovat. */
    public void setRecommendation(List<Dart> route) {
        this.recommended = List.copyOf(route);
        updateAnimation();
        drawOverlay();
    }

    /**
     * Cíl pro trénink přesnosti: 1–20 zvýrazní celou výseč (single, double i triple),
     * 25 vnější bull, 50 vnitřní bull. 0 = žádný cíl.
     */
    public void setTargetNumber(int number) {
        this.target = number;
        updateAnimation();
        drawOverlay();
    }

    /** Vypnutý terč (po konci hry) nereaguje na myš. */
    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
        if (!interactive) updateHover(Double.NaN, Double.NaN);
        updateAnimation();
        drawOverlay();
    }

    /** Pole, nad kterým je právě myš (null = žádné). */
    public ReadOnlyObjectProperty<Dart> hoveredProperty() {
        return hovered.getReadOnlyProperty();
    }

    // ------------------------------------------------------------- události

    private void updateAnimation() {
        boolean needed = interactive && (!recommended.isEmpty() || target != 0) && getScene() != null;
        if (needed) {
            pulseAnimation.play();
        } else {
            pulseAnimation.stop();
        }
    }

    private void updateHover(double x, double y) {
        Dart d = (interactive && !Double.isNaN(x)) ? hit(x, y).orElse(null) : null;
        if (!Objects.equals(d, hovered.get())) {
            hovered.set(d);
            setCursor(d != null ? Cursor.HAND : Cursor.DEFAULT);
            drawOverlay();
        }
    }

    private java.util.Optional<Dart> hit(double x, double y) {
        return Dartboard.hitTest(x - getWidth() / 2, y - getHeight() / 2, radius());
    }

    /** Poloměr dvojitého pole; kolem zbývá místo na čísla a záři. */
    private double radius() {
        return Math.min(getWidth(), getHeight()) / 2 * 0.80;
    }

    // ------------------------------------------------------------- rozložení

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        double w = getWidth();
        double h = getHeight();
        if (boardLayer.getWidth() != w || boardLayer.getHeight() != h) {
            boardLayer.setWidth(w);
            boardLayer.setHeight(h);
            overlayLayer.setWidth(w);
            overlayLayer.setHeight(h);
            drawBoard();
        }
        drawOverlay();
    }

    // ------------------------------------------------------------- kreslení terče

    private void drawBoard() {
        double w = getWidth();
        double h = getHeight();
        GraphicsContext g = boardLayer.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        if (w <= 0 || h <= 0) return;
        double cx = w / 2;
        double cy = h / 2;
        double r = radius();

        // podklad pod čísly
        g.setFill(NAVY);
        g.fillOval(cx - r * 1.24, cy - r * 1.24, r * 2.48, r * 2.48);
        g.setStroke(Color.web("#78a0ff", 0.35));
        g.setLineWidth(1.5);
        g.strokeOval(cx - r * 1.24, cy - r * 1.24, r * 2.48, r * 2.48);

        // výseče
        g.setStroke(WIRE);
        g.setLineWidth(Math.max(1, r * 0.004));
        for (int i = 0; i < 20; i++) {
            boolean even = i % 2 == 0;
            Color single = even ? DARK_SINGLE : LIGHT_SINGLE;
            Color ring = even ? RED : BLUE;
            fillSector(g, cx, cy, r, i, Dartboard.DOUBLE_INNER, Dartboard.DOUBLE_OUTER, ring);
            fillSector(g, cx, cy, r, i, Dartboard.TRIPLE_OUTER, Dartboard.DOUBLE_INNER, single);
            fillSector(g, cx, cy, r, i, Dartboard.TRIPLE_INNER, Dartboard.TRIPLE_OUTER, ring);
            fillSector(g, cx, cy, r, i, Dartboard.OUTER_BULL_R, Dartboard.TRIPLE_INNER, single);
        }

        // bull
        double ob = Dartboard.OUTER_BULL_R * r;
        g.setFill(BLUE);
        g.fillOval(cx - ob, cy - ob, 2 * ob, 2 * ob);
        g.strokeOval(cx - ob, cy - ob, 2 * ob, 2 * ob);
        double b = Dartboard.BULL_R * r;
        g.setFill(RED);
        g.fillOval(cx - b, cy - b, 2 * b, 2 * b);
        g.strokeOval(cx - b, cy - b, 2 * b, 2 * b);

        // čísla
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, Math.max(11, r * 0.10)));
        g.setFill(LABEL);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        for (int i = 0; i < 20; i++) {
            double a = Math.toRadians(i * 18);
            g.fillText(String.valueOf(Dartboard.ORDER[i]), cx + r * 1.11 * Math.sin(a), cy - r * 1.11 * Math.cos(a));
        }

        // okraj
        g.setStroke(Color.web("#4cc9f0", 0.55));
        g.setLineWidth(2);
        g.strokeOval(cx - r, cy - r, 2 * r, 2 * r);
    }

    private static void fillSector(GraphicsContext g, double cx, double cy, double r,
                                   int index, double r1, double r2, Color fill) {
        double[][] p = sector(cx, cy, r, index, r1, r2);
        g.setFill(fill);
        g.fillPolygon(p[0], p[1], p[0].length);
        g.strokePolygon(p[0], p[1], p[0].length);
    }

    /** Mnohoúhelník aproximující výseč číslo {@code index} mezi relativními poloměry r1 a r2. */
    private static double[][] sector(double cx, double cy, double r, int index, double r1, double r2) {
        int steps = 8;
        double a1 = Math.toRadians(index * 18 - 9);
        double a2 = Math.toRadians(index * 18 + 9);
        double[] xs = new double[(steps + 1) * 2];
        double[] ys = new double[(steps + 1) * 2];
        for (int k = 0; k <= steps; k++) {
            double a = a1 + (a2 - a1) * k / steps;
            xs[k] = cx + r2 * r * Math.sin(a);
            ys[k] = cy - r2 * r * Math.cos(a);
        }
        for (int k = 0; k <= steps; k++) {
            double a = a2 - (a2 - a1) * k / steps;
            xs[steps + 1 + k] = cx + r1 * r * Math.sin(a);
            ys[steps + 1 + k] = cy - r1 * r * Math.cos(a);
        }
        return new double[][]{xs, ys};
    }

    // ------------------------------------------------------------- kreslení zvýraznění

    private void drawOverlay() {
        double w = getWidth();
        double h = getHeight();
        GraphicsContext g = overlayLayer.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        if (w <= 0 || h <= 0) return;
        double cx = w / 2;
        double cy = h / 2;
        double r = radius();
        double pulse = interactive ? (Math.sin(phase) + 1) / 2 : 0;

        // doporučená cesta: další šipky slabě, první silně a pulzující
        for (int i = recommended.size() - 1; i >= 1; i--) {
            paintField(g, cx, cy, r, recommended.get(i), alpha(GOLD, 0.16), alpha(GOLD, 0.55), 1.5);
        }
        if (!recommended.isEmpty() && interactive) {
            g.setEffect(new DropShadow(r * 0.05, alpha(GOLD, 0.9)));
            paintField(g, cx, cy, r, recommended.get(0), alpha(GOLD, 0.28 + 0.30 * pulse), GOLD,
                    Math.max(2.5, r * 0.012));
            g.setEffect(null);
        }

        // cíl tréninku přesnosti: celá výseč (nebo bull) pulzuje zlatě
        if (target != 0 && interactive) {
            g.setEffect(new DropShadow(r * 0.05, alpha(GOLD, 0.9)));
            paintTarget(g, cx, cy, r, alpha(GOLD, 0.28 + 0.30 * pulse), GOLD, Math.max(2.5, r * 0.012));
            g.setEffect(null);
        }

        // pole pod myší
        Dart hover = hovered.get();
        if (hover != null && interactive) {
            paintField(g, cx, cy, r, hover, alpha(Color.WHITE, 0.22), alpha(Color.WHITE, 0.9), 1.5);
        }

        // zahrané šipky: pole + číslované značky
        for (Dart d : thrown) {
            paintField(g, cx, cy, r, d, alpha(CYAN, 0.30), CYAN, 2.5);
        }
        double mr = Math.max(10, r * 0.045);
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, mr * 1.1));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        for (int i = 0; i < thrown.size(); i++) {
            Dart d = thrown.get(i);
            if (d.isMiss()) continue;
            int duplicates = 0;
            for (int j = 0; j < i; j++) {
                if (thrown.get(j).equals(d)) duplicates++;
            }
            double[] p = Dartboard.markerPosition(d, cx, cy, r);
            double px = p[0] + duplicates * mr * 1.3;
            double py = p[1] + duplicates * mr * 0.5;
            g.setFill(CYAN);
            g.fillOval(px - mr, py - mr, 2 * mr, 2 * mr);
            g.setStroke(Color.WHITE);
            g.setLineWidth(2);
            g.strokeOval(px - mr, py - mr, 2 * mr, 2 * mr);
            g.setFill(NAVY);
            g.fillText(String.valueOf(i + 1), px, py);
        }
    }

    /** Vybarví cíl tréninku: celou výseč od bullu po okraj, nebo jeden z bullů. */
    private void paintTarget(GraphicsContext g, double cx, double cy, double r,
                             Color fill, Color stroke, double lineWidth) {
        if (target == 50) {
            paintField(g, cx, cy, r, Dart.BULL, fill, stroke, lineWidth);
        } else if (target == 25) {
            paintField(g, cx, cy, r, Dart.OUTER_BULL, fill, stroke, lineWidth);
        } else {
            double[][] p = sector(cx, cy, r, Dartboard.indexOf(target),
                    Dartboard.OUTER_BULL_R, Dartboard.DOUBLE_OUTER);
            g.setFill(fill);
            g.setStroke(stroke);
            g.setLineWidth(lineWidth);
            g.fillPolygon(p[0], p[1], p[0].length);
            g.strokePolygon(p[0], p[1], p[0].length);
        }
    }

    /** Vybarví a obrysuje pole terče odpovídající šipce. */
    private static void paintField(GraphicsContext g, double cx, double cy, double r,
                                   Dart d, Color fill, Color stroke, double lineWidth) {
        if (d.isMiss()) return;
        g.setFill(fill);
        g.setStroke(stroke);
        g.setLineWidth(lineWidth);

        if (d.number() == 25) {
            if (d.multiplier() == 2) {
                double br = Dartboard.BULL_R * r;
                g.fillOval(cx - br, cy - br, 2 * br, 2 * br);
                g.strokeOval(cx - br, cy - br, 2 * br, 2 * br);
            } else {
                double in = Dartboard.BULL_R * r;
                double out = Dartboard.OUTER_BULL_R * r;
                fillRing(g, cx, cy, in, out);
                g.strokeOval(cx - out, cy - out, 2 * out, 2 * out);
                g.strokeOval(cx - in, cy - in, 2 * in, 2 * in);
            }
            return;
        }

        int index = Dartboard.indexOf(d.number());
        for (double[] ring : Dartboard.rings(d)) {
            double[][] p = sector(cx, cy, r, index, ring[0], ring[1]);
            g.fillPolygon(p[0], p[1], p[0].length);
            g.strokePolygon(p[0], p[1], p[0].length);
        }
    }

    /** Mezikruží jako jeden mnohoúhelník (vnější kruh a vnitřní kruh v opačném směru). */
    private static void fillRing(GraphicsContext g, double cx, double cy, double rIn, double rOut) {
        int n = 48;
        double[] xs = new double[(n + 1) * 2];
        double[] ys = new double[(n + 1) * 2];
        for (int k = 0; k <= n; k++) {
            double a = 2 * Math.PI * k / n;
            xs[k] = cx + rOut * Math.sin(a);
            ys[k] = cy - rOut * Math.cos(a);
        }
        for (int k = 0; k <= n; k++) {
            double a = 2 * Math.PI * (n - k) / n;
            xs[n + 1 + k] = cx + rIn * Math.sin(a);
            ys[n + 1 + k] = cy - rIn * Math.cos(a);
        }
        g.fillPolygon(xs, ys, xs.length);
    }

    private static Color alpha(Color c, double a) {
        return Color.color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(1, a)));
    }
}
