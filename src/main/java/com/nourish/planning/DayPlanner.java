package com.nourish.planning;

import com.nourish.meal.Meal;
import com.nourish.meal.MealType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static com.nourish.planning.PlanningRules.SHARE;
import static com.nourish.planning.PlanningRules.SLOTS;

@Component
public class DayPlanner {
    private final MealRanker ranker;

    public DayPlanner(MealRanker ranker) {
        this.ranker = ranker;
    }

    /** Returns [breakfast, lunch, dinner] or throws if a slot cannot be filled. */
    public List<Meal> pickDay(List<Meal> all, DayInputs in) {
        List<Meal> chosen = new ArrayList<>();
        BigDecimal spent = BigDecimal.ZERO;

        for (int i = 0; i < SLOTS.size(); i++) {
            MealType slot = SLOTS.get(i);

            BigDecimal reserve = BigDecimal.ZERO;
            for (int j = i + 1; j < SLOTS.size(); j++) {
                reserve = reserve.add(ranker.cheapestCost(
                        all, SLOTS.get(j), in.diet(), in.maxCooking(), in.dislikes()));
            }
            BigDecimal cap = in.dailyBudget().subtract(spent).subtract(reserve);
            int target = (int) Math.round(in.dailyCalories() * SHARE.get(slot));

            RankContext ctx = new RankContext(in.goal(), in.diet(), slot, target,
                    in.maxCooking(), cap, new HashSet<>(), in.recentMealIds(),
                    new HashSet<>(), in.weights(), in.dislikes());

            Meal best = ranker.rank(all, ctx).stream().findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "No suitable meal available for " + slot));
            chosen.add(best);
            spent = spent.add(best.getEstimatedCost());
        }
        return chosen;
    }
}
