package com.nourish.planning;

import com.nourish.meal.MealType;
import com.nourish.profile.DietaryPreference;
import com.nourish.profile.Goal;
import com.nourish.recommendation.Dislikes;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

public record RankContext(
        Goal goal,
        DietaryPreference diet,
        MealType slot,
        int slotTargetCalories,
        int maxCookingTime,
        BigDecimal costCap,
        Set<Long> excludedMealIds,
        Set<Long> recentMealIds,
        Set<String> swipedIngredients,
        Map<String, Double> weights,
        Dislikes dislikes) {}
