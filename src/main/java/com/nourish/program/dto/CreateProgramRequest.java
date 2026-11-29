package com.nourish.program.dto;

import com.nourish.profile.Goal;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateProgramRequest(
        @NotNull Goal goal,
        @NotNull @Min(1200) @Max(5000) Integer dailyCalorieTarget,
        @NotNull @Min(20) @Max(300) Integer dailyProteinTarget,
        @NotNull @DecimalMin("0.01") BigDecimal avgDailyBudget,
        @NotNull @Min(1) Integer avgMaxCookingTime,
        @NotNull @FutureOrPresent LocalDate startDate,
        @NotNull @Min(7) @Max(90) Integer durationDays
) {}
