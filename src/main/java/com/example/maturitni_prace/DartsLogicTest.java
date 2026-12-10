package com.example.maturitni_prace;

import java.util.List;
import java.util.Optional;

/**
 * Jednoduché testy logiky šipek (bez JUnit a bez JavaFX).
 * Spuštění: javac -encoding UTF-8 -d out Dart*.java CheckoutAdvisor.java && java -cp out com.example.maturitni_prace.DartsLogicTest
 */
public class DartsLogicTest {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("CHYBA: " + name);
        }
    }

    private static void checkEq(String name, Object expected, Object actual) {
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (!ok) {
            System.out.println("CHYBA: " + name + " – očekáváno " + expected + ", skutečně " + actual);
        }
        check(name, ok);
    }

    private static DartsGame game(int start, String... names) {
        return new DartsGame(List.of(names), start);
    }

    public static void main(String[] args) {
        testDart();
        testDartboard();
        testAdvisor();
        testPossibleScores();
        testManualTurns();
        testDartTurns();
        testUndo();
        test121();
        testAccuracy();

        System.out.println("Hotovo: " + passed + " v pořádku, " + failed + " chyb.");
        if (failed > 0) System.exit(1);
    }

    // ------------------------------------------------------------ Dart

    private static void testDart() {
        checkEq("T20 skóre", 60, Dart.triple(20).score());
        checkEq("D16 skóre", 32, Dart.dbl(16).score());
        checkEq("Bull skóre", 50, Dart.BULL.score());
        checkEq("25 skóre", 25, Dart.OUTER_BULL.score());
        check("Bull je double", Dart.BULL.isDouble());
        check("25 není double", !Dart.OUTER_BULL.isDouble());
        checkEq("popisek T20", "T20", Dart.triple(20).label());
        checkEq("popisek S5", "S5", Dart.single(5).label());
        checkEq("popisek Bull", "Bull", Dart.BULL.label());
        checkEq("popisek Mimo", "Mimo", Dart.MISS.label());
        checkEq("format", "T20 · S5 · D10", Dart.format(List.of(Dart.triple(20), Dart.single(5), Dart.dbl(10))));
        boolean thrown = false;
        try {
            new Dart(25, 3);
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        check("triple bull neexistuje", thrown);
        thrown = false;
        try {
            new Dart(21, 1);
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        check("pole 21 neexistuje", thrown);
    }

    // ------------------------------------------------------------ terč

    private static void testDartboard() {
        double R = 100;
        checkEq("střed = Bull", Optional.of(Dart.BULL), Dartboard.hitTest(0, 0, R));
        checkEq("vnější bull", Optional.of(Dart.OUTER_BULL), Dartboard.hitTest(0, -10, R));
        checkEq("S20 nahoře", Optional.of(Dart.single(20)), Dartboard.hitTest(0, -75, R));
        checkEq("T20", Optional.of(Dart.triple(20)), Dartboard.hitTest(0, -57, R));
        checkEq("D20", Optional.of(Dart.dbl(20)), Dartboard.hitTest(0, -95, R));
        checkEq("vnitřní single 20", Optional.of(Dart.single(20)), Dartboard.hitTest(0, -30, R));
        checkEq("6 vpravo", Optional.of(Dart.single(6)), Dartboard.hitTest(75, 0, R));
        checkEq("3 dole", Optional.of(Dart.single(3)), Dartboard.hitTest(0, 75, R));
        checkEq("11 vlevo", Optional.of(Dart.single(11)), Dartboard.hitTest(-75, 0, R));
        checkEq("mimo terč", Optional.empty(), Dartboard.hitTest(0, -101, R));
        checkEq("nulový poloměr", Optional.empty(), Dartboard.hitTest(0, 0, 0));

        for (int i = 0; i < 20; i++) {
            double a = Math.toRadians(i * 18);
            double dx = 75 * Math.sin(a);
            double dy = -75 * Math.cos(a);
            checkEq("výseč " + i, Optional.of(Dart.single(Dartboard.ORDER[i])), Dartboard.hitTest(dx, dy, R));
            // hranice výseče: o 8° vedle středu stále patří stejnému číslu
            double b = Math.toRadians(i * 18 + 8);
            checkEq("okraj výseče " + i, Optional.of(Dart.single(Dartboard.ORDER[i])),
                    Dartboard.hitTest(75 * Math.sin(b), -75 * Math.cos(b), R));
        }

        // značka zahrané šipky leží uvnitř svého pole (kliknutí na ni vrátí tutéž šipku)
        for (int n = 1; n <= 20; n++) {
            for (int m = 1; m <= 3; m++) {
                Dart d = new Dart(n, m);
                double[] p = Dartboard.markerPosition(d, 0, 0, R);
                checkEq("značka " + d.label(), Optional.of(d), Dartboard.hitTest(p[0], p[1], R));
            }
        }
        double[] bull = Dartboard.markerPosition(Dart.BULL, 0, 0, R);
        checkEq("značka Bull", Optional.of(Dart.BULL), Dartboard.hitTest(bull[0], bull[1], R));
        double[] ob = Dartboard.markerPosition(Dart.OUTER_BULL, 0, 0, R);
        checkEq("značka 25", Optional.of(Dart.OUTER_BULL), Dartboard.hitTest(ob[0], ob[1], R));
    }

    // ------------------------------------------------------------ doporučení finiše

    private static void testAdvisor() {
        checkEq("170", List.of(Dart.triple(20), Dart.triple(20), Dart.BULL), CheckoutAdvisor.findCheckout(170, 3));
        checkEq("167", List.of(Dart.triple(20), Dart.triple(19), Dart.BULL), CheckoutAdvisor.findCheckout(167, 3));
        checkEq("160", List.of(Dart.triple(20), Dart.triple(20), Dart.dbl(20)), CheckoutAdvisor.findCheckout(160, 3));
        checkEq("100", List.of(Dart.triple(20), Dart.dbl(20)), CheckoutAdvisor.findCheckout(100, 3));
        checkEq("50 = Bull", List.of(Dart.BULL), CheckoutAdvisor.findCheckout(50, 3));
        checkEq("40", List.of(Dart.dbl(20)), CheckoutAdvisor.findCheckout(40, 3));
        checkEq("2", List.of(Dart.dbl(1)), CheckoutAdvisor.findCheckout(2, 1));
        check("41 jde dvěma šipkami", CheckoutAdvisor.findCheckout(41, 2).size() == 2);
        check("1 nejde", CheckoutAdvisor.findCheckout(1, 3).isEmpty());
        check("0 nejde", CheckoutAdvisor.findCheckout(0, 3).isEmpty());
        check("171 nejde", CheckoutAdvisor.findCheckout(171, 3).isEmpty());
        check("110 dvěma šipkami", CheckoutAdvisor.findCheckout(110, 2).size() == 2);
        check("109 dvěma šipkami nejde", CheckoutAdvisor.findCheckout(109, 2).isEmpty());
        check("100 jednou šipkou nejde", CheckoutAdvisor.findCheckout(100, 1).isEmpty());

        int[] bogeys = {159, 162, 163, 165, 166, 168, 169};
        for (int b : bogeys) {
            check("bogey " + b, CheckoutAdvisor.findCheckout(b, 3).isEmpty());
        }

        int finishable = 0;
        for (int rem = 2; rem <= 170; rem++) {
            List<Dart> route = CheckoutAdvisor.findCheckout(rem, 3);
            if (route.isEmpty()) continue;
            finishable++;
            int sum = route.stream().mapToInt(Dart::score).sum();
            check("součet cesty " + rem, sum == rem);
            check("cesta " + rem + " končí zdvojením", route.get(route.size() - 1).isDouble());
            check("délka cesty " + rem, route.size() <= 3);
        }
        checkEq("počet zavíratelných čísel 2–170", 162, finishable);

        // doporučení, když finiš nejde
        CheckoutAdvisor.Advice a = CheckoutAdvisor.advise(301, 3);
        check("301: není finiš", !a.finishing());
        checkEq("301: T20", Dart.triple(20), a.next());
        a = CheckoutAdvisor.advise(170, 3);
        check("170: finiš", a.finishing());
        a = CheckoutAdvisor.advise(41, 1);
        check("41 s jednou šipkou: není finiš", !a.finishing());
        checkEq("41 s jednou šipkou: S1 (zbyde 40)", Dart.single(1), a.next());
        a = CheckoutAdvisor.advise(100, 1);
        checkEq("100 s jednou šipkou: T20 (zbyde 40)", Dart.triple(20), a.next());
        a = CheckoutAdvisor.advise(169, 3);
        check("169: bogey, doporučí se přípravná šipka", !a.finishing() && a.next() != null);
        check("1: žádné doporučení", CheckoutAdvisor.advise(1, 3).route().isEmpty());
    }

    // ------------------------------------------------------------ možné součty kola

    private static void testPossibleScores() {
        int[] impossible = {163, 166, 169, 172, 173, 175, 176, 178, 179};
        int count = 0;
        for (int s = 0; s <= 180; s++) {
            if (!DartsGame.isPossibleTurnScore(s)) count++;
        }
        checkEq("počet nemožných součtů", impossible.length, count);
        for (int s : impossible) {
            check("nelze " + s, !DartsGame.isPossibleTurnScore(s));
        }
        check("180 lze", DartsGame.isPossibleTurnScore(180));
        check("0 lze", DartsGame.isPossibleTurnScore(0));
        check("181 nelze", !DartsGame.isPossibleTurnScore(181));
        check("-1 nelze", !DartsGame.isPossibleTurnScore(-1));
    }

    // ------------------------------------------------------------ ruční zadání součtu

    private static void testManualTurns() {
        DartsGame g = game(301, "A", "B");
        DartsGame.Outcome o = g.submitScore(60);
        checkEq("A po 60", 241, g.getPlayers().get(0).getRemaining());
        checkEq("typ po běžném kole", DartsGame.Type.NEXT_PLAYER, o.type());
        checkEq("na řadě B", "B", g.getCurrent().getName());
        g.submitScore(100);
        checkEq("kolo 1 → 2", 2, g.getRound());
        g.submitScore(0);
        g.submitScore(0);
        checkEq("kolo 3", 3, g.getRound());

        // přehození
        g = game(301, "A");
        g.submitScore(180);          // 121
        g.submitScore(81);           // 40
        checkEq("A má 40", 40, g.getCurrent().getRemaining());
        o = g.submitScore(41);
        checkEq("přehození (pod 0)", DartsGame.Type.BUST, o.type());
        checkEq("skóre po přehození", 40, g.getCurrent().getRemaining());
        checkEq("poslední skóre po přehození", 0, g.getCurrent().getLastScore());
        o = g.submitScore(39);
        checkEq("přehození (na 1)", DartsGame.Type.BUST, o.type());
        checkEq("skóre po přehození na 1", 40, g.getCurrent().getRemaining());

        // výhra
        o = g.submitScore(40);
        checkEq("výhra součtem", DartsGame.Type.WIN, o.type());
        check("hra skončila", g.isFinished());
        checkEq("vítěz", "A", g.getWinner().getName());
        boolean thrown = false;
        try {
            g.submitScore(10);
        } catch (IllegalStateException e) {
            thrown = true;
        }
        check("po konci hry nejde zadávat", thrown);

        // nemožný součet
        g = game(501, "A");
        thrown = false;
        try {
            g.submitScore(179);
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        check("179 se odmítne", thrown);

        // průměr
        g = game(501, "A");
        g.submitScore(60);
        g.submitScore(60);
        checkEq("průměr", String.format("%.1f", 60.0), g.getCurrent().average());
    }

    // ------------------------------------------------------------ zadávání šipek

    private static void testDartTurns() {
        DartsGame g = game(301, "A", "B");
        DartsGame.Outcome o = g.throwDart(Dart.triple(20));
        checkEq("po 1. šipce pokračuje", DartsGame.Type.CONTINUE, o.type());
        checkEq("živé skóre po 1. šipce", 241, g.getRemainingNow());
        checkEq("zbývají 2 šipky", 2, g.getDartsLeft());
        g.throwDart(Dart.triple(20));
        o = g.throwDart(Dart.triple(20));
        checkEq("po 3. šipce další hráč", DartsGame.Type.NEXT_PLAYER, o.type());
        checkEq("A má 121", 121, g.getPlayers().get(0).getRemaining());
        checkEq("na řadě B", "B", g.getCurrent().getName());
        check("rozehrané kolo je prázdné", g.getTurnDarts().isEmpty());
        checkEq("poslední šipky A", "T20 · T20 · T20", g.getPlayers().get(0).getLastDartsText());

        // double out: výhra na doublu
        g = game(301, "A");
        g.submitScore(180);
        g.submitScore(81);   // 40
        o = g.throwDart(Dart.dbl(20));
        checkEq("výhra na D20", DartsGame.Type.WIN, o.type());

        // double out: nula na singlu = přehození
        g = game(301, "A");
        g.submitScore(180);
        g.submitScore(81);
        g.throwDart(Dart.single(20));
        o = g.throwDart(Dart.single(20));
        checkEq("0 na singlu je přehození", DartsGame.Type.BUST, o.type());
        checkEq("skóre po přehození šipkami", 40, g.getPlayers().get(0).getRemaining());
        check("po přehození je kolo uzavřené", g.getTurnDarts().isEmpty());
        check("hra neskončila", !g.isFinished());

        // přehození na 1
        g = game(301, "A");
        g.submitScore(180);
        g.submitScore(81);
        g.throwDart(Dart.single(20));
        o = g.throwDart(Dart.single(19));
        checkEq("zbytek 1 je přehození", DartsGame.Type.BUST, o.type());

        // bull ukončí hru (je to double)
        g = game(301, "A");
        g.submitScore(180);
        g.submitScore(81);
        g.throwDart(Dart.single(10));   // 30
        g.throwDart(Dart.single(5));    // 25
        check("25 zbývá", g.getRemainingNow() == 25);
        // 25 nejde zavřít jednou šipkou (vnější bull není double)
        o = g.throwDart(Dart.OUTER_BULL);
        checkEq("vnější bull není double", DartsGame.Type.BUST, o.type());

        // doporučení se mění s hozenými šipkami
        g = game(301, "A");
        g.submitScore(180);
        g.submitScore(81);   // 40
        g.submitScore(0);    // 40
        CheckoutAdvisor.Advice a = g.advise();
        check("doporučení: finiš", a.finishing());
        checkEq("doporučení: D20", Dart.dbl(20), a.next());
        g.throwDart(Dart.single(8));  // zbývá 32
        a = g.advise();
        checkEq("po S8 doporučeno D16", Dart.dbl(16), a.next());
    }

    // ------------------------------------------------------------ zpět

    private static void testUndo() {
        DartsGame g = game(301, "A", "B");
        check("zpět na začátku nic nedělá", !g.undo());
        g.throwDart(Dart.triple(20));
        g.throwDart(Dart.triple(19));
        g.throwDart(Dart.single(1));            // kolo uzavřeno: 301 - 118 = 183
        checkEq("A po kole", 183, g.getPlayers().get(0).getRemaining());
        check("undo vrací poslední šipku", g.undo());
        checkEq("na řadě zase A", "A", g.getCurrent().getName());
        checkEq("v kole zůstaly 2 šipky", 2, g.getTurnDarts().size());
        checkEq("A má zpět 301 (živě 184)", 301, g.getPlayers().get(0).getRemaining());
        checkEq("živé skóre", 184, g.getRemainingNow());
        g.undo();
        g.undo();
        checkEq("žádné šipky v kole", 0, g.getTurnDarts().size());
        check("další undo už nic nemá", !g.undo());

        // undo po ručním kole
        g = game(301, "A", "B");
        g.submitScore(100);
        check("undo ručního kola", g.undo());
        checkEq("A zpět na 301", 301, g.getPlayers().get(0).getRemaining());
        checkEq("A zase na řadě", "A", g.getCurrent().getName());
        checkEq("bez šipek", 0, g.getTurnDarts().size());

        // undo výhry
        g = game(301, "A");
        g.submitScore(180);
        g.submitScore(81);
        g.throwDart(Dart.dbl(20));
        check("vyhráno", g.isFinished());
        g.undo();
        check("po undo se hra obnoví", !g.isFinished());
        checkEq("skóre zpět na 40", 40, g.getRemainingNow());

        // undo přehození šipkami
        g = game(301, "A");
        g.submitScore(180);
        g.submitScore(81);
        g.throwDart(Dart.single(20));
        g.throwDart(Dart.single(19));            // přehození
        g.undo();
        checkEq("po undo přehození zůstane 1 šipka", 1, g.getTurnDarts().size());
        checkEq("skóre 20", 20, g.getRemainingNow());
    }

    // ------------------------------------------------------------ trénink přesnosti

    /** Hodí šipku, která cíl zasáhne (single čísla nebo odpovídající bull). */
    private static Dart hitting(int target) {
        if (target == 50) return Dart.BULL;
        if (target == 25) return Dart.OUTER_BULL;
        return Dart.single(target);
    }

    /** Hodí šipku, která cíl určitě mine. */
    private static Dart missing(int target) {
        return target == 1 ? Dart.single(2) : Dart.single(1);
    }

    private static void testAccuracy() {
        // sada cílů
        checkEq("počet cílů", 22, AccuracyGame.TARGETS.length);
        boolean has25 = false, has50 = false, has20 = false, has1 = false;
        for (int t : AccuracyGame.TARGETS) {
            has25 |= t == 25;
            has50 |= t == 50;
            has20 |= t == 20;
            has1 |= t == 1;
        }
        check("cíle obsahují 1, 20, 25, 50", has1 && has20 && has25 && has50);

        // pravidla zásahu
        check("S20 zasáhne 20", AccuracyGame.isHit(20, Dart.single(20)));
        check("D20 zasáhne 20", AccuracyGame.isHit(20, Dart.dbl(20)));
        check("T20 zasáhne 20", AccuracyGame.isHit(20, Dart.triple(20)));
        check("S19 nezasáhne 20", !AccuracyGame.isHit(20, Dart.single(19)));
        check("Mimo nezasáhne 20", !AccuracyGame.isHit(20, Dart.MISS));
        check("25 zasáhne vnější bull", AccuracyGame.isHit(25, Dart.OUTER_BULL));
        check("25 nezasáhne vnitřní bull", !AccuracyGame.isHit(25, Dart.BULL));
        check("50 zasáhne vnitřní bull", AccuracyGame.isHit(50, Dart.BULL));
        check("50 nezasáhne vnější bull", !AccuracyGame.isHit(50, Dart.OUTER_BULL));
        check("20 nezasáhne bull", !AccuracyGame.isHit(20, Dart.BULL));
        check("Mimo nezasáhne 50", !AccuracyGame.isHit(50, Dart.MISS));

        // bodování, procenta, střídání hráčů a kol: 2 hráči, 2 kola = 12 šipek
        AccuracyGame g = new AccuracyGame(List.of("A", "B"), 2, new java.util.Random(1));
        check("hra běží", !g.isFinished());
        checkEq("kolo 1", 1, g.getRound());
        checkEq("na řadě A", 0, g.getCurrentIndex());
        checkEq("před první šipkou '-'", "-", g.getCurrent().getPercentText());
        checkEq("celkem šipek na hráče", 6, g.getThrowsPerPlayer());

        int targetBefore = g.getTarget();
        AccuracyGame.Throw t = g.throwDart(hitting(targetBefore));
        check("zásah", t.hit());
        checkEq("cíl zásahu", targetBefore, t.target());
        checkEq("A má 1 bod", 1, g.getPlayers().get(0).getHits());
        checkEq("A 100 %", "100 %", g.getPlayers().get(0).getPercentText());
        check("po zásahu se cíl změnil", g.getTarget() != targetBefore);

        targetBefore = g.getTarget();
        t = g.throwDart(missing(targetBefore));
        check("minutí", !t.hit());
        checkEq("A pořád 1 bod", 1, g.getPlayers().get(0).getHits());
        checkEq("A 2 šipky", 2, g.getPlayers().get(0).getThrows());
        checkEq("A 50 %", "50 %", g.getPlayers().get(0).getPercentText());
        check("po minutí se cíl změnil", g.getTarget() != targetBefore);
        checkEq("turn throws 2", 2, g.getTurnThrows().size());
        checkEq("třetí šipka kola", 2, g.getDartInTurn());

        g.throwDart(hitting(g.getTarget()));
        checkEq("A 2 body", 2, g.getPlayers().get(0).getHits());
        checkEq("A 67 %", "67 %", g.getPlayers().get(0).getPercentText());
        checkEq("po 3 šipkách na řadě B", 1, g.getCurrentIndex());
        checkEq("tah B bez šipek", 0, g.getTurnThrows().size());
        checkEq("pořád kolo 1", 1, g.getRound());

        for (int i = 0; i < 3; i++) g.throwDart(missing(g.getTarget()));   // B: 0/3
        checkEq("kolo 2", 2, g.getRound());
        checkEq("zase A", 0, g.getCurrentIndex());
        check("ještě neskončilo", !g.isFinished());

        for (int i = 0; i < 3; i++) g.throwDart(hitting(g.getTarget()));   // A: 5/6
        check("B ještě hází", !g.isFinished());
        checkEq("na řadě B", 1, g.getCurrentIndex());
        for (int i = 0; i < 3; i++) g.throwDart(hitting(g.getTarget()));   // B: 3/6
        check("konec hry", g.isFinished());
        checkEq("kolo po konci zůstane poslední", 2, g.getRound());
        checkEq("A body", 5, g.getPlayers().get(0).getHits());
        checkEq("B body", 3, g.getPlayers().get(1).getHits());
        checkEq("A šipky", 6, g.getPlayers().get(0).getThrows());
        checkEq("A 83 %", "83 %", g.getPlayers().get(0).getPercentText());
        checkEq("B 50 %", "50 %", g.getPlayers().get(1).getPercentText());
        checkEq("vítěz", "A", g.getWinners().get(0).getName());
        checkEq("jeden vítěz", 1, g.getWinners().size());
        boolean thrown = false;
        try {
            g.throwDart(Dart.single(1));
        } catch (IllegalStateException e) {
            thrown = true;
        }
        check("po konci nelze házet", thrown);

        // Zpět: vrací šipku, statistiky i stejný cíl
        g = new AccuracyGame(List.of("A", "B"), 1, new java.util.Random(7));
        check("zpět na začátku", !g.undo());
        int first = g.getTarget();
        g.throwDart(hitting(first));
        int second = g.getTarget();
        g.throwDart(missing(second));
        check("undo", g.undo());
        checkEq("cíl po undo je stejný", second, g.getTarget());
        checkEq("počet šipek po undo", 1, g.getPlayers().get(0).getThrows());
        checkEq("tah po undo", 1, g.getTurnThrows().size());
        g.undo();
        checkEq("cíl po druhém undo", first, g.getTarget());
        checkEq("body po undo", 0, g.getPlayers().get(0).getHits());
        checkEq("A 0 šipek", 0, g.getPlayers().get(0).getThrows());
        check("další undo už nic nemá", !g.undo());

        // undo přes hranici tahu a po konci hry
        g = new AccuracyGame(List.of("A", "B"), 1, new java.util.Random(3));
        for (int i = 0; i < 6; i++) g.throwDart(hitting(g.getTarget()));
        check("konec", g.isFinished());
        int lastTarget = g.getTarget();
        g.undo();
        check("po undo se hra obnoví", !g.isFinished());
        checkEq("na řadě B", 1, g.getCurrentIndex());
        checkEq("B má 2 šipky", 2, g.getPlayers().get(1).getThrows());
        check("cíl se vrátil", AccuracyGame.isHit(g.getTarget(), hitting(g.getTarget())) && g.getTarget() != 0);
        g.undo();
        g.undo();
        g.undo();
        checkEq("přes hranici tahu zpět na A", 0, g.getCurrentIndex());
        checkEq("A má 2 šipky", 2, g.getPlayers().get(0).getThrows());
        checkEq("tah A má 2 šipky", 2, g.getTurnThrows().size());

        // remíza
        g = new AccuracyGame(List.of("A", "B"), 1, new java.util.Random(5));
        for (int i = 0; i < 6; i++) g.throwDart(hitting(g.getTarget()));
        checkEq("remíza = dva vítězové", 2, g.getWinners().size());

        // nový cíl se nikdy neopakuje dvakrát za sebou a vyskytnou se všechny cíle
        g = new AccuracyGame(List.of("A"), 500, new java.util.Random(11));
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        int prev = g.getTarget();
        boolean repeated = false;
        for (int i = 0; i < 1000; i++) {
            seen.add(prev);
            g.throwDart(Dart.MISS);
            int now = g.getTarget();
            if (now == prev) repeated = true;
            prev = now;
        }
        check("cíl se neopakuje", !repeated);
        checkEq("vyskytly se všechny cíle", 22, seen.size());
        check("jediný hráč: po 1000 z 1500 šipek hra běží", !g.isFinished());
        checkEq("jediný hráč: kolo 334", 334, g.getRound());

        // neplatné vstupy
        thrown = false;
        try {
            new AccuracyGame(List.of(), 5);
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        check("bez hráčů", thrown);
        thrown = false;
        try {
            new AccuracyGame(List.of("A"), 0);
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        check("0 kol", thrown);

        // napojení na terč: kliknutí na číslo na terči zasáhne cíl
        double R = 100;
        Dart top = Dartboard.hitTest(0, -57, R).orElseThrow();    // T20
        check("klik na T20 zasáhne cíl 20", AccuracyGame.isHit(20, top));
        Dart right = Dartboard.hitTest(75, 0, R).orElseThrow();   // 6
        check("klik na 6 nezasáhne cíl 20", !AccuracyGame.isHit(20, right));
    }

    // ------------------------------------------------------------ 121

    private static void test121() {
        DartsGame g = game(121, "A");
        check("is121", g.is121());
        g.submitScore(60);
        DartsGame.Outcome o = g.submitScore(0);
        checkEq("druhý pokus", DartsGame.Type.NEXT_PLAYER, o.type());
        checkEq("A má 61", 61, g.getCurrent().getRemaining());
        o = g.submitScore(0);
        checkEq("třetí pokus selhal", DartsGame.Type.RESET_121, o.type());
        checkEq("zpět na 121", 121, g.getCurrent().getRemaining());
        checkEq("pokusy vynulované", 0, g.getCurrent().getAttempts());

        o = g.submitScore(121);
        checkEq("zavřeno 121", DartsGame.Type.CHECKOUT_121, o.type());
        checkEq("počet zavření", 1, g.getCurrent().getCheckouts());
        checkEq("znovu 121", 121, g.getCurrent().getRemaining());
        check("hra pokračuje", !g.isFinished());

        // šipkami: T20 + T15 + D8 = 121
        g.throwDart(Dart.triple(20));
        g.throwDart(Dart.triple(15));
        o = g.throwDart(Dart.dbl(8));
        checkEq("zavřeno šipkami", DartsGame.Type.CHECKOUT_121, o.type());
        checkEq("počet zavření 2", 2, g.getCurrent().getCheckouts());

        // undo zavření
        g.undo();
        checkEq("undo vrátí zavření", 1, g.getCurrent().getCheckouts());
        checkEq("v kole zůstaly 2 šipky", 2, g.getTurnDarts().size());

        // přehození ve třetím pokusu: reset má přednost
        g = game(121, "A");
        g.submitScore(0);
        g.submitScore(0);
        o = g.submitScore(120);   // zbývá 1 → přehození
        checkEq("přehození na 3. pokus = reset", DartsGame.Type.RESET_121, o.type());
    }
}
