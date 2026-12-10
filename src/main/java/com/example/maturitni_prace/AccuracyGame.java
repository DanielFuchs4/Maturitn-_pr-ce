package com.example.maturitni_prace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Trénink přesnosti (bez závislosti na JavaFX).
 * <p>
 * Hra se hraje na zvolený počet kol. V jednom kole hází každý hráč tři šipky
 * a před každou šipkou dostane náhodný cíl: číslo 1–20, vnější bull (25) nebo vnitřní bull (50).
 * <ul>
 *   <li>Zásah = +1 bod, nový cíl.</li>
 *   <li>Minutí = žádný bod, nový cíl, hráč hází dál.</li>
 *   <li>U čísel 1–20 se počítá zásah v jakékoli části výseče (single, double i triple).</li>
 *   <li>Cíl 25 se zasáhne jen vnějším bullem, cíl 50 jen vnitřním bullem.</li>
 *   <li>Úspěšnost = zásahy / všechny hozené šipky.</li>
 * </ul>
 * Stav hry (kdo je na řadě, které kolo, kolikátá šipka) se nikde zvlášť neukládá –
 * odvozuje se z počtu dosud hozených šipek, takže Zpět nemůže stav rozhodit.
 */
public class AccuracyGame {

    public static final int DARTS_PER_TURN = 3;

    /** Všechny možné cíle: 1–20, 25 a 50. */
    public static final int[] TARGETS = buildTargets();

    /** Statistiky jednoho hráče. */
    public static final class PlayerStats {
        private final String name;
        private int hits;
        private int throwsCount;

        PlayerStats(String name) {
            this.name = name;
        }

        public String getName() {
            return name;
        }

        /** Body = počet zásahů. */
        public int getHits() {
            return hits;
        }

        public int getThrows() {
            return throwsCount;
        }

        /** Úspěšnost 0–100 (0 pokud ještě nehodil). */
        public double getPercent() {
            return throwsCount == 0 ? 0 : 100.0 * hits / throwsCount;
        }

        /** Např. "60 %", před první šipkou "-". */
        public String getPercentText() {
            return throwsCount == 0 ? "-" : Math.round(getPercent()) + " %";
        }
    }

    /** Jedna hozená šipka: komu patřila, na jaký cíl mířila, kam dopadla a zda se trefil. */
    public record Throw(int playerIndex, int target, Dart dart, boolean hit) {
    }

    private final List<PlayerStats> players = new ArrayList<>();
    private final List<Throw> history = new ArrayList<>();
    private final int rounds;
    private final Random random;
    private int target;

    public AccuracyGame(List<String> names, int rounds) {
        this(names, rounds, new Random());
    }

    /** Konstruktor s vlastním generátorem – kvůli opakovatelným testům. */
    public AccuracyGame(List<String> names, int rounds, Random random) {
        if (names == null || names.isEmpty()) {
            throw new IllegalArgumentException("Hra potřebuje alespoň jednoho hráče.");
        }
        if (rounds < 1) {
            throw new IllegalArgumentException("Počet kol musí být alespoň 1.");
        }
        for (String n : names) {
            players.add(new PlayerStats(n));
        }
        this.rounds = rounds;
        this.random = random;
        this.target = nextTarget(-1);
    }

    // ------------------------------------------------------------- dotazy

    public List<PlayerStats> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    public int getRounds() {
        return rounds;
    }

    /** Celkový počet šipek, které musí hodit každý hráč. */
    public int getThrowsPerPlayer() {
        return rounds * DARTS_PER_TURN;
    }

    public boolean isFinished() {
        return history.size() >= players.size() * getThrowsPerPlayer();
    }

    /** Aktuální cíl (po konci hry už nemá smysl). */
    public int getTarget() {
        return target;
    }

    /** Index hráče na řadě (po konci hry 0). */
    public int getCurrentIndex() {
        return (history.size() / DARTS_PER_TURN) % players.size();
    }

    public PlayerStats getCurrent() {
        return players.get(getCurrentIndex());
    }

    /** Aktuální kolo 1…rounds (po konci hry poslední kolo). */
    public int getRound() {
        int round = history.size() / (DARTS_PER_TURN * players.size()) + 1;
        return Math.min(round, rounds);
    }

    /** Kolikátá šipka kola se právě hází: 0, 1 nebo 2. */
    public int getDartInTurn() {
        return history.size() % DARTS_PER_TURN;
    }

    /** Šipky právě rozehraného tahu aktuálního hráče. */
    public List<Throw> getTurnThrows() {
        int n = history.size() % DARTS_PER_TURN;
        return List.copyOf(history.subList(history.size() - n, history.size()));
    }

    /** Hráči s nejvíce zásahy (při remíze jich je víc). Dává smysl až po konci hry. */
    public List<PlayerStats> getWinners() {
        int max = 0;
        for (PlayerStats p : players) max = Math.max(max, p.hits);
        List<PlayerStats> winners = new ArrayList<>();
        for (PlayerStats p : players) {
            if (p.hits == max) winners.add(p);
        }
        return winners;
    }

    /** Zasáhla šipka cíl? */
    public static boolean isHit(int target, Dart dart) {
        if (target == 50) return dart.equals(Dart.BULL);
        if (target == 25) return dart.equals(Dart.OUTER_BULL);
        return dart.number() == target;
    }

    // ------------------------------------------------------------- akce

    /** Zapíše šipku aktuálnímu hráči a vylosuje další cíl. */
    public Throw throwDart(Dart dart) {
        if (isFinished()) {
            throw new IllegalStateException("Hra už skončila.");
        }
        PlayerStats p = getCurrent();
        boolean hit = isHit(target, dart);
        Throw t = new Throw(getCurrentIndex(), target, dart, hit);

        history.add(t);
        p.throwsCount++;
        if (hit) p.hits++;

        if (!isFinished()) {
            target = nextTarget(target);
        }
        return t;
    }

    /** Vrátí poslední šipku (i přes hranici tahu nebo po konci hry). Cíl se vrací stejný jako byl. */
    public boolean undo() {
        if (history.isEmpty()) return false;
        Throw t = history.remove(history.size() - 1);
        PlayerStats p = players.get(t.playerIndex());
        p.throwsCount--;
        if (t.hit()) p.hits--;
        target = t.target();
        return true;
    }

    // ------------------------------------------------------------- interní

    /** Náhodný cíl, který se neopakuje dvakrát za sebou. */
    private int nextTarget(int previous) {
        int t;
        do {
            t = TARGETS[random.nextInt(TARGETS.length)];
        } while (t == previous);
        return t;
    }

    private static int[] buildTargets() {
        int[] t = new int[22];
        for (int i = 0; i < 20; i++) t[i] = i + 1;
        t[20] = 25;
        t[21] = 50;
        return t;
    }
}
