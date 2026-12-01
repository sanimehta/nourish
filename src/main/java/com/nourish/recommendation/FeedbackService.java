package com.nourish.recommendation;

import com.nourish.meal.Meal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashMap;
import java.util.Map;

import static com.nourish.planning.PlanningRules.CHOSEN_DELTA;
import static com.nourish.planning.PlanningRules.COMPLETED_DELTA;

@Service
public class FeedbackService {
    private final MealFeedbackRepository feedbackRepo;
    private final PreferenceWeightRepository weightRepo;

    public FeedbackService(MealFeedbackRepository feedbackRepo,
                           PreferenceWeightRepository weightRepo) {
        this.feedbackRepo = feedbackRepo;
        this.weightRepo = weightRepo;
    }

    @Transactional
    public void record(Long profileId, Meal meal, Long plannedMealId, FeedbackEvent event) {
        feedbackRepo.save(new MealFeedback(profileId, meal.getId(), plannedMealId, event));
        double delta = switch (event) {
            case CHOSEN -> CHOSEN_DELTA;
            case COMPLETED -> COMPLETED_DELTA;
            default -> 0.0;
        };
        if (delta != 0.0) {
            bump(profileId, "CATEGORY:" + meal.getCategory(), meal.getCategory(), delta);
            bump(profileId, "INGREDIENT:" + meal.getMainIngredient(), meal.getMainIngredient(), delta);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Double> weights(Long profileId) {
        Map<String, Double> result = new HashMap<>();
        weightRepo.findByProfileId(profileId)
                .forEach(w -> result.put(w.getAttributeKey(), w.getWeight()));
        return result;
    }

    private void bump(Long profileId, String key, String value, double delta) {
        if ("OTHER".equals(value)) return;   // unlabelled meals teach nothing
        PreferenceWeight w = weightRepo.findByProfileIdAndAttributeKey(profileId, key)
                .orElseGet(() -> new PreferenceWeight(profileId, key));
        w.add(delta);
        weightRepo.save(w);
    }
}
