package com.nourish.importer;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MeasureParser {
    private MeasureParser() {}

    public record ParsedMeasure(ConversionStatus status, Double quantity, String unit,
                                Double grams, String note) {}

    // a quantity such as "1 1/2", "1/2", "0.5" or "200", then an optional unit word
    private static final Pattern START = Pattern.compile(
            "^([0-9]+[ ][0-9]+/[0-9]+|[0-9]+/[0-9]+|[0-9]+[.][0-9]+|[0-9]+)[ ]*([a-zA-Z]*)");

    public static ParsedMeasure parse(String measure) {
        if (measure == null || measure.isBlank()) {
            return review(null, null, "No measure given");
        }
        String text = measure.trim().toLowerCase(Locale.ROOT);
        Matcher m = START.matcher(text);
        if (!m.find()) return review(null, null, "No leading quantity: " + measure);

        double qty = quantity(m.group(1));
        String unit = m.group(2);
        if (Double.isNaN(qty)) return review(null, unit, "Could not read the quantity: " + measure);

        Double factor = switch (unit) {
            case "g", "gram", "grams" -> 1.0;
            case "kg", "kilo", "kilos", "kilogram", "kilograms" -> 1000.0;
            case "oz", "ounce", "ounces" -> 28.3495;
            case "lb", "lbs", "pound", "pounds" -> 453.592;
            default -> null;
        };
        if (factor == null) {
            return review(qty, unit.isEmpty() ? null : unit,
                    "Needs a per-food conversion or review: " + measure);
        }
        double grams = Math.round(qty * factor * 10.0) / 10.0;
        return new ParsedMeasure(ConversionStatus.CONVERTED, qty, unit, grams, "Converted from a mass unit");
    }

    private static ParsedMeasure review(Double qty, String unit, String note) {
        return new ParsedMeasure(ConversionStatus.NEEDS_REVIEW, qty, unit, null, note);
    }

    private static double quantity(String q) {
        double total = 0;
        for (String part : q.split(" ")) {
            if (part.contains("/")) {
                String[] f = part.split("/");
                double den = Double.parseDouble(f[1]);
                if (den == 0) return Double.NaN;
                total += Double.parseDouble(f[0]) / den;
            } else {
                total += Double.parseDouble(part);
            }
        }
        return total;
    }
}
