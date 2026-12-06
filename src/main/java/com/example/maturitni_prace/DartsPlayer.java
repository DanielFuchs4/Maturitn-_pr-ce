package com.example.maturitni_prace;

import java.util.List;

/** Hráč šipek a jeho statistiky. Mění ho pouze {@link DartsGame}. */
public class DartsPlayer {

    /** Uložený stav hráče pro funkci Zpět. */
    public record State(int remaining, int turns, int lastScore, int totalScored,
                        int attempts, int checkouts, List<Dart> lastDarts) {
    }

    private final String name;
    private int remaining;
    private int turns;
    private int lastScore;
    private int totalScored;
    private int attempts;   // využité pokusy v režimu 121 (max 3)
    private int checkouts;  // úspěšná zavření 121
    private List<Dart> lastDarts = List.of();

    DartsPlayer(String name, int start) {
        this.name = name;
        this.remaining = start;
    }

    public String getName() {
        return name;
    }

    public int getRemaining() {
        return remaining;
    }

    public int getTurns() {
        return turns;
    }

    public int getLastScore() {
        return lastScore;
    }

    public int getTotalScored() {
        return totalScored;
    }

    public int getAttempts() {
        return attempts;
    }

    public int getCheckouts() {
        return checkouts;
    }

    public List<Dart> getLastDarts() {
        return lastDarts;
    }

    public String average() {
        return turns == 0 ? "-" : String.format("%.1f", (double) totalScored / turns);
    }

    /** Šipky posledního kola, např. "T20 · S5 · D10" (prázdné, pokud se zadával jen součet). */
    public String getLastDartsText() {
        return lastDarts.isEmpty() ? "" : Dart.format(lastDarts);
    }

    // ------------------------------------------------------- jen pro DartsGame

    State state() {
        return new State(remaining, turns, lastScore, totalScored, attempts, checkouts, lastDarts);
    }

    void restore(State s) {
        remaining = s.remaining();
        turns = s.turns();
        lastScore = s.lastScore();
        totalScored = s.totalScored();
        attempts = s.attempts();
        checkouts = s.checkouts();
        lastDarts = s.lastDarts();
    }

    void applyTurn(int applied, List<Dart> darts) {
        remaining -= applied;
        lastScore = applied;
        totalScored += applied;
        turns++;
        attempts++;
        lastDarts = List.copyOf(darts);
    }

    void registerCheckout(int start) {
        checkouts++;
        remaining = start;
        attempts = 0;
    }

    void resetAttempts(int start) {
        remaining = start;
        attempts = 0;
    }
}
