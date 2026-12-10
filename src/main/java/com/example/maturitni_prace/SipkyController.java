package com.example.maturitni_prace;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Obrazovka hry Šipky. Pravidla a stav hry jsou v {@link DartsGame} (121 / 301 / 501)
 * a {@link AccuracyGame} (trénink přesnosti), kreslení terče v {@link DartboardView};
 * tady je jen propojení s UI. Běží vždy právě jedna z her – ta druhá je {@code null}.
 */
public class SipkyController {

    private static final int MAX_PLAYERS = 8;
    private static final String MODE_ACCURACY = "Trénink přesnosti";
    private static final String BOARD_HINT = "Klikni na pole terče, kam šipka dopadla";
    private static final String BOARD_HINT_ACCURACY = "Zasáhni zlatě zvýrazněné pole";
    private static final String[] SLOT_STYLES = {
            "ng-dart-slot-filled", "ng-dart-slot-active", "ng-dart-slot-hit", "ng-dart-slot-miss"};

    @FXML
    private Label titleLabel, currentLabel, attemptsLabel, checkoutsLabel, infoLabel, roundLabel,
            remainingLabel, avgLabel, lastLabel, lastDartsLabel, adviceCaptionLabel, adviceLabel,
            boardHintLabel, dartSlot1, dartSlot2, dartSlot3, avgCaptionLabel, lastCaptionLabel;
    @FXML
    private HBox checkoutsBox, gameBox, roundsBox;
    @FXML
    private FlowPane othersBox;
    @FXML
    private VBox setupBox, adviceBox, manualBox;
    @FXML
    private TextField nameField, scoreField;
    @FXML
    private ListView<String> playerList;
    @FXML
    private ComboBox<String> modeBox;
    @FXML
    private ComboBox<Integer> roundsCombo;
    @FXML
    private DartboardView board;

    private final List<String> players = new ArrayList<>();
    private Label[] dartSlots;
    private DartsGame game;          // režimy 121 / 301 / 501
    private AccuracyGame accuracy;   // trénink přesnosti
    private String idleHint = BOARD_HINT;

    @FXML
    private void initialize() {
        modeBox.setItems(FXCollections.observableArrayList("121", "301", "501", MODE_ACCURACY));
        modeBox.setValue("301");
        roundsCombo.setItems(FXCollections.observableArrayList(3, 5, 10, 15, 20, 30, 50));
        roundsCombo.setValue(10);
        modeBox.valueProperty().addListener((obs, old, mode) -> updateRoundsVisibility());
        updateRoundsVisibility();

        dartSlots = new Label[]{dartSlot1, dartSlot2, dartSlot3};
        board.setOnDartThrown(this::onDartThrown);
        board.hoveredProperty().addListener((obs, old, d) -> {
            if (d == null) {
                boardHintLabel.setText(idleHint);
            } else {
                boardHintLabel.setText(accuracy != null ? d.label() : d.label() + "  ·  " + d.score() + " b.");
            }
        });

        showSetup();
    }

    private boolean isAccuracySelected() {
        return MODE_ACCURACY.equals(modeBox.getValue());
    }

    /** Počet kol se nabízí jen u tréninku přesnosti. */
    private void updateRoundsVisibility() {
        boolean acc = isAccuracySelected();
        roundsBox.setVisible(acc);
        roundsBox.setManaged(acc);
    }

    // ------------------------------------------------------------ nastavení hry

    @FXML
    private void onBack() {
        MainApplication.showMenu();
    }

    @FXML
    private void onAddPlayer() {
        String n = nameField.getText().trim();
        if (n.isEmpty()) return;
        if (players.size() >= MAX_PLAYERS) {
            new Alert(Alert.AlertType.WARNING, "Maximální počet hráčů je " + MAX_PLAYERS + ".").showAndWait();
            return;
        }
        players.add(n);
        playerList.getItems().setAll(players);
        nameField.clear();
    }

    @FXML
    private void onRemovePlayer() {
        int i = playerList.getSelectionModel().getSelectedIndex();
        if (i >= 0) {
            players.remove(i);
            playerList.getItems().setAll(players);
        }
    }

    @FXML
    private void onStart() {
        if (players.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Přidej alespoň jednoho hráče.").showAndWait();
            return;
        }

        if (isAccuracySelected()) {
            int rounds = roundsCombo.getValue();
            game = null;
            accuracy = new AccuracyGame(players, rounds);
            titleLabel.setText("🎯 Šipky – přesnost (" + rounds + " kol)");
        } else {
            int start = Integer.parseInt(modeBox.getValue());
            accuracy = null;
            game = new DartsGame(players, start);
            titleLabel.setText("🎯 Šipky – " + start);
        }

        setInfoError("");
        scoreField.clear();
        setupBox.setVisible(false);
        setupBox.setManaged(false);
        gameBox.setVisible(true);
        gameBox.setManaged(true);
        refresh();
        scoreField.requestFocus();
    }

    @FXML
    private void onNewGame() {
        showSetup();
    }

    // ------------------------------------------------------------ zadávání

    /** Kliknutí na terč = jedna šipka. */
    private void onDartThrown(Dart dart) {
        if (accuracy != null) {
            onAccuracyThrow(dart);
            return;
        }
        if (game == null || game.isFinished()) return;
        handleOutcome(game.throwDart(dart));
    }

    /** Tlačítko "Mimo terč". */
    @FXML
    private void onMiss() {
        onDartThrown(Dart.MISS);
    }

    /** Ruční zadání součtu celého kola (jen 121 / 301 / 501). */
    @FXML
    private void onSubmit() {
        if (accuracy != null || game == null || game.isFinished()) return;
        if (!game.getTurnDarts().isEmpty()) {
            setInfoError("Kolo je rozehrané šipkami – dokonči ho na terči, nebo dej Zpět.");
            return;
        }

        int score;
        try {
            score = Integer.parseInt(scoreField.getText().trim());
        } catch (NumberFormatException ex) {
            setInfoError("Zadej celé číslo.");
            return;
        }
        if (score < 0 || score > DartsGame.MAX_TURN_SCORE) {
            setInfoError("Za jedno kolo lze získat 0–180 bodů.");
            return;
        }
        if (!DartsGame.isPossibleTurnScore(score)) {
            setInfoError("Takové skóre nelze třemi šipkami hodit.");
            return;
        }

        scoreField.clear();
        handleOutcome(game.submitScore(score));
    }

    @FXML
    private void onUndo() {
        boolean undone = accuracy != null ? accuracy.undo() : (game != null && game.undo());
        if (!undone) return;
        setInfoError("");
        refresh();
        scoreField.requestFocus();
    }

    private void handleOutcome(DartsGame.Outcome outcome) {
        DartsPlayer p = outcome.player();
        switch (outcome.type()) {
            case BUST -> setInfoError(p.getName() + " přehodil – kolo se nezapočítává.");
            case RESET_121 -> setInfoError(p.getName() + " nestihl 121 na 3 pokusy – začíná znovu od 121!");
            case CHECKOUT_121 -> setInfoSuccess("🎯 " + p.getName() + " zavřel 121! (Zavřeno: " + p.getCheckouts() + "×)");
            case NEXT_PLAYER -> {
                String darts = p.getLastDartsText();
                if (darts.isEmpty()) {
                    setInfoError("");
                } else {
                    setInfoSuccess(p.getName() + ": " + p.getLastScore() + " b. (" + darts + ")");
                }
            }
            case CONTINUE, WIN -> setInfoError("");
        }

        refresh();

        if (outcome.type() == DartsGame.Type.WIN) {
            new Alert(Alert.AlertType.INFORMATION,
                    "Vyhrál " + p.getName() + " za " + p.getTurns() + " kol! 🎉").showAndWait();
            return;
        }
        scoreField.requestFocus();
    }

    /** Šipka v tréninku přesnosti: zásah = bod, minutí = jen nový cíl. */
    private void onAccuracyThrow(Dart dart) {
        if (accuracy.isFinished()) return;

        AccuracyGame.Throw t = accuracy.throwDart(dart);
        String who = accuracy.getPlayers().get(t.playerIndex()).getName();
        if (t.hit()) {
            setInfoSuccess("✔ " + who + " trefil " + targetText(t.target()) + "!  +1 bod");
        } else {
            setInfoError("✘ " + who + " netrefil " + targetText(t.target()) + " (hod: " + dart.label() + ")");
        }

        refresh();
        if (accuracy.isFinished()) {
            showAccuracyResult();
        }
    }

    private static String targetText(int target) {
        return target == 50 ? "Bull (50)" : String.valueOf(target);
    }

    private void showAccuracyResult() {
        List<AccuracyGame.PlayerStats> ranking = accuracy.getPlayers().stream()
                .sorted(Comparator.comparingInt(AccuracyGame.PlayerStats::getHits).reversed())
                .toList();

        StringBuilder sb = new StringBuilder();
        if (ranking.size() == 1) {
            sb.append("Hotovo! 🎉\n\n");
        } else {
            List<AccuracyGame.PlayerStats> winners = accuracy.getWinners();
            if (winners.size() == 1) {
                sb.append("Vyhrál ").append(winners.get(0).getName()).append("! 🎉\n\n");
            } else {
                sb.append("Remíza: ")
                        .append(winners.stream().map(AccuracyGame.PlayerStats::getName).collect(Collectors.joining(", ")))
                        .append("\n\n");
            }
        }
        for (int i = 0; i < ranking.size(); i++) {
            AccuracyGame.PlayerStats p = ranking.get(i);
            sb.append(i + 1).append(". ").append(p.getName())
                    .append(" – ").append(p.getHits()).append(" b. z ").append(p.getThrows())
                    .append(" hodů (").append(p.getPercentText()).append(")\n");
        }
        new Alert(Alert.AlertType.INFORMATION, sb.toString().trim()).showAndWait();
    }

    // ------------------------------------------------------------ zobrazení

    private void setInfoError(String msg) {
        infoLabel.getStyleClass().remove("ng-info-success");
        infoLabel.setText(msg);
    }

    private void setInfoSuccess(String msg) {
        if (!infoLabel.getStyleClass().contains("ng-info-success")) {
            infoLabel.getStyleClass().add("ng-info-success");
        }
        infoLabel.setText(msg);
    }

    private void setIdleHint(String hint) {
        idleHint = hint;
        if (board.hoveredProperty().get() == null) {
            boardHintLabel.setText(hint);
        }
    }

    private void showSetup() {
        game = null;
        accuracy = null;
        titleLabel.setText("🎯 Šipky – nová hra");
        board.setThrownDarts(List.of());
        board.setRecommendation(List.of());
        board.setTargetNumber(0);
        board.setInteractive(false);
        gameBox.setVisible(false);
        gameBox.setManaged(false);
        setupBox.setVisible(true);
        setupBox.setManaged(true);
    }

    private void refresh() {
        if (accuracy != null) {
            refreshAccuracy();
        } else {
            refreshDarts();
        }
    }

    // ---- 121 / 301 / 501

    private void refreshDarts() {
        DartsPlayer r = game.getCurrent();
        boolean is121 = game.is121();
        boolean finished = game.isFinished();

        manualBox.setVisible(true);
        manualBox.setManaged(true);
        avgCaptionLabel.setText("Průměr");
        lastCaptionLabel.setText("Poslední hod");
        setIdleHint(BOARD_HINT);

        roundLabel.setText("Kolo: " + game.getRound());
        currentLabel.setText(finished ? "Vyhrál " + r.getName() : r.getName());
        remainingLabel.setText(String.valueOf(game.getRemainingNow()));
        avgLabel.setText(r.average());
        lastLabel.setText(r.getTurns() == 0 ? "-" : String.valueOf(r.getLastScore()));
        lastDartsLabel.setText(r.getLastDartsText());

        // počítadlo zavření nad políčkem pro skóre (režim 121)
        checkoutsBox.setVisible(is121);
        checkoutsBox.setManaged(is121);
        if (is121) {
            checkoutsLabel.setText(r.getCheckouts() + "×");
        }

        // ukazatel pokusů pro režim 121
        attemptsLabel.setVisible(is121 && !finished);
        attemptsLabel.setManaged(is121 && !finished);
        if (is121 && !finished) {
            int currentAttempt = r.getAttempts() + 1;
            if (currentAttempt == DartsGame.ATTEMPTS_121) {
                attemptsLabel.setText("Pokus: 3 / 3 (poslední!)");
                attemptsLabel.setStyle("-fx-text-fill: #ff758f; -fx-border-color: rgba(255, 117, 143, 0.55); -fx-background-color: rgba(255, 117, 143, 0.16);");
            } else {
                attemptsLabel.setText("Pokus: " + currentAttempt + " / 3");
                attemptsLabel.setStyle("");
            }
        }

        List<String> others = new ArrayList<>();
        List<String> scores = new ArrayList<>();
        List<DartsPlayer> all = game.getPlayers();
        for (int i = 1; i < all.size(); i++) {
            DartsPlayer o = all.get((game.getCurrentIndex() + i) % all.size());
            others.add(is121
                    ? o.getName() + " (" + (o.getAttempts() + 1) + "/3) ·  " + o.getCheckouts() + "×"
                    : o.getName());
            scores.add(String.valueOf(o.getRemaining()));
        }
        fillOthers(others, scores);

        List<Dart> thrown = game.getTurnDarts();
        fillSlots(thrown, null, !finished);

        // doporučení (text vlevo + zlaté pole na terči) a zahrané šipky na terči
        CheckoutAdvisor.Advice advice = game.advise();
        adviceBox.setVisible(!finished);
        adviceBox.setManaged(!finished);
        adviceCaptionLabel.setText(advice.finishing() ? "Cesta na finiš" : "Doporučený hod");
        adviceLabel.setText(advice.route().isEmpty()
                ? "-"
                : advice.route().stream().map(Dart::label).collect(Collectors.joining(" → ")));

        board.setInteractive(!finished);
        board.setThrownDarts(thrown);
        board.setTargetNumber(0);
        board.setRecommendation(advice.route());
    }

    // ---- trénink přesnosti

    private void refreshAccuracy() {
        boolean finished = accuracy.isFinished();
        AccuracyGame.PlayerStats p = accuracy.getCurrent();

        // v přesnosti není ruční zadání součtu, doporučení ani počítadlo 121
        manualBox.setVisible(false);
        manualBox.setManaged(false);
        adviceBox.setVisible(false);
        adviceBox.setManaged(false);
        checkoutsBox.setVisible(false);
        checkoutsBox.setManaged(false);
        setIdleHint(BOARD_HINT_ACCURACY);

        roundLabel.setText("Kolo: " + accuracy.getRound() + " / " + accuracy.getRounds());
        currentLabel.setText(finished ? "Konec hry" : p.getName());
        remainingLabel.setText(finished ? "–" : String.valueOf(accuracy.getTarget()));

        attemptsLabel.setVisible(!finished);
        attemptsLabel.setManaged(!finished);
        attemptsLabel.setStyle("");
        attemptsLabel.setText("Šipka " + (accuracy.getDartInTurn() + 1) + " / " + AccuracyGame.DARTS_PER_TURN);

        // body vedle procentuální úspěšnosti
        avgCaptionLabel.setText("Body");
        avgLabel.setText(String.valueOf(p.getHits()));
        lastCaptionLabel.setText("Úspěšnost");
        lastLabel.setText(p.getPercentText());
        lastDartsLabel.setText(p.getThrows() == 0 ? "" : p.getHits() + " / " + p.getThrows() + " hodů");

        List<String> others = new ArrayList<>();
        List<String> scores = new ArrayList<>();
        List<AccuracyGame.PlayerStats> all = accuracy.getPlayers();
        for (int i = 1; i < all.size(); i++) {
            AccuracyGame.PlayerStats o = all.get((accuracy.getCurrentIndex() + i) % all.size());
            others.add(o.getName() + " · " + o.getPercentText());
            scores.add(String.valueOf(o.getHits()));
        }
        fillOthers(others, scores);

        List<AccuracyGame.Throw> turn = accuracy.getTurnThrows();
        fillSlots(turn.stream().map(AccuracyGame.Throw::dart).toList(),
                turn.stream().map(AccuracyGame.Throw::hit).toList(), !finished);

        board.setInteractive(!finished);
        board.setThrownDarts(turn.stream().map(AccuracyGame.Throw::dart).toList());
        board.setRecommendation(List.of());
        board.setTargetNumber(finished ? 0 : accuracy.getTarget());
    }

    // ---- společné

    /** Kartičky ostatních hráčů v pořadí, v jakém půjdou na řadu. */
    private void fillOthers(List<String> headers, List<String> scores) {
        othersBox.getChildren().clear();
        for (int i = 0; i < headers.size(); i++) {
            Label name = new Label(headers.get(i));
            Label score = new Label(scores.get(i));
            name.getStyleClass().add("ng-other-name");
            score.getStyleClass().add("ng-other-score");

            VBox box = new VBox(2, name, score);
            box.setAlignment(Pos.CENTER);
            box.getStyleClass().add("ng-other-card");
            othersBox.getChildren().add(box);
        }
        boolean hasOthers = !headers.isEmpty();
        othersBox.setVisible(hasOthers);
        othersBox.setManaged(hasOthers);
    }

    /**
     * Tři políčka se šipkami aktuálního kola. Pokud je zadáno {@code hits},
     * zbarví se zásah zeleně a minutí červeně (trénink přesnosti).
     */
    private void fillSlots(List<Dart> darts, List<Boolean> hits, boolean showActive) {
        for (int i = 0; i < dartSlots.length; i++) {
            Label slot = dartSlots[i];
            slot.getStyleClass().removeAll(SLOT_STYLES);
            if (i < darts.size()) {
                slot.setText(darts.get(i).label());
                slot.getStyleClass().add("ng-dart-slot-filled");
                if (hits != null) {
                    slot.getStyleClass().add(hits.get(i) ? "ng-dart-slot-hit" : "ng-dart-slot-miss");
                }
            } else {
                slot.setText("–");
                if (i == darts.size() && showActive) {
                    slot.getStyleClass().add("ng-dart-slot-active");
                }
            }
        }
    }
}
