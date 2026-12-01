package com.nourish.recommendation;

import com.nourish.meal.Meal;
import java.util.Set;

public record Dislikes(Set<Long> mealIds, Set<String> ingredients, Set<String> categories) {
    public boolean excludes(Meal m) {
        return mealIds.contains(m.getId())
                || ingredients.contains(m.getMainIngredient())
                || categories.contains(m.getCategory());
    }
}

