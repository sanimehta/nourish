package com.nourish.planning.dto;

import com.nourish.meal.MealType;
import com.nourish.planning.MealStatus;
import java.math.BigDecimal;
import java.time.LocalTime;

public record DayItem(
        Long plannedMealId, MealType slot, LocalTime time,
        Long mealId, String mealName, String category, String mainIngredient,
        Integer calories, Integer protein, Integer carbohydrates, Integer fat,
        Integer preparationTime, BigDecimal cost,
        MealStatus status, boolean userSelected
) {}
