package com.example.maturitni_prace;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Pravidla a stav hry šipek (301 / 501 / 121) – bez závislosti na JavaFX.
 * <p>
 * Kolo lze zadat dvěma způsoby:
 * <ul>
 *   <li>šipku po šipce ({@link #throwDart}) – hra hlídá double out, přehození a po
 *       třech šipkách (nebo po přehození / výhře) kolo sama uzavře,</li>
 *   <li>součtem ({@link #submitScore}) – jako dosud; zde nelze ověřit, zda poslední šipka
 *       byla double, takže se výhra uznává.</li>
 * </ul>
 */
public class DartsGame {

    public static final int DARTS_PER_TURN = 3;
    public static final int MAX_TURN_SCORE = 180;
    public static final int ATTEMPTS_121 = 3;

    public enum Type {
        /** Kolo pokračuje, hráč má ještě šipky. */
        CONTINUE,
        /** Kolo je hotové, na řadě je další hráč. */
        NEXT_PLAYER,
        /** Přehození – kolo se nezapočítává. */
        BUST,
        /** Režim 121: hráč zavřel 121. */
        CHECKOUT_121,
        /** Režim 121: hráč nestihl 121 na 3 pokusy, začíná znovu. */
        RESET_121,
        /** Hráč vyhrál. */
        WIN
    }

    /** Výsledek akce; {@code player} je hráč, který právě házel. */
    public record Outcome(Type type, DartsPlayer player) {
    }

    private record Snapshot(int playerIndex, DartsPlayer.State state, List<Dart> darts) {
    }

    private static final boolean[] POSSIBLE_SCORES = computePossibleScores();

    private final int startScore;
    private final List<DartsPlayer> players = new ArrayList<>();
    private final Deque<Snapshot> history = new ArrayDeque<>();
    private final List<Dart> turnDarts = new ArrayList<>();
    private int current = 0;
    private DartsPlayer winner;

    public DartsGame(List<String> names, int startScore) {
        if (names == null || names.isEmpty()) {
            throw new IllegalArgumentException("Hra potřebuje alespoň jednoho hráče.");
        }
        if (startScore < 2) {
            throw new IllegalArgumentException("Počáteční skóre musí být alespoň 2.");
        }
        this.startScore = startScore;
        for (String n : names) {
            players.add(new DartsPlayer(n, startScore));
        }
    }

    // ------------------------------------------------------------- dotazy

    public int getStartScore() {
        return startScore;
    }

    public boolean is121() {
        return startScore == 121;
    }

    public List<DartsPlayer> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    public DartsPlayer getCurrent() {
        return players.get(current);
    }

    public int getCurrentIndex() {
        return current;
    }

    public boolean isFinished() {
        return winner != null;
    }

    public DartsPlayer getWinner() {
        return winner;
    }

    /** Kolikátý celý průchod všemi hráči se právě hraje. */
    public int getRound() {
        int completed = winner != null ? history.size() - 1 : history.size();
        return completed / players.size() + 1;
    }

    /** Šipky zahrané v právě rozehraném kole. */
    public List<Dart> getTurnDarts() {
        return List.copyOf(turnDarts);
    }

    public int getDartsLeft() {
        return DARTS_PER_TURN - turnDarts.size();
    }

    /** Zbývající skóre aktuálního hráče včetně šipek z rozehraného kola. */
    public int getRemainingNow() {
        int sum = 0;
        for (Dart d : turnDarts) sum += d.score();
        return getCurrent().getRemaining() - sum;
    }

    /** Doporučení dalšího hodu / cesty na finiš. */
    public CheckoutAdvisor.Advice advise() {
        if (isFinished()) return CheckoutAdvisor.Advice.NONE;
        return CheckoutAdvisor.advise(getRemainingNow(), getDartsLeft());
    }

    /** Lze takový součet tří šipek vůbec hodit? (např. 179 nebo 163 ne) */
    public static boolean isPossibleTurnScore(int score) {
        return score >= 0 && score <= MAX_TURN_SCORE && POSSIBLE_SCORES[score];
    }

    // ------------------------------------------------------------- akce

    /** Zadání jedné šipky. */
    public Outcome throwDart(Dart dart) {
        ensureRunning();
        if (turnDarts.size() >= DARTS_PER_TURN) {
            throw new IllegalStateException("Kolo už má všechny tři šipky.");
        }
        DartsPlayer p = getCurrent();
        turnDarts.add(dart);

        int sum = 0;
        for (Dart d : turnDarts) sum += d.score();
        int after = p.getRemaining() - sum;

        boolean bust = after < 0 || after == 1 || (after == 0 && !dart.isDouble());
        if (bust) {
            return finishTurn(0, true);
        }
        if (after == 0 || turnDarts.size() == DARTS_PER_TURN) {
            return finishTurn(sum, false);
        }
        return new Outcome(Type.CONTINUE, p);
    }

    /** Zadání součtu celého kola (0–180, jen reálně hratelné hodnoty). */
    public Outcome submitScore(int score) {
        ensureRunning();
        if (!turnDarts.isEmpty()) {
            throw new IllegalStateException("Kolo je rozehrané šipkami – dokonči ho šipkami.");
        }
        if (!isPossibleTurnScore(score)) {
            throw new IllegalArgumentException("Takové skóre nelze za tři šipky získat: " + score);
        }
        int after = getCurrent().getRemaining() - score;
        boolean bust = after < 0 || after == 1;
        return finishTurn(bust ? 0 : score, bust);
    }

    /**
     * Zpět: nejdřív odebere poslední šipku rozehraného kola; není-li žádná,
     * vrátí poslední uzavřené kolo (a odebere z něj poslední šipku, pokud se zadávalo šipkami).
     */
    public boolean undo() {
        if (!turnDarts.isEmpty()) {
            turnDarts.remove(turnDarts.size() - 1);
            return true;
        }
        if (history.isEmpty()) return false;

        Snapshot s = history.pop();
        players.get(s.playerIndex()).restore(s.state());
        current = s.playerIndex();
        winner = null;
        turnDarts.addAll(s.darts());
        if (!turnDarts.isEmpty()) {
            turnDarts.remove(turnDarts.size() - 1);
        }
        return true;
    }

    // ------------------------------------------------------------- interní

    private void ensureRunning() {
        if (isFinished()) throw new IllegalStateException("Hra už skončila.");
    }

    private Outcome finishTurn(int applied, boolean bust) {
        DartsPlayer p = getCurrent();
        history.push(new Snapshot(current, p.state(), List.copyOf(turnDarts)));
        p.applyTurn(applied, turnDarts);
        turnDarts.clear();

        if (p.getRemaining() == 0) {
            if (is121()) {
                p.registerCheckout(startScore);
                advance();
                return new Outcome(Type.CHECKOUT_121, p);
            }
            winner = p;
            return new Outcome(Type.WIN, p);
        }

        Type type = bust ? Type.BUST : Type.NEXT_PLAYER;
        if (is121() && p.getAttempts() >= ATTEMPTS_121) {
            p.resetAttempts(startScore);
            type = Type.RESET_121;
        }
        advance();
        return new Outcome(type, p);
    }

    private void advance() {
        current = (current + 1) % players.size();
    }

    private static boolean[] computePossibleScores() {
        List<Integer> values = new ArrayList<>();
        values.add(0);
        values.add(25);
        values.add(50);
        for (int n = 1; n <= 20; n++) {
            for (int m = 1; m <= 3; m++) values.add(n * m);
        }
        boolean[] ok = new boolean[MAX_TURN_SCORE + 1];
        for (int a : values) {
            for (int b : values) {
                for (int c : values) {
                    int s = a + b + c;
                    if (s <= MAX_TURN_SCORE) ok[s] = true;
                }
            }
        }
        return ok;
    }
}
