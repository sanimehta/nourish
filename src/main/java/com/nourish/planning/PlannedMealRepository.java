package com.nourish.planning;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlannedMealRepository extends JpaRepository<PlannedMeal, Long> {
    List<PlannedMeal> findByMealPlanId(Long mealPlanId);
    @Query("select pm.meal.id from PlannedMeal pm "
            + "where pm.mealPlan.profile.id = :profileId "
            + "and pm.mealPlan.planDate between :from and :to")
    List<Long> findMealIdsPlannedBetween(@Param("profileId") Long profileId,
                                         @Param("from") LocalDate from,
                                         @Param("to") LocalDate to);


}
