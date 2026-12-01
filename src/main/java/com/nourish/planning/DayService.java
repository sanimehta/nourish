package com.nourish.planning;

import com.nourish.meal.Meal;
import com.nourish.meal.MealRepository;
import com.nourish.meal.MealType;
import com.nourish.planning.dto.*;
import com.nourish.profile.UserProfile;
import com.nourish.program.DietProgram;
import com.nourish.program.DietProgramRepository;
import com.nourish.program.ProgramStatus;
import com.nourish.recommendation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.nourish.planning.PlanningRules.*;

@Service
public class DayService {
    private final MealPlanRepository planRepo;
    private final PlannedMealRepository plannedRepo;
    private final MealRepository mealRepo;
    private final MealFeedbackRepository feedbackRepo;
    private final DietProgramRepository programRepo;
    private final MealRanker ranker;
    private final FeedbackService feedback;
    private final DislikeService dislikes;

    public DayService(MealPlanRepository planRepo, PlannedMealRepository plannedRepo,
                      MealRepository mealRepo, MealFeedbackRepository feedbackRepo,
                      DietProgramRepository programRepo, MealRanker ranker,
                      FeedbackService feedback, DislikeService dislikes) {
        this.planRepo = planRepo;
        this.plannedRepo = plannedRepo;
        this.mealRepo = mealRepo;
        this.feedbackRepo = feedbackRepo;
        this.programRepo = programRepo;
        this.ranker = ranker;
        this.feedback = feedback;
        this.dislikes = dislikes;
    }

    // ---------- reading ----------

    @Transactional(readOnly = true)
    public DayResponse day(Long programId, LocalDate date) {
        MealPlan plan = planRepo.findByProgramIdAndPlanDate(programId, date)
                .orElseThrow(() -> new IllegalArgumentException("No plan for " + date));
        return toResponse(plan, items(plan));
    }

    /** Peek at the next best options without changing anything. */
    @Transactional(readOnly = true)
    public List<MealOption> alternatives(Long plannedMealId, int limit) {
        PlannedMeal pm = loadScheduled(plannedMealId);
        MealPlan plan = pm.getMealPlan();
        return rankedFor(plan, pm, items(plan), true).stream()
                .limit(Math.max(1, limit)).map(this::toOption).toList();
    }

    // ---------- user actions ----------

    /** "Not today": remember the rejection for this slot, show the next best meal. */
    @Transactional
    public DayResponse swipe(Long plannedMealId) {
        PlannedMeal pm = loadScheduled(plannedMealId);
        MealPlan plan = pm.getMealPlan();
        List<PlannedMeal> items = items(plan);

        feedback.record(plan.getProfile().getId(), pm.getMeal(), pm.getId(), FeedbackEvent.SWIPED_AWAY);
        List<Meal> next = rankedFor(plan, pm, items, true);
        if (next.isEmpty()) throw new IllegalStateException("No more suggestions for this meal");

        pm.setMeal(next.get(0));
        return toResponse(plan, items);
    }

    /** Pick one of the alternatives. Locks the meal against automatic recalculation. */
    @Transactional
    public DayResponse choose(Long plannedMealId, Long mealId) {
        PlannedMeal pm = loadScheduled(plannedMealId);
        MealPlan plan = pm.getMealPlan();
        List<PlannedMeal> items = items(plan);

        Meal picked = rankedFor(plan, pm, items, false).stream()
                .filter(m -> m.getId().equals(mealId)).findFirst()
                .orElseThrow(() -> new IllegalStateException("That meal is not available for this slot"));

        pm.setMeal(picked);
        pm.setUserSelected(true);
        feedback.record(plan.getProfile().getId(), picked, pm.getId(), FeedbackEvent.CHOSEN);
        recompute(plan, items);
        return toResponse(plan, items);
    }

    /** Log a meal as eaten or skipped, then re-aim the rest of the day. */
    @Transactional
    public DayResponse updateStatus(Long plannedMealId, MealStatus status) {
        if (status == MealStatus.SCHEDULED) {
            throw new IllegalArgumentException("Status must be COMPLETED or SKIPPED");
        }
        PlannedMeal pm = loadScheduled(plannedMealId);
        MealPlan plan = pm.getMealPlan();
        List<PlannedMeal> items = items(plan);

        pm.setStatus(status);
        feedback.record(plan.getProfile().getId(), pm.getMeal(), pm.getId(),
                status == MealStatus.COMPLETED ? FeedbackEvent.COMPLETED : FeedbackEvent.SKIPPED);
        recompute(plan, items);
        return toResponse(plan, items);
    }

    /** QUICK replaces scheduled meals that take too long. HOME only restores the normal limit. */
    @Transactional
    public DayResponse setMode(Long planId, DayMode mode) {
        MealPlan plan = planRepo.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Plan not found"));
        DietProgram prog = requireProgram(plan);
        plan.setDayMode(mode);
        List<PlannedMeal> items = items(plan);

        if (mode == DayMode.QUICK) {
            int limit = cookingLimit(plan, prog);
            for (PlannedMeal pm : items) {
                if (pm.getStatus() != MealStatus.SCHEDULED
                        || pm.getMeal().getPreparationTime() <= limit) continue;
                Meal quick = rankedFor(plan, pm, items, false).stream().findFirst()
                        .orElseThrow(() -> new IllegalStateException(
                                "No quick option available for " + pm.getMeal().getMealType()));
                pm.setMeal(quick);
                pm.setUserSelected(false);
            }
        }
        return toResponse(plan, items);
    }

    // ---------- recalculation ----------

    /** Re-pick every scheduled meal the user did not choose themselves. */
    @Transactional
    public void recompute(MealPlan plan) {
        recompute(plan, items(plan));
    }

    private void recompute(MealPlan plan, List<PlannedMeal> items) {
        for (PlannedMeal pm : items) {
            if (pm.getStatus() != MealStatus.SCHEDULED || pm.isUserSelected()) continue;
            // if nothing is eligible the current meal stays
            rankedFor(plan, pm, items, false).stream().findFirst().ifPresent(pm::setMeal);
        }
    }

    /** Called after a new dislike: refresh today and every future day of the active program. */
    @Transactional
    public void recomputeUpcoming(Long profileId) {
        programRepo.findByProfileIdAndStatus(profileId, ProgramStatus.ACTIVE).ifPresent(program -> {
            LocalDate today = LocalDate.now();
            for (MealPlan plan : planRepo.findByProgramIdOrderByPlanDate(program.getId())) {
                if (!plan.getPlanDate().isBefore(today)) recompute(plan);
            }
        });
    }

    // ---------- ranking for one slot ----------

    private List<Meal> rankedFor(MealPlan plan, PlannedMeal target,
                                 List<PlannedMeal> items, boolean excludeCurrent) {
        DietProgram prog = requireProgram(plan);
        UserProfile profile = plan.getProfile();
        Long profileId = profile.getId();
        MealType slot = target.getMeal().getMealType();

        // meals swiped away today: never again for this slot; same ingredient is penalised everywhere today
        List<Long> plannedIds = items.stream().map(PlannedMeal::getId).toList();
        List<MealFeedback> swipes =
                feedbackRepo.findByPlannedMealIdInAndEvent(plannedIds, FeedbackEvent.SWIPED_AWAY);
        Set<Long> swipedForSlot = swipes.stream()
                .filter(f -> target.getId().equals(f.getPlannedMealId()))
                .map(MealFeedback::getMealId).collect(Collectors.toSet());
        Set<String> swipedIngredients = mealRepo.findAllById(
                        swipes.stream().map(MealFeedback::getMealId).toList()).stream()
                .map(Meal::getMainIngredient).collect(Collectors.toSet());

        Set<Long> excluded = new HashSet<>(swipedForSlot);
        if (excludeCurrent) excluded.add(target.getMeal().getId());

        LocalDate date = plan.getPlanDate();
        Set<Long> recent = new HashSet<>(plannedRepo.findMealIdsPlannedBetween(
                profileId, date.minusDays(RECENCY_DAYS), date.minusDays(1)));

        // the day's meals must never add up to more than the budget (skipped meals cost nothing)
        BigDecimal othersCost = items.stream()
                .filter(p -> !p.getId().equals(target.getId()) && p.getStatus() != MealStatus.SKIPPED)
                .map(p -> p.getMeal().getEstimatedCost())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cap = prog.getAvgDailyBudget().subtract(othersCost);

        RankContext ctx = new RankContext(prog.getGoal(), profile.getDietaryPreference(), slot,
                slotTarget(items, target, prog.getDailyCalorieTarget()),
                cookingLimit(plan, prog), cap, excluded, recent, swipedIngredients,
                feedback.weights(profileId), dislikes.forProfile(profileId));
        return ranker.rank(mealRepo.findAll(), ctx);
    }

    /**
     * Calories this slot should aim for: what is left of the day's target after eaten meals and
     * meals the user locked in, shared out by the slots that can still change.
     */
    private int slotTarget(List<PlannedMeal> items, PlannedMeal target, int dailyCalories) {
        MealType slot = target.getMeal().getMealType();
        double remaining = dailyCalories;
        double shareSum = SHARE.get(slot);

        for (PlannedMeal p : items) {
            if (p.getId().equals(target.getId())) continue;
            switch (p.getStatus()) {
                case COMPLETED -> remaining -= p.getMeal().getCalories();
                case SCHEDULED -> {
                    if (p.isUserSelected()) remaining -= p.getMeal().getCalories();
                    else shareSum += SHARE.get(p.getMeal().getMealType());
                }
                case SKIPPED -> { }
            }
        }
        double t = remaining * SHARE.get(slot) / shareSum;
        t = Math.max(0, Math.min(t, SHARE.get(slot) * dailyCalories * SLOT_CALORIE_CAP_FACTOR));
        return (int) Math.round(t);
    }

    private int cookingLimit(MealPlan plan, DietProgram prog) {
        return plan.getDayMode() == DayMode.QUICK
                ? Math.min(prog.getAvgMaxCookingTime(), QUICK_LIMIT_MINUTES)
                : prog.getAvgMaxCookingTime();
    }

    // ---------- helpers ----------

    private DietProgram requireProgram(MealPlan plan) {
        if (plan.getProgram() == null) {
            throw new IllegalArgumentException("This plan does not belong to a program");
        }
        return plan.getProgram();
    }

    private PlannedMeal loadScheduled(Long id) {
        PlannedMeal pm = plannedRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Planned meal not found"));
        if (pm.getStatus() != MealStatus.SCHEDULED) {
            throw new IllegalStateException("This meal has already been logged");
        }
        return pm;
    }

    private List<PlannedMeal> items(MealPlan plan) {
        return plannedRepo.findByMealPlanId(plan.getId()).stream()
                .sorted(Comparator.comparing(PlannedMeal::getScheduledTime)).toList();
    }

    private MealOption toOption(Meal m) {
        return new MealOption(m.getId(), m.getName(), m.getMealType(), m.getCategory(),
                m.getMainIngredient(), m.getCalories(), m.getProtein(), m.getCarbohydrates(),
                m.getFat(), m.getPreparationTime(), m.getEstimatedCost());
    }

    private DayResponse toResponse(MealPlan plan, List<PlannedMeal> items) {
        DietProgram prog = requireProgram(plan);
        int calLogged = 0, proLogged = 0, calPlanned = 0, proPlanned = 0;
        List<DayItem> out = new ArrayList<>();
        for (PlannedMeal pm : items) {
            Meal m = pm.getMeal();
            if (pm.getStatus() == MealStatus.COMPLETED) {
                calLogged += m.getCalories();
                proLogged += m.getProtein();
            }
            if (pm.getStatus() != MealStatus.SKIPPED) {
                calPlanned += m.getCalories();
                proPlanned += m.getProtein();
            }
            out.add(new DayItem(pm.getId(), m.getMealType(), pm.getScheduledTime(), m.getId(),
                    m.getName(), m.getCategory(), m.getMainIngredient(), m.getCalories(),
                    m.getProtein(), m.getCarbohydrates(), m.getFat(), m.getPreparationTime(),
                    m.getEstimatedCost(), pm.getStatus(), pm.isUserSelected()));
        }
        return new DayResponse(plan.getId(), plan.getPlanDate(), plan.getDayMode(),
                prog.getDailyCalorieTarget(), prog.getDailyProteinTarget(),
                calLogged, proLogged, calPlanned, proPlanned, out);
    }
}
