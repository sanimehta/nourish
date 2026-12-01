package com.nourish.importer;

import java.util.List;

public final class NutritionCalculator {
    private NutritionCalculator() {}

    /** grams and the four per-100-g values are null when unknown. */
    public record Line(Double grams, boolean ignored,
                       Double kcal100, Double protein100, Double carbs100, Double fat100) {}

    public record Totals(double kcal, double protein, double carbs, double fat,
                         NutritionStatus status, int counted, int considered) {}

    public static Totals calculate(List<Line> lines) {
        double kcal = 0, protein = 0, carbs = 0, fat = 0;
        int counted = 0, considered = 0;

        for (Line l : lines) {
            if (l.ignored()) continue;
            considered++;
            if (l.grams() == null || l.kcal100() == null || l.protein100() == null
                    || l.carbs100() == null || l.fat100() == null) continue;
            double factor = l.grams() / 100.0;
            kcal += factor * l.kcal100();
            protein += factor * l.protein100();
            carbs += factor * l.carbs100();
            fat += factor * l.fat100();
            counted++;
        }

        NutritionStatus status;
        if (considered == 0 || counted == 0) status = NutritionStatus.AWAITING_REVIEW;
        else if (counted == considered) status = NutritionStatus.COMPLETE;
        else status = NutritionStatus.PARTIAL;
        return new Totals(kcal, protein, carbs, fat, status, counted, considered);
    }
}
