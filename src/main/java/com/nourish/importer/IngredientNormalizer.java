package com.nourish.importer;

import java.util.Locale;
import java.util.Map;

public final class IngredientNormalizer {
    private IngredientNormalizer() {}

    private static final Map<String, String> SYNONYMS = Map.of(
            "plain flour", "flour wheat white all purpose",
            "caster sugar", "sugars granulated",
            "icing sugar", "sugars powdered",
            "coriander", "coriander cilantro leaves raw",
            "aubergine", "eggplant raw",
            "courgette", "squash summer zucchini",
            "double cream", "cream fluid heavy whipping",
            "spring onions", "onions spring scallions");

    /** Lower case, letters only, single spaces. The original text is always kept separately. */
    public static String normalize(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char ch : raw.toLowerCase(Locale.ROOT).toCharArray()) {
            sb.append(Character.isLetter(ch) ? ch : ' ');
        }
        return String.join(" ", sb.toString().trim().split(" +"));
    }

    /** The words to search USDA with. */
    public static String searchTerm(String normalized) {
        return SYNONYMS.getOrDefault(normalized, normalized);
    }
}
