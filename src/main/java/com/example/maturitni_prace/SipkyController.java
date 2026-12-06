package com.example.maturitni_prace;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Obrazovka hry Šipky. Pravidla a stav hry jsou v {@link DartsGame},
 * kreslení terče v {@link DartboardView}; tady je jen propojení s UI.
 */
public class SipkyController {

    private static final int MAX_PLAYERS = 8;
    private static final String BOARD_HINT = "Klikni na pole terče, kam šipka dopadla";

    @FXML
    private Label titleLabel, currentLabel, attemptsLabel, checkoutsLabel, infoLabel, roundLabel,
            remainingLabel, avgLabel, lastLabel, lastDartsLabel, adviceCaptionLabel, adviceLabel,
            boardHintLabel, dartSlot1, dartSlot2, dartSlot3;
    @FXML
    private HBox checkoutsBox, gameBox;
    @FXML
    private FlowPane othersBox;
    @FXML
    private VBox setupBox, adviceBox;
    @FXML
    private TextField nameField, scoreField;
    @FXML
    private ListView<String> playerList;
    @FXML
    private ComboBox<Integer> modeBox;
    @FXML
    private DartboardView board;

    private final List<String> players = new ArrayList<>();
    private Label[] dartSlots;
    private DartsGame game;

    @FXML
    private void initialize() {
        modeBox.setItems(FXCollections.observableArrayList(121, 301, 501));
        modeBox.setValue(301);

        dartSlots = new Label[]{dartSlot1, dartSlot2, dartSlot3};
        board.setOnDartThrown(this::onDartThrown);
        board.hoveredProperty().addListener((obs, old, d) ->
                boardHintLabel.setText(d == null ? BOARD_HINT : d.label() + "  ·  " + d.score() + " b."));

        showSetup();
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
        int start = modeBox.getValue();
        game = new DartsGame(players, start);

        setInfoError("");
        scoreField.clear();
        titleLabel.setText("🎯 Šipky – " + start);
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

    // ------------------------------------------------------------ zadávání kol

    /** Kliknutí na terč = jedna šipka. */
    private void onDartThrown(Dart dart) {
        if (game == null || game.isFinished()) return;
        handleOutcome(game.throwDart(dart));
    }

    /** Tlačítko "Mimo terč". */
    @FXML
    private void onMiss() {
        onDartThrown(Dart.MISS);
    }

    /** Ruční zadání součtu celého kola. */
    @FXML
    private void onSubmit() {
        if (game == null || game.isFinished()) return;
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
        if (game == null || !game.undo()) return;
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

    private void showSetup() {
        game = null;
        titleLabel.setText("🎯 Šipky – nová hra");
        board.setThrownDarts(List.of());
        board.setRecommendation(List.of());
        board.setInteractive(false);
        gameBox.setVisible(false);
        gameBox.setManaged(false);
        setupBox.setVisible(true);
        setupBox.setManaged(true);
    }

    private void refresh() {
        DartsPlayer r = game.getCurrent();
        boolean is121 = game.is121();
        boolean finished = game.isFinished();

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

        refreshOthers(is121);
        refreshDartSlots();
        refreshAdviceAndBoard();
    }

    /** Ostatní hráči v pořadí, v jakém půjdou na řadu. */
    private void refreshOthers(boolean is121) {
        List<DartsPlayer> all = game.getPlayers();
        int current = game.getCurrentIndex();
        othersBox.getChildren().clear();
        for (int i = 1; i < all.size(); i++) {
            DartsPlayer o = all.get((current + i) % all.size());
            String headerText = is121
                    ? o.getName() + " (" + (o.getAttempts() + 1) + "/3) ·  " + o.getCheckouts() + "×"
                    : o.getName();
            Label name = new Label(headerText);
            Label rem = new Label(String.valueOf(o.getRemaining()));
            name.getStyleClass().add("ng-other-name");
            rem.getStyleClass().add("ng-other-score");

            VBox box = new VBox(2, name, rem);
            box.setAlignment(Pos.CENTER);
            box.getStyleClass().add("ng-other-card");
            othersBox.getChildren().add(box);
        }
        boolean hasOthers = all.size() > 1;
        othersBox.setVisible(hasOthers);
        othersBox.setManaged(hasOthers);
    }

    /** Tři políčka se šipkami aktuálního kola. */
    private void refreshDartSlots() {
        List<Dart> thrown = game.getTurnDarts();
        for (int i = 0; i < dartSlots.length; i++) {
            Label slot = dartSlots[i];
            slot.getStyleClass().removeAll("ng-dart-slot-filled", "ng-dart-slot-active");
            if (i < thrown.size()) {
                slot.setText(thrown.get(i).label());
                slot.getStyleClass().add("ng-dart-slot-filled");
            } else {
                slot.setText("–");
                if (i == thrown.size() && !game.isFinished()) {
                    slot.getStyleClass().add("ng-dart-slot-active");
                }
            }
        }
    }

    /** Doporučení (text vlevo + zlaté pole na terči) a zahrané šipky na terči. */
    private void refreshAdviceAndBoard() {
        boolean finished = game.isFinished();
        CheckoutAdvisor.Advice advice = game.advise();

        adviceBox.setVisible(!finished);
        adviceBox.setManaged(!finished);
        adviceCaptionLabel.setText(advice.finishing() ? "Cesta na finiš" : "Doporučený hod");
        adviceLabel.setText(advice.route().isEmpty()
                ? "-"
                : advice.route().stream().map(Dart::label).collect(Collectors.joining(" → ")));

        board.setInteractive(!finished);
        board.setThrownDarts(game.getTurnDarts());
        board.setRecommendation(advice.route());
    }
}