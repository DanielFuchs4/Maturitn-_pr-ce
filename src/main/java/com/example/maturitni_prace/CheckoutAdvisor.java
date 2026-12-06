package com.example.maturitni_prace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Doporučení dalšího hodu a cesty na finiš (double out).
 * <p>
 * Hledá nejkratší cestu, která končí zdvojením. Mezi stejně dlouhými cestami
 * vybírá tu "nejpohodlnější": začíná T20, T19…, končí raději D20, D16, D8 než D19 nebo bullem.
 * Když finiš v dostupných šipkách nejde, doporučí hod, který skóre sníží
 * (na poslední šipce kola raději tak, aby zbylo pěkné zdvojení).
 */
public final class CheckoutAdvisor {

    private CheckoutAdvisor() {
    }

    /** Doporučení: trasa (první prvek = příští šipka) a příznak, zda trasa vede k finiši. */
    public record Advice(List<Dart> route, boolean finishing) {
        public static final Advice NONE = new Advice(List.of(), false);

        public Dart next() {
            return route.isEmpty() ? null : route.get(0);
        }
    }

    /** Šipky pro přípravné hody od nejsnazších. */
    private static final List<Dart> SETUP;
    private static final List<Dart> SETUP_NO_BULL;
    /** Zdvojení od nejoblíbenějších (poslední šipka cesty). */
    private static final List<Dart> FINISH;
    /** Pořadí zdvojení podle čísla pole (index 25 = bull). */
    private static final int[] FINISH_RANK = new int[26];

    private static final Map<Integer, List<Dart>> CACHE = new HashMap<>();

    static {
        List<Dart> setup = new ArrayList<>();
        for (int n = 20; n >= 15; n--) setup.add(Dart.triple(n));
        for (int n = 20; n >= 1; n--) setup.add(Dart.single(n));
        for (int n = 14; n >= 1; n--) setup.add(Dart.triple(n));
        SETUP_NO_BULL = List.copyOf(setup);
        setup.add(Dart.OUTER_BULL);
        setup.add(Dart.BULL);
        SETUP = List.copyOf(setup);

        int[] order = {20, 16, 8, 18, 10, 12, 4, 6, 14, 2, 25, 5, 9, 13, 17, 1, 3, 7, 11, 15, 19};
        List<Dart> finish = new ArrayList<>();
        for (int i = 0; i < order.length; i++) {
            finish.add(Dart.dbl(order[i]));
            FINISH_RANK[order[i]] = i;
        }
        FINISH = List.copyOf(finish);
    }

    /**
     * Nejlepší cesta, jak zavřít {@code remaining} nejvýše {@code dartsLeft} šipkami
     * (poslední šipka musí být double). Prázdný seznam = nejde.
     */
    public static List<Dart> findCheckout(int remaining, int dartsLeft) {
        if (remaining < 2 || remaining > 170 || dartsLeft < 1) return List.of();
        int darts = Math.min(dartsLeft, 3);
        int key = remaining * 4 + darts;
        List<Dart> cached = CACHE.get(key);
        if (cached != null) return cached;

        List<Dart> result = List.of();
        for (int n = 1; n <= darts && result.isEmpty(); n++) {
            result = search(remaining, n);
        }
        CACHE.put(key, result);
        return result;
    }

    /** Doporučení pro zbývající skóre a počet šipek, které hráč v kole ještě má. */
    public static Advice advise(int remaining, int dartsLeft) {
        if (remaining < 2 || dartsLeft < 1) return Advice.NONE;
        List<Dart> route = findCheckout(remaining, dartsLeft);
        if (!route.isEmpty()) return new Advice(route, true);
        return new Advice(setupDart(remaining, dartsLeft), false);
    }

    // ---------------------------------------------------------------- interní

    private static final class Best {
        int cost = Integer.MAX_VALUE;
        Dart[] route;
    }

    private static List<Dart> search(int remaining, int n) {
        Best best = new Best();
        dfs(remaining, 0, n, 0, new Dart[n], best);
        return best.route == null ? List.of() : List.of(best.route);
    }

    private static void dfs(int rem, int idx, int n, int cost, Dart[] cur, Best best) {
        if (idx == n - 1) {
            for (int f = 0; f < FINISH.size(); f++) {
                Dart d = FINISH.get(f);
                if (d.score() == rem) {
                    int total = cost + 3 * f;
                    if (total < best.cost) {
                        best.cost = total;
                        cur[idx] = d;
                        best.route = cur.clone();
                    }
                    return;
                }
            }
            return;
        }
        for (int s = 0; s < SETUP.size(); s++) {
            Dart d = SETUP.get(s);
            int rest = rem - d.score();
            if (rest < 2) continue; // zbytek musí jít ještě zavřít (min. D1)
            cur[idx] = d;
            dfs(rest, idx + 1, n, cost + s, cur, best);
        }
    }

    private static List<Dart> setupDart(int remaining, int dartsLeft) {
        if (dartsLeft == 1) {
            // poslední šipka kola: nechat co nejlepší zdvojení na další kolo
            Dart best = null;
            int bestRank = Integer.MAX_VALUE;
            for (Dart d : SETUP_NO_BULL) {
                int left = remaining - d.score();
                if (left < 2 || left > 40 || left % 2 != 0) continue;
                int rank = FINISH_RANK[left / 2];
                if (rank < bestRank) {
                    bestRank = rank;
                    best = d;
                }
            }
            if (best != null) return List.of(best);
        }
        // jinak co nejvíc bodů, aby hráč nepřehodil
        for (Dart d : SETUP_NO_BULL) {
            if (remaining - d.score() >= 2) return List.of(d);
        }
        return List.of();
    }
}
