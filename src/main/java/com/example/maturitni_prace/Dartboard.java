package com.example.maturitni_prace;

import java.util.Optional;

/**
 * Čistá geometrie terče (bez JavaFX) – převod kliknutí na šipku a naopak.
 * Všechny poloměry jsou relativní: vnější okraj dvojitého pole = 1.0.
 * Úhly se měří ve stupních po směru hodinových ručiček od vrcholu (pole 20).
 * Rozměry jsou pro snazší klikání mírně zvětšené oproti oficiálnímu terči.
 */
public final class Dartboard {

    private Dartboard() {
    }

    /** Čísla na terči po směru hodinových ručiček od vrcholu. */
    public static final int[] ORDER = {20, 1, 18, 4, 13, 6, 10, 15, 2, 17, 3, 19, 7, 16, 8, 11, 14, 9, 12, 5};

    public static final double BULL_R = 0.06;
    public static final double OUTER_BULL_R = 0.14;
    public static final double TRIPLE_INNER = 0.52;
    public static final double TRIPLE_OUTER = 0.62;
    public static final double DOUBLE_INNER = 0.90;
    public static final double DOUBLE_OUTER = 1.0;

    /** Pozice čísla v {@link #ORDER} (0 = nahoře). */
    public static int indexOf(int number) {
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i] == number) return i;
        }
        throw new IllegalArgumentException("Na terči není číslo " + number);
    }

    /** Číslo výseče v daném směru od středu (dx doprava, dy dolů – souřadnice obrazovky). */
    public static int numberAt(double dx, double dy) {
        double deg = Math.toDegrees(Math.atan2(dx, -dy));
        if (deg < 0) deg += 360;
        int idx = (int) Math.floor(((deg + 9) % 360) / 18);
        return ORDER[idx];
    }

    /**
     * Která šipka leží na bodě [dx, dy] vůči středu terče o poloměru {@code radius}?
     * Prázdný výsledek = bod je mimo terč.
     */
    public static Optional<Dart> hitTest(double dx, double dy, double radius) {
        if (radius <= 0) return Optional.empty();
        double r = Math.hypot(dx, dy) / radius;
        if (r > DOUBLE_OUTER) return Optional.empty();
        if (r <= BULL_R) return Optional.of(Dart.BULL);
        if (r <= OUTER_BULL_R) return Optional.of(Dart.OUTER_BULL);

        int number = numberAt(dx, dy);
        if (r >= DOUBLE_INNER) return Optional.of(Dart.dbl(number));
        if (r >= TRIPLE_INNER && r <= TRIPLE_OUTER) return Optional.of(Dart.triple(number));
        return Optional.of(Dart.single(number));
    }

    /**
     * Mezikruží (vnitřní, vnější poloměr) tvořící pole se šipkou 1–20.
     * Single má dvě části (před a za trojitým polem).
     */
    public static double[][] rings(Dart d) {
        return switch (d.multiplier()) {
            case 3 -> new double[][]{{TRIPLE_INNER, TRIPLE_OUTER}};
            case 2 -> new double[][]{{DOUBLE_INNER, DOUBLE_OUTER}};
            default -> new double[][]{{OUTER_BULL_R, TRIPLE_INNER}, {TRIPLE_OUTER, DOUBLE_INNER}};
        };
    }

    /** Střed pole, kam se kreslí značka zahrané šipky. Pro Mimo vrací střed terče. */
    public static double[] markerPosition(Dart d, double cx, double cy, double radius) {
        double rr;
        double angle = 0;
        if (d.isMiss()) {
            rr = 0;
        } else if (d.number() == 25) {
            rr = d.multiplier() == 2 ? 0 : (BULL_R + OUTER_BULL_R) / 2;
        } else {
            angle = indexOf(d.number()) * 18.0;
            rr = switch (d.multiplier()) {
                case 3 -> (TRIPLE_INNER + TRIPLE_OUTER) / 2;
                case 2 -> (DOUBLE_INNER + DOUBLE_OUTER) / 2;
                default -> (TRIPLE_OUTER + DOUBLE_INNER) / 2;
            };
        }
        double a = Math.toRadians(angle);
        return new double[]{cx + rr * radius * Math.sin(a), cy - rr * radius * Math.cos(a)};
    }
}
