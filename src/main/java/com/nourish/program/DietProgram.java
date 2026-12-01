package com.nourish.program;

import com.nourish.profile.Goal;
import com.nourish.profile.UserProfile;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "diet_programs")
public class DietProgram {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id", nullable = false)
    private UserProfile profile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Goal goal;

    @Column(name = "daily_calorie_target", nullable = false)
    private Integer dailyCalorieTarget;

    @Column(name = "daily_protein_target", nullable = false)
    private Integer dailyProteinTarget;

    @Column(name = "avg_daily_budget", nullable = false, precision = 10, scale = 2)
    private BigDecimal avgDailyBudget;

    @Column(name = "avg_max_cooking_time", nullable = false)
    private Integer avgMaxCookingTime;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "duration_days", nullable = false)
    private Integer durationDays;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProgramStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected DietProgram() {}

    public DietProgram(UserProfile profile, Goal goal, Integer calories, Integer protein,
                       BigDecimal budget, Integer cookingTime, LocalDate startDate, Integer days) {
        this.profile = profile;
        this.goal = goal;
        this.dailyCalorieTarget = calories;
        this.dailyProteinTarget = protein;
        this.avgDailyBudget = budget;
        this.avgMaxCookingTime = cookingTime;
        this.startDate = startDate;
        this.durationDays = days;
        this.status = ProgramStatus.ACTIVE;
    }

    public Long getId() { return id; }
    public UserProfile getProfile() { return profile; }
    public Goal getGoal() { return goal; }
    public Integer getDailyCalorieTarget() { return dailyCalorieTarget; }
    public Integer getDailyProteinTarget() { return dailyProteinTarget; }
    public BigDecimal getAvgDailyBudget() { return avgDailyBudget; }
    public Integer getAvgMaxCookingTime() { return avgMaxCookingTime; }
    public LocalDate getStartDate() { return startDate; }
    public Integer getDurationDays() { return durationDays; }
    public LocalDate getEndDate() { return startDate.plusDays(durationDays - 1); }
    public ProgramStatus getStatus() { return status; }
    public void setStatus(ProgramStatus status) { this.status = status; }
}
