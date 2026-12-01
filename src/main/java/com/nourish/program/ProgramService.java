package com.nourish.program;

import com.nourish.meal.Meal;
import com.nourish.meal.MealRepository;
import com.nourish.planning.*;
import com.nourish.profile.UserProfile;
import com.nourish.profile.UserProfileRepository;
import com.nourish.program.dto.*;
import com.nourish.recommendation.DislikeService;
import com.nourish.recommendation.Dislikes;
import com.nourish.recommendation.FeedbackService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.nourish.planning.PlanningRules.*;

@Service
public class ProgramService {
    private final DietProgramRepository programRepo;
    private final UserProfileRepository profileRepo;
    private final MealRepository mealRepo;
    private final MealPlanRepository planRepo;
    private final PlannedMealRepository plannedRepo;
    private final DayPlanner planner;
    private final FeedbackService feedback;
    private final DislikeService dislikes;

    public ProgramService(DietProgramRepository programRepo, UserProfileRepository profileRepo,
                          MealRepository mealRepo, MealPlanRepository planRepo,
                          PlannedMealRepository plannedRepo, DayPlanner planner,
                          FeedbackService feedback, DislikeService dislikes) {
        this.programRepo = programRepo;
        this.profileRepo = profileRepo;
        this.mealRepo = mealRepo;
        this.planRepo = planRepo;
        this.plannedRepo = plannedRepo;
        this.planner = planner;
        this.feedback = feedback;
        this.dislikes = dislikes;
    }

    @Transactional
    public ProgramResponse create(Long profileId, CreateProgramRequest r) {
        UserProfile profile = profileRepo.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Profile not found"));

        LocalDate today = LocalDate.now();
        programRepo.findByProfileIdAndStatus(profileId, ProgramStatus.ACTIVE).ifPresent(p -> {
            if (p.getEndDate().isBefore(today)) {
                p.setStatus(ProgramStatus.COMPLETED);
                programRepo.saveAndFlush(p);
            } else {
                throw new IllegalStateException("An active program already exists. Cancel it first.");
            }
        });

        LocalDate start = r.startDate();
        LocalDate end = start.plusDays(r.durationDays() - 1);
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            if (planRepo.findByProfileIdAndPlanDate(profileId, d).isPresent()) {
                throw new IllegalStateException(
                        "A plan already exists for " + d + ". Choose a later start date.");
            }
        }

        DietProgram program = programRepo.save(new DietProgram(profile, r.goal(),
                r.dailyCalorieTarget(), r.dailyProteinTarget(), r.avgDailyBudget(),
                r.avgMaxCookingTime(), start, r.durationDays()));

        List<Meal> allMeals = mealRepo.findAll();
        Map<String, Double> weights = feedback.weights(profileId);
        Dislikes blocked = dislikes.forProfile(profileId);

        // meals planned in the 3 days before the start, oldest first
        Deque<Set<Long>> window = new ArrayDeque<>();
        for (int back = RECENCY_DAYS; back >= 1; back--) {
            LocalDate day = start.minusDays(back);
            window.addLast(new HashSet<>(plannedRepo.findMealIdsPlannedBetween(profileId, day, day)));
        }

        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            Set<Long> recent = new HashSet<>();
            window.forEach(recent::addAll);

            List<Meal> picks = planner.pickDay(allMeals, new DayInputs(r.goal(),
                    profile.getDietaryPreference(), r.dailyCalorieTarget(), r.avgDailyBudget(),
                    r.avgMaxCookingTime(), recent, weights, blocked));

            MealPlan plan = planRepo.save(new MealPlan(profile, d, program));
            for (int i = 0; i < picks.size(); i++) {
                plannedRepo.save(new PlannedMeal(plan, picks.get(i), TIMES.get(SLOTS.get(i))));
            }

            window.addLast(picks.stream().map(Meal::getId).collect(Collectors.toSet()));
            window.removeFirst();
        }
        return toResponse(program);
    }

    @Transactional(readOnly = true)
    public ProgramResponse get(Long programId) {
        return toResponse(programRepo.findById(programId)
                .orElseThrow(() -> new IllegalArgumentException("Program not found")));
    }

    @Transactional(readOnly = true)
    public ProgramResponse active(Long profileId) {
        return toResponse(programRepo.findByProfileIdAndStatus(profileId, ProgramStatus.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("No active program")));
    }

    @Transactional
    public ProgramResponse cancel(Long programId) {
        DietProgram program = programRepo.findById(programId)
                .orElseThrow(() -> new IllegalArgumentException("Program not found"));
        if (program.getStatus() != ProgramStatus.ACTIVE) {
            throw new IllegalStateException("This program is not active");
        }
        LocalDate today = LocalDate.now();
        for (MealPlan plan : planRepo.findByProgramIdOrderByPlanDate(programId)) {
            if (plan.getPlanDate().isBefore(today)) continue;   // past days stay as history
            List<PlannedMeal> items = plannedRepo.findByMealPlanId(plan.getId());
            boolean untouched = items.stream().allMatch(p -> p.getStatus() == MealStatus.SCHEDULED);
            if (untouched) {
                plannedRepo.deleteAll(items);
                planRepo.delete(plan);
            } else {
                plan.setStatus(PlanStatus.ARCHIVED);
            }
        }
        program.setStatus(ProgramStatus.CANCELLED);
        return toResponse(program);
    }

    private ProgramResponse toResponse(DietProgram p) {
        return new ProgramResponse(p.getId(), p.getProfile().getId(), p.getGoal(),
                p.getDailyCalorieTarget(), p.getDailyProteinTarget(), p.getAvgDailyBudget(),
                p.getAvgMaxCookingTime(), p.getStartDate(), p.getEndDate(),
                p.getDurationDays(), p.getStatus());
    }
}
