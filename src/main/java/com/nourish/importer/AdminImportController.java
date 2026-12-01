package com.nourish.importer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminImportController {
    private final RecipeImportService importer;
    private final NutritionService nutrition;
    private final CatalogueService catalogue;
    private final JdbcClient jdbc;

    public AdminImportController(RecipeImportService importer, NutritionService nutrition,
                                 CatalogueService catalogue, JdbcClient jdbc) {
        this.importer = importer;
        this.nutrition = nutrition;
        this.catalogue = catalogue;
        this.jdbc = jdbc;
    }

    public record ImportRequest(@NotBlank String category, @Min(1) @Max(50) Integer limit) {}
    public record MatchRequest(@NotNull Long fdcId) {}
    public record GramsRequest(@NotNull @Positive Double grams) {}

    // ----- import and calculate -----

    @PostMapping("/import/recipes")
    public RecipeImportService.ImportSummary importRecipes(@Valid @RequestBody ImportRequest body) {
        return importer.importCategory(body.category().trim(), body.limit() == null ? 10 : body.limit());
    }

    @PostMapping("/import/nutrition")
    public NutritionService.Summary calculate(
            @RequestParam(name = "recipeId", required = false) Long recipeId) {
        return nutrition.process(recipeId);
    }

    // ----- look at the data -----

    @GetMapping("/recipes")
    public List<Map<String, Object>> recipes(
            @RequestParam(name = "status", required = false) String status) {
        String base = "select id, name, category, nutrition_status, servings, calories_total, "
                + "protein_total, carbohydrates_total, fat_total, import_status from recipes ";
        var spec = jdbc.sql(status == null ? base + "order by id"
                : base + "where nutrition_status = :s order by id");
        if (status != null) spec = spec.param("s", status.toUpperCase());
        return spec.query().listOfRows();
    }

    @GetMapping("/recipes/{id}")
    public Map<String, Object> recipe(@PathVariable("id") Long id) {
        List<Map<String, Object>> rows = jdbc.sql("""
                select id, name, category, cuisine, nutrition_status, servings, calories_total,
                       protein_total, carbohydrates_total, fat_total, import_status, last_imported_at
                from recipes where id = :id
                """)
                .param("id", id).query().listOfRows();
        if (rows.isEmpty()) throw new IllegalArgumentException("Recipe not found");
        Map<String, Object> out = new LinkedHashMap<>(rows.get(0));
        out.put("lines", jdbc.sql("""
                select ri.id as line_id, ri.position, i.id as ingredient_id, i.name as ingredient,
                       ri.source_measure_text as measure, ri.conversion_status, ri.quantity_grams,
                       ri.conversion_note, i.match_status, i.match_confidence, i.fdc_id,
                       f.food_description, f.energy_kcal_per_100g, f.protein_g_per_100g,
                       f.carbohydrate_g_per_100g, f.fat_g_per_100g
                from recipe_ingredients ri
                join ingredients i on i.id = ri.ingredient_id
                left join food_nutrients f on f.fdc_id = i.fdc_id
                where ri.recipe_id = :id order by ri.position
                """)
                .param("id", id).query().listOfRows());
        return out;
    }

    // ----- review -----

    @PostMapping("/ingredients/{id}/approve")
    public Map<String, Object> approve(@PathVariable("id") Long id) {
        return Map.of("recipesRecalculated", nutrition.approveMatch(id));
    }

    @PostMapping("/ingredients/{id}/match")
    public Map<String, Object> match(@PathVariable("id") Long id, @Valid @RequestBody MatchRequest body) {
        return Map.of("recipesRecalculated", nutrition.setManualMatch(id, body.fdcId()));
    }

    @PostMapping("/recipe-lines/{id}/grams")
    public Map<String, Object> grams(@PathVariable("id") Long id, @Valid @RequestBody GramsRequest body) {
        return Map.of("nutritionStatus", nutrition.setManualGrams(id, body.grams()));
    }

    // ----- publish -----

    @PostMapping("/recipes/{id}/publish")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> publish(@PathVariable("id") Long id,
                                       @Valid @RequestBody CatalogueService.PublishRequest body) {
        return catalogue.publish(id, body);
    }
}
