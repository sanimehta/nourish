package com.nourish.planning;

import com.nourish.planning.dto.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class DayController {
    private final DayService service;

    public DayController(DayService service) {
        this.service = service;
    }

    public record StatusRequest(@NotNull MealStatus status) {}
    public record ChooseRequest(@NotNull Long mealId) {}
    public record ModeRequest(@NotNull DayMode mode) {}

    @GetMapping("/programs/{programId}/today")
    public DayResponse today(@PathVariable("programId") Long programId) {
        return service.day(programId, LocalDate.now());
    }

    @GetMapping("/programs/{programId}/days/{date}")
    public DayResponse day(@PathVariable("programId") Long programId,
                           @PathVariable("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.day(programId, date);
    }

    @GetMapping("/planned-meals/{id}/alternatives")
    public List<MealOption> alternatives(@PathVariable("id") Long id,
                                         @RequestParam(name = "limit", defaultValue = "5") int limit) {
        return service.alternatives(id, limit);
    }

    @PostMapping("/planned-meals/{id}/swipe")
    public DayResponse swipe(@PathVariable("id") Long id) {
        return service.swipe(id);
    }

    @PostMapping("/planned-meals/{id}/choose")
    public DayResponse choose(@PathVariable("id") Long id, @Valid @RequestBody ChooseRequest body) {
        return service.choose(id, body.mealId());
    }

    @PatchMapping("/planned-meals/{id}/status")
    public DayResponse status(@PathVariable("id") Long id, @Valid @RequestBody StatusRequest body) {
        return service.updateStatus(id, body.status());
    }

    @PostMapping("/plans/{planId}/mode")
    public DayResponse mode(@PathVariable("planId") Long planId, @Valid @RequestBody ModeRequest body) {
        return service.setMode(planId, body.mode());
    }
}
