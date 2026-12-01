package com.nourish.planning;

import com.nourish.profile.DietaryPreference;
import com.nourish.profile.Goal;
import com.nourish.recommendation.Dislikes;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

public record DayInputs(
        Goal goal,
        DietaryPreference diet,
        int dailyCalories,
        BigDecimal dailyBudget,
        int maxCooking,
        Set<Long> recentMealIds,
        Map<String, Double> weights,
        Dislikes dislikes) {}
