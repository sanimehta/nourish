package com.nourish.importer;

import com.nourish.meal.DietType;
import com.nourish.meal.MealType;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class CatalogueService {
    static final int MIN_SERVING_KCAL = 150;
    static final int MAX_SERVING_KCAL = 1500;

    // obvious conflicts only; this is not an allergy check
    private static final Set<String> MEAT_FISH = Set.of("chicken", "beef", "pork", "lamb", "goat",
            "bacon", "ham", "sausage", "turkey", "duck", "veal", "mutton", "prawn", "shrimp", "fish",
            "salmon", "tuna", "cod", "anchovy", "mince", "steak", "chorizo", "salami", "lard",
            "gelatin", "gelatine", "crab", "lobster", "mussel", "clam", "oyster", "squid",
            "sardine", "mackerel", "haddock");
    private static final Set<String> ANIMAL = Set.of("milk", "butter", "cheese", "cream", "yogurt",
            "yoghurt", "egg", "honey", "ghee", "mayonnaise", "parmesan", "mozzarella", "feta",
            "cheddar", "ricotta", "whey", "custard", "buttermilk");
    // coconut milk, peanut butter and similar are plant foods
    private static final Set<String> PLANT = Set.of("coconut", "almond", "soy", "soya", "oat",
            "peanut", "cocoa", "cashew", "rice", "hazelnut", "nut", "vegan");

    public record PublishRequest(
            @NotNull @Min(1) Integer servings,
            @NotNull MealType mealType,
            @NotNull DietType dietType,
            @NotNull @Min(1) Integer preparationTime,
            @NotNull @DecimalMin("0.01") BigDecimal estimatedCost,
            @NotBlank @Pattern(regexp = "[A-Z_]+") String mainIngredient,
            String category) {}

    private final JdbcClient jdbc;

    public CatalogueService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Map<String, Object> publish(Long recipeId, PublishRequest r) {
        List<Map<String, Object>> rows = jdbc.sql("select * from recipes where id = :id")
                .param("id", recipeId).query().listOfRows();
        if (rows.isEmpty()) throw new IllegalArgumentException("Recipe not found");
        Map<String, Object> recipe = rows.get(0);

        if (!"COMPLETE".equals(recipe.get("nutrition_status"))) {
            throw new IllegalStateException("Only recipes with COMPLETE nutrition can be published (this one is "
                    + recipe.get("nutrition_status") + ")");
        }

        BigDecimal servings = BigDecimal.valueOf(r.servings());
        int kcal = perServing(recipe.get("calories_total"), servings);
        int protein = perServing(recipe.get("protein_total"), servings);
        int carbs = perServing(recipe.get("carbohydrates_total"), servings);
        int fat = perServing(recipe.get("fat_total"), servings);
        if (kcal < MIN_SERVING_KCAL || kcal > MAX_SERVING_KCAL) {
            throw new IllegalArgumentException("That gives " + kcal + " kcal per serving. Check the servings count "
                    + "(allowed " + MIN_SERVING_KCAL + " to " + MAX_SERVING_KCAL + ").");
        }
        checkDiet(recipeId, r.dietType());

        Object recipeCategory = recipe.get("category");
        String category = r.category() != null && !r.category().isBlank() ? r.category()
                : recipeCategory != null ? recipeCategory.toString() : "OTHER";
        category = category.trim().toUpperCase(Locale.ROOT).replace(' ', '_');

        Long mealId = jdbc.sql("""
                insert into meals (name, meal_type, diet_type, preparation_time, calories, protein,
                                   carbohydrates, fat, estimated_cost, category, main_ingredient,
                                   source, source_recipe_id, nutrition_source)
                values (:name, :type, :diet, :prep, :kcal, :protein, :carbs, :fat, :cost,
                        :category, :main, 'THEMEALDB', :sid, 'USDA')
                on conflict (source, source_recipe_id) do update set
                    name = excluded.name, meal_type = excluded.meal_type,
                    diet_type = excluded.diet_type, preparation_time = excluded.preparation_time,
                    calories = excluded.calories, protein = excluded.protein,
                    carbohydrates = excluded.carbohydrates, fat = excluded.fat,
                    estimated_cost = excluded.estimated_cost, category = excluded.category,
                    main_ingredient = excluded.main_ingredient
                returning id
                """)
                .param("name", recipe.get("name")).param("type", r.mealType().name())
                .param("diet", r.dietType().name()).param("prep", r.preparationTime())
                .param("kcal", kcal).param("protein", protein).param("carbs", carbs).param("fat", fat)
                .param("cost", r.estimatedCost()).param("category", category)
                .param("main", r.mainIngredient()).param("sid", recipe.get("source_recipe_id"))
                .query(Long.class).single();

        jdbc.sql("""
                update recipes set servings = :s, preparation_time_minutes = :p,
                    import_status = 'PUBLISHED'
                where id = :id
                """)
                .param("s", r.servings()).param("p", r.preparationTime()).param("id", recipeId).update();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mealId", mealId);
        out.put("name", recipe.get("name"));
        out.put("caloriesPerServing", kcal);
        out.put("proteinPerServing", protein);
        out.put("carbohydratesPerServing", carbs);
        out.put("fatPerServing", fat);
        return out;
    }

    private static int perServing(Object total, BigDecimal servings) {
        return ((BigDecimal) total).divide(servings, 0, RoundingMode.HALF_UP).intValue();
    }

    private void checkDiet(Long recipeId, DietType diet) {
        if (diet == DietType.OMNIVORE) return;
        List<String> names = jdbc.sql("""
                select i.normalized_name from recipe_ingredients ri
                join ingredients i on i.id = ri.ingredient_id where ri.recipe_id = :r
                """)
                .param("r", recipeId).query(String.class).list();
        for (String name : names) {
            Set<String> words = new HashSet<>();
            for (String w : name.split(" ")) words.add(FoodMatcher.singular(w));
            for (String w : words) {
                if (MEAT_FISH.contains(w)) {
                    throw new IllegalArgumentException("Ingredient '" + name + "' conflicts with " + diet);
                }
            }
            if (diet == DietType.VEGAN && Collections.disjoint(words, PLANT)) {
                for (String w : words) {
                    if (ANIMAL.contains(w)) {
                        throw new IllegalArgumentException("Ingredient '" + name + "' conflicts with VEGAN");
                    }
                }
            }
        }
    }
}
