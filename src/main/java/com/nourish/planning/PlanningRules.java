package com.nourish.planning;

import com.nourish.meal.MealType;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public final class PlanningRules {
    private PlanningRules() {}

    public static final List<MealType> SLOTS =
            List.of(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER);

    public static final Map<MealType, LocalTime> TIMES = Map.of(
            MealType.BREAKFAST, LocalTime.of(8, 0),
            MealType.LUNCH, LocalTime.of(13, 0),
            MealType.DINNER, LocalTime.of(19, 0));

    public static final Map<MealType, Double> SHARE = Map.of(
            MealType.BREAKFAST, 0.25,
            MealType.LUNCH, 0.35,
            MealType.DINNER, 0.40);

    public static final double SLOT_CALORIE_CAP_FACTOR = 1.5;
    public static final double CALORIE_FIT_WEIGHT = 0.05;
    public static final int QUICK_LIMIT_MINUTES = 20;
    public static final int RECENCY_DAYS = 3;
    public static final double RECENCY_PENALTY = 30;
    public static final double SAME_DAY_SWIPE_PENALTY = 25;

    public static final double CHOSEN_DELTA = 1.0;
    public static final double COMPLETED_DELTA = 1.5;
    public static final double WEIGHT_LIMIT = 5.0;
    public static final double POINTS_PER_WEIGHT = 4.0;
    public static final double PREFERENCE_LIMIT = 16.0;
}
