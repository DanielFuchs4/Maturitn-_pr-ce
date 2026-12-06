package com.example.maturitni_prace;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Jedna šipka zapíchnutá do terče.
 * <ul>
 *   <li>number: 1–20 = číselné pole, 25 = bull, 0 = mimo terč</li>
 *   <li>multiplier: 1 = single, 2 = double, 3 = triple</li>
 * </ul>
 * Vnější bull (25 bodů) je single, vnitřní bull (50 bodů) je double – proto se
 * na něm dá hru ukončit.
 */
public record Dart(int number, int multiplier) {

    public static final Dart MISS = new Dart(0, 1);
    public static final Dart OUTER_BULL = new Dart(25, 1);
    public static final Dart BULL = new Dart(25, 2);

    public Dart {
        boolean ok = switch (number) {
            case 0 -> multiplier == 1;
            case 25 -> multiplier == 1 || multiplier == 2;
            default -> number >= 1 && number <= 20 && multiplier >= 1 && multiplier <= 3;
        };
        if (!ok) {
            throw new IllegalArgumentException("Neplatná šipka: " + number + " ×" + multiplier);
        }
    }

    public static Dart single(int number) {
        return new Dart(number, 1);
    }

    public static Dart dbl(int number) {
        return new Dart(number, 2);
    }

    public static Dart triple(int number) {
        return new Dart(number, 3);
    }

    public int score() {
        return number * multiplier;
    }

    public boolean isDouble() {
        return multiplier == 2;
    }

    public boolean isMiss() {
        return number == 0;
    }

    /** Krátký popisek: S20, D16, T19, 25, Bull, Mimo. */
    public String label() {
        if (number == 0) return "Mimo";
        if (number == 25) return multiplier == 2 ? "Bull" : "25";
        return (multiplier == 3 ? "T" : multiplier == 2 ? "D" : "S") + number;
    }

    /** Např. "T20 · S5 · D10". */
    public static String format(List<Dart> darts) {
        return darts.stream().map(Dart::label).collect(Collectors.joining(" · "));
    }
}
