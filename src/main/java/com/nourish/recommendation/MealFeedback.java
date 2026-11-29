package com.nourish.recommendation;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "meal_feedback")
public class MealFeedback {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false)
    private Long profileId;

    @Column(name = "meal_id", nullable = false)
    private Long mealId;

    @Column(name = "planned_meal_id")
    private Long plannedMealId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private FeedbackEvent event;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected MealFeedback() {}

    public MealFeedback(Long profileId, Long mealId, Long plannedMealId, FeedbackEvent event) {
        this.profileId = profileId;
        this.mealId = mealId;
        this.plannedMealId = plannedMealId;
        this.event = event;
    }

    public Long getMealId() { return mealId; }
    public Long getPlannedMealId() { return plannedMealId; }
    public FeedbackEvent getEvent() { return event; }
}

