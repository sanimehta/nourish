package com.nourish.planning.dto;

import com.nourish.planning.DayMode;
import java.time.LocalDate;
import java.util.List;

public record DayResponse(
        Long planId, LocalDate date, DayMode mode,
        int calorieTarget, int proteinTarget,
        int caloriesLogged, int proteinLogged,
        int caloriesPlanned, int proteinPlanned,
        List<DayItem> items
) {}
