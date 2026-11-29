
package com.nourish.program.dto;

import com.nourish.profile.Goal;
import com.nourish.program.ProgramStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ProgramResponse(
        Long id, Long profileId, Goal goal,
        Integer dailyCalorieTarget, Integer dailyProteinTarget,
        BigDecimal avgDailyBudget, Integer avgMaxCookingTime,
        LocalDate startDate, LocalDate endDate, Integer durationDays,
        ProgramStatus status
) {}
