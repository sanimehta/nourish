package com.nourish.importer;

import com.nourish.importer.FoodMatcher.Candidate;
import com.nourish.importer.FoodMatcher.MatchResult;
import com.nourish.importer.MeasureParser.ParsedMeasure;
import com.nourish.importer.NutritionCalculator.Line;
import com.nourish.importer.NutritionCalculator.Totals;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

@Service
public class NutritionService {
    private static final Logger log = LoggerFactory.getLogger(NutritionService.class);

    // negligible calories: left out of totals and out of the completeness check
    private static final Set<String> NEGLIGIBLE = Set.of("water", "ice", "ice water",
            "boiling water", "cold water", "warm water", "salt", "pepper", "black pepper", "white pepper");

    public record Summary(int recipes, int complete, int partial, int awaitingReview, int failed) {}

    public record LineRow(Long id, Long ingredientId, String name, String normalizedName,
                          String measure, String conversionStatus, String matchStatus) {}

    private final JdbcClient jdbc;
    private final UsdaClient usda;
    private final TransactionTemplate tx;

    public NutritionService(JdbcClient jdbc, UsdaClient usda, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.usda = usda;
        this.tx = tx;
    }

    // ---------- automatic pass ----------

    public Summary process(Long onlyRecipeId) {
        usda.requireKey();
        List<Long> ids = onlyRecipeId != null ? List.of(onlyRecipeId)
                : jdbc.sql("select id from recipes where nutrition_status = 'PENDING' order by id")
                .query(Long.class).list();
        int complete = 0, partial = 0, review = 0, failed = 0;
        for (Long id : ids) {
            try {
                String status = tx.execute(s -> processRecipe(id));
                if ("COMPLETE".equals(status)) complete++;
                else if ("PARTIAL".equals(status)) partial++;
                else review++;
            } catch (Exception e) {
                failed++;
                log.warn("Nutrition failed for recipe {}: {}", id, e.getMessage());
            }
        }
        return new Summary(ids.size(), complete, partial, review, failed);
    }

    private String processRecipe(Long recipeId) {
        Set<Long> searched = new HashSet<>();
        for (LineRow line : lines(recipeId)) {
            if ("PENDING".equals(line.matchStatus()) && searched.add(line.ingredientId())) {
                match(line.ingredientId(), line.normalizedName());
            }
            if ("PENDING".equals(line.conversionStatus())) {
                convert(line);
            }
        }
        syncMatches(recipeId);
        return recalculate(recipeId);
    }

    private List<LineRow> lines(Long recipeId) {
        return jdbc.sql("""
                select ri.id as id, i.id as ingredient_id, i.name as name,
                       i.normalized_name as normalized_name, ri.source_measure_text as measure,
                       ri.conversion_status as conversion_status, i.match_status as match_status
                from recipe_ingredients ri join ingredients i on i.id = ri.ingredient_id
                where ri.recipe_id = :r order by ri.position
                """)
                .param("r", recipeId).query(LineRow.class).list();
    }

    private void match(Long ingredientId, String normalized) {
        String term = IngredientNormalizer.searchTerm(normalized);
        try {
            List<Candidate> candidates = usda.search(term).stream()
                    .map(UsdaClient.UsdaFood::toCandidate)
                    .filter(c -> c.fdcId() != null).toList();
            Optional<MatchResult> best = FoodMatcher.best(term, candidates);

            if (best.isEmpty()) {
                jdbc.sql("""
                        update ingredients set match_status = 'UNMATCHED',
                            match_note = 'No confident USDA match', matched_at = now()
                        where id = :id
                        """)
                        .param("id", ingredientId).update();
                return;
            }
            Candidate c = best.get().candidate();
            saveFood(c);
            // a weaker match is stored but waits for review and is left out of totals
            jdbc.sql("""
                    update ingredients set fdc_id = :fdc, match_status = :status,
                        match_confidence = :conf, match_note = :note, matched_at = now()
                    where id = :id
                    """)
                    .param("fdc", c.fdcId()).param("status", best.get().status().name())
                    .param("conf", best.get().confidence()).param("note", c.description())
                    .param("id", ingredientId).update();
        } catch (RestClientException e) {
            // leave the ingredient PENDING so a later run tries again
            log.warn("USDA lookup failed for '{}': {}", term, e.getMessage());
        }
    }

    private void saveFood(Candidate c) {
        jdbc.sql("""
                insert into food_nutrients (fdc_id, food_description, energy_kcal_per_100g,
                    protein_g_per_100g, carbohydrate_g_per_100g, fat_g_per_100g, data_type, retrieved_at)
                values (:fdc, :d, :k, :p, :c, :f, :t, now())
                on conflict (fdc_id) do update set
                    food_description = excluded.food_description,
                    energy_kcal_per_100g = excluded.energy_kcal_per_100g,
                    protein_g_per_100g = excluded.protein_g_per_100g,
                    carbohydrate_g_per_100g = excluded.carbohydrate_g_per_100g,
                    fat_g_per_100g = excluded.fat_g_per_100g,
                    data_type = excluded.data_type, retrieved_at = now()
                """)
                .param("fdc", c.fdcId()).param("d", c.description()).param("k", c.kcal())
                .param("p", c.protein()).param("c", c.carbs()).param("f", c.fat())
                .param("t", c.dataType()).update();
    }

    private void convert(LineRow line) {
        if (NEGLIGIBLE.contains(line.normalizedName())) {
            jdbc.sql("""
                    update recipe_ingredients set conversion_status = 'IGNORED',
                        conversion_note = 'Negligible calories; left out of totals'
                    where id = :id
                    """)
                    .param("id", line.id()).update();
            return;
        }
        ParsedMeasure p = MeasureParser.parse(line.measure());
        jdbc.sql("""
                update recipe_ingredients set quantity_value = :q, quantity_unit = :u,
                    quantity_grams = :g, conversion_status = :s, conversion_note = :n
                where id = :id
                """)
                .param("q", p.quantity()).param("u", p.unit()).param("g", p.grams())
                .param("s", p.status().name()).param("n", p.note()).param("id", line.id()).update();
    }

    /** Copies each ingredient's match onto its recipe lines, as the addendum's table design asks. */
    private void syncMatches(Long recipeId) {
        jdbc.sql("""
                update recipe_ingredients ri set fdc_id = i.fdc_id, match_confidence = i.match_confidence
                from ingredients i where ri.ingredient_id = i.id and ri.recipe_id = :r
                """)
                .param("r", recipeId).update();
    }

    // ---------- totals ----------

    public String recalculate(Long recipeId) {
        List<Line> lines = jdbc.sql("""
                select ri.conversion_status, ri.quantity_grams, i.match_status,
                       f.energy_kcal_per_100g, f.protein_g_per_100g,
                       f.carbohydrate_g_per_100g, f.fat_g_per_100g
                from recipe_ingredients ri
                join ingredients i on i.id = ri.ingredient_id
                left join food_nutrients f on f.fdc_id = i.fdc_id
                where ri.recipe_id = :r order by ri.position
                """)
                .param("r", recipeId)
                .query((rs, rowNum) -> {
                    String conversion = rs.getString("conversion_status");
                    String match = rs.getString("match_status");
                    boolean ignored = "IGNORED".equals(conversion);
                    boolean gramsKnown = "CONVERTED".equals(conversion) || "MANUAL".equals(conversion);
                    boolean matched = "MATCHED".equals(match) || "MANUAL".equals(match);
                    return new Line(gramsKnown ? number(rs, "quantity_grams") : null, ignored,
                            matched ? number(rs, "energy_kcal_per_100g") : null,
                            matched ? number(rs, "protein_g_per_100g") : null,
                            matched ? number(rs, "carbohydrate_g_per_100g") : null,
                            matched ? number(rs, "fat_g_per_100g") : null);
                }).list();

        Totals t = NutritionCalculator.calculate(lines);
        boolean hasTotals = t.status() == NutritionStatus.COMPLETE
                || t.status() == NutritionStatus.PARTIAL;
        jdbc.sql("""
                update recipes set nutrition_status = :s, calories_total = :k, protein_total = :p,
                    carbohydrates_total = :c, fat_total = :f
                where id = :id
                """)
                .param("s", t.status().name())
                .param("k", hasTotals ? round1(t.kcal()) : null)
                .param("p", hasTotals ? round1(t.protein()) : null)
                .param("c", hasTotals ? round1(t.carbs()) : null)
                .param("f", hasTotals ? round1(t.fat()) : null)
                .param("id", recipeId).update();
        return t.status().name();
    }

    private static double round1(double x) { return Math.round(x * 10.0) / 10.0; }

    private static Double number(ResultSet rs, String column) throws SQLException {
        BigDecimal v = rs.getBigDecimal(column);
        return v == null ? null : v.doubleValue();
    }

    // ---------- review operations ----------

    /** Accept the proposed match for an ingredient that was waiting for review. */
    public int approveMatch(Long ingredientId) {
        Integer changed = tx.execute(s -> jdbc.sql("""
                update ingredients set match_status = 'MANUAL', match_confidence = 'MANUAL'
                where id = :id and match_status = 'NEEDS_REVIEW' and fdc_id is not null
                """)
                .param("id", ingredientId).update());
        if (changed == null || changed == 0) {
            throw new IllegalStateException("That ingredient has no proposed match waiting for review");
        }
        return recalculateRecipesUsing(ingredientId);
    }

    /** Point an ingredient at a USDA food you chose yourself. */
    public int setManualMatch(Long ingredientId, long fdcId) {
        UsdaClient.UsdaFood food = usda.food(fdcId)
                .orElseThrow(() -> new IllegalArgumentException("No USDA food with id " + fdcId));
        Candidate c = food.toCandidate();
        if (c.fdcId() == null) throw new IllegalArgumentException("USDA returned no id for " + fdcId);
        tx.executeWithoutResult(s -> {
            saveFood(c);
            jdbc.sql("""
                    update ingredients set fdc_id = :fdc, match_status = 'MANUAL',
                        match_confidence = 'MANUAL', match_note = :note, matched_at = now()
                    where id = :id
                    """)
                    .param("fdc", c.fdcId()).param("note", c.description())
                    .param("id", ingredientId).update();
        });
        return recalculateRecipesUsing(ingredientId);
    }

    /** Enter the weight of one recipe line yourself, for example after weighing a cup. */
    public String setManualGrams(Long lineId, double grams) {
        Long recipeId = jdbc.sql("""
                update recipe_ingredients set quantity_grams = :g, conversion_status = 'MANUAL',
                    conversion_note = 'Entered by hand'
                where id = :id returning recipe_id
                """)
                .param("g", grams).param("id", lineId)
                .query(Long.class).optional()
                .orElseThrow(() -> new IllegalArgumentException("Recipe line not found"));
        return tx.execute(s -> recalculate(recipeId));
    }

    private int recalculateRecipesUsing(Long ingredientId) {
        List<Long> recipes = jdbc.sql(
                        "select distinct recipe_id from recipe_ingredients where ingredient_id = :i")
                .param("i", ingredientId).query(Long.class).list();
        for (Long r : recipes) {
            tx.executeWithoutResult(s -> {
                syncMatches(r);
                recalculate(r);
            });
        }
        return recipes.size();
    }
}
