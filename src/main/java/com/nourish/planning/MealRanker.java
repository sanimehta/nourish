package com.nourish.planning;

import com.nourish.meal.Meal;
import com.nourish.meal.MealType;
import com.nourish.profile.DietaryPreference;
import com.nourish.recommendation.Dislikes;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static com.nourish.planning.PlanningRules.*;

@Component
public class MealRanker {
    private final MealEligibilityService eligibility;
    private final MealScoringService scoring;

    public MealRanker(MealEligibilityService eligibility, MealScoringService scoring) {
        this.eligibility = eligibility;
        this.scoring = scoring;
    }

    /** Hard filters first, then best score first. */
    public List<Meal> rank(Collection<Meal> all, RankContext c) {
        return all.stream()
                .filter(m -> m.getMealType() == c.slot())
                .filter(m -> eligibility.isDietCompatible(c.diet(), m.getDietType()))
                .filter(m -> eligibility.isWithinCookingLimit(m, c.maxCookingTime()))
                .filter(m -> m.getEstimatedCost().compareTo(c.costCap()) <= 0)
                .filter(m -> !c.excludedMealIds().contains(m.getId()))
                .filter(m -> !c.dislikes().excludes(m))
                .sorted(Comparator.comparingDouble((Meal m) -> score(m, c))
                        .reversed().thenComparing(Meal::getId))
                .toList();
    }

    public double score(Meal m, RankContext c) {
        double s = scoring.score(m, c.goal());
        s -= CALORIE_FIT_WEIGHT * Math.abs(m.getCalories() - c.slotTargetCalories());
        s += preference(m, c.weights());
        if (c.recentMealIds().contains(m.getId())) s -= RECENCY_PENALTY;
        if (c.swipedIngredients().contains(m.getMainIngredient())) s -= SAME_DAY_SWIPE_PENALTY;
        return s;
    }

    private double preference(Meal m, Map<String, Double> weights) {
        double raw = weights.getOrDefault("CATEGORY:" + m.getCategory(), 0.0)
                + weights.getOrDefault("INGREDIENT:" + m.getMainIngredient(), 0.0);
        return Math.max(-PREFERENCE_LIMIT, Math.min(PREFERENCE_LIMIT, POINTS_PER_WEIGHT * raw));
    }

    /** Cheapest meal that could fill a slot; used to reserve budget for later slots. */
    public BigDecimal cheapestCost(Collection<Meal> all, MealType slot,
                                   DietaryPreference diet, int maxCooking, Dislikes dislikes) {
        return all.stream()
                .filter(m -> m.getMealType() == slot)
                .filter(m -> eligibility.isDietCompatible(diet, m.getDietType()))
                .filter(m -> eligibility.isWithinCookingLimit(m, maxCooking))
                .filter(m -> !dislikes.excludes(m))
                .map(Meal::getEstimatedCost)
                .min(Comparator.naturalOrder())
                .orElseThrow(() -> new IllegalStateException("No suitable meal available for " + slot));
    }
}
