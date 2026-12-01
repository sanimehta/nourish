package com.nourish.importer;

import java.util.*;

public final class FoodMatcher {
    private FoodMatcher() {}

    public static final int ACCEPT_SCORE = 85;
    public static final int REVIEW_SCORE = 70;

    public record Candidate(Long fdcId, String description, String dataType,
                            Double kcal, Double protein, Double carbs, Double fat) {}

    public record MatchResult(Candidate candidate, int score, MatchStatus status) {
        public String confidence() { return score >= ACCEPT_SCORE ? "HIGH" : "MEDIUM"; }
    }

    private static final Set<String> FORM_WORDS = Set.of(
            "powder", "dehydrated", "dried", "canned", "cooked", "fried", "roasted", "baked",
            "boiled", "frozen", "juice", "sauce", "babyfood", "infant", "imitation", "substitute",
            "mix", "drink", "beverage", "candy", "syrup", "flavored", "sweetened", "instant",
            "pickled", "smoked", "cured", "breaded", "stewed", "creamed");

    // words in a USDA description that say nothing about what the food is
    private static final Set<String> NEUTRAL = Set.of(
            "raw", "or", "and", "with", "without", "only", "the", "of", "in", "a", "all", "type",
            "include", "skin", "separable", "lean", "fat", "trimmed", "drained", "solid",
            "fresh", "whole", "unprepared", "as", "to", "form", "nfs", "ns");

    public static Optional<MatchResult> best(String ingredient, List<Candidate> candidates) {
        Set<String> want = tokens(ingredient);
        if (want.isEmpty()) return Optional.empty();

        MatchResult best = null;
        for (Candidate c : candidates) {
            Set<String> have = tokens(c.description());
            if (!have.containsAll(want)) continue;

            Set<String> forms = new HashSet<>(have);
            forms.retainAll(FORM_WORDS);
            forms.removeAll(want);
            if (!forms.isEmpty()) continue;   // a different form of the food

            int extras = 0;
            for (String t : have) {
                if (!want.contains(t) && !NEUTRAL.contains(t)) extras++;
            }
            int score = 100 - 4 * extras;
            if (have.contains("raw")) score += 10;
            if ("Foundation".equalsIgnoreCase(c.dataType())) score += 2;
            score = Math.min(score, 100);
            if (score < REVIEW_SCORE) continue;

            MatchStatus status = score >= ACCEPT_SCORE ? MatchStatus.MATCHED : MatchStatus.NEEDS_REVIEW;
            if (best == null || score > best.score()) {
                best = new MatchResult(c, score, status);
            }
        }
        return Optional.ofNullable(best);
    }

    static Set<String> tokens(String text) {
        Set<String> out = new LinkedHashSet<>();
        for (String w : IngredientNormalizer.normalize(text).split(" ")) {
            if (!w.isEmpty()) out.add(singular(w));
        }
        return out;
    }

    // deliberately simple: onions to onion, tomatoes to tomato, berries to berry
    static String singular(String w) {
        if (w.length() > 3 && w.endsWith("ies")) return w.substring(0, w.length() - 3) + "y";
        if (w.length() > 3 && w.endsWith("oes")) return w.substring(0, w.length() - 2);
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us")) {
            return w.substring(0, w.length() - 1);
        }
        return w;
    }
}
