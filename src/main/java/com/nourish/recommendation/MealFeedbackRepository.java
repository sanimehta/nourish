package com.nourish.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface MealFeedbackRepository extends JpaRepository<MealFeedback, Long> {
    List<MealFeedback> findByPlannedMealIdInAndEvent(
            Collection<Long> plannedMealIds, FeedbackEvent event);
}
