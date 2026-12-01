package com.nourish.planning.dto;

import com.nourish.meal.MealType;
import java.math.BigDecimal;

public record MealOption(
        Long mealId, String name, MealType mealType, String category, String mainIngredient,
        Integer calories, Integer protein, Integer carbohydrates, Integer fat,
        Integer preparationTime, BigDecimal cost
) {}
