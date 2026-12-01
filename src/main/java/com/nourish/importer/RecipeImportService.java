package com.nourish.importer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class RecipeImportService {
    private static final Logger log = LoggerFactory.getLogger(RecipeImportService.class);

    public record ImportSummary(int requested, int inserted, int updated, int failed,
                                List<String> errors) {}

    private final TheMealDbClient client;
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public RecipeImportService(TheMealDbClient client, JdbcClient jdbc, TransactionTemplate tx) {
        this.client = client;
        this.jdbc = jdbc;
        this.tx = tx;
    }

    public ImportSummary importCategory(String category, int limit) {
        List<String> ids = client.idsByCategory(category).stream().limit(limit).toList();
        int inserted = 0, updated = 0, failed = 0;
        List<String> errors = new ArrayList<>();

        for (String id : ids) {
            try {
                Map<String, String> meal = client.lookup(id)
                        .orElseThrow(() -> new IllegalStateException("Recipe " + id + " not found"));
                Boolean isNew = tx.execute(status -> saveRecipe(meal));
                if (Boolean.TRUE.equals(isNew)) inserted++; else updated++;
            } catch (Exception e) {
                failed++;
                errors.add(id + ": " + e.getMessage());
                log.warn("Import failed for recipe {}: {}", id, e.getMessage());
            }
        }
        return new ImportSummary(ids.size(), inserted, updated, failed, errors);
    }

    /** Returns true when the recipe was new. */
    private boolean saveRecipe(Map<String, String> m) {
        String sourceId = m.get("idMeal");
        boolean existed = jdbc.sql(
                        "select count(*) from recipes where source = 'THEMEALDB' and source_recipe_id = :id")
                .param("id", sourceId).query(Long.class).single() > 0;

        Long recipeId = jdbc.sql("""
                insert into recipes (source, source_recipe_id, name, instructions, category,
                                     cuisine, image_url, last_imported_at)
                values ('THEMEALDB', :id, :name, :instructions, :category, :cuisine, :image, now())
                on conflict (source, source_recipe_id) do update set
                    name = excluded.name, instructions = excluded.instructions,
                    category = excluded.category, cuisine = excluded.cuisine,
                    image_url = excluded.image_url, last_imported_at = now()
                returning id
                """)
                .param("id", sourceId)
                .param("name", m.get("strMeal"))
                .param("instructions", m.get("strInstructions"))
                .param("category", m.get("strCategory"))
                .param("cuisine", m.get("strArea"))
                .param("image", m.get("strMealThumb"))
                .query(Long.class).single();

        // the source gives numbered pairs; skip empty ones and keep the measure text as written
        List<String[]> incoming = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            String name = clean(m.get("strIngredient" + i));
            if (name.isEmpty()) continue;
            incoming.add(new String[] { name, clean(m.get("strMeasure" + i)) });
        }

        List<String> existing = jdbc.sql("""
                select i.name || '|' || coalesce(ri.source_measure_text, '')
                from recipe_ingredients ri join ingredients i on i.id = ri.ingredient_id
                where ri.recipe_id = :r order by ri.position
                """)
                .param("r", recipeId).query(String.class).list();
        List<String> wanted = incoming.stream().map(p -> p[0] + "|" + p[1]).toList();

        if (!existing.equals(wanted)) {
            jdbc.sql("delete from recipe_ingredients where recipe_id = :r")
                    .param("r", recipeId).update();
            int position = 1;
            for (String[] p : incoming) {
                String normalized = IngredientNormalizer.normalize(p[0]);
                if (normalized.isEmpty()) normalized = p[0].toLowerCase();
                Long ingredientId = jdbc.sql("""
                        insert into ingredients (name, normalized_name) values (:name, :norm)
                        on conflict (normalized_name) do update set name = ingredients.name
                        returning id
                        """)
                        .param("name", p[0]).param("norm", normalized).query(Long.class).single();
                jdbc.sql("""
                        insert into recipe_ingredients
                            (recipe_id, ingredient_id, position, source_measure_text)
                        values (:r, :i, :p, :m)
                        """)
                        .param("r", recipeId).param("i", ingredientId)
                        .param("p", position++).param("m", p[1]).update();
            }
            // new or changed ingredients mean the nutrition must be worked out again
            jdbc.sql("""
                    update recipes set nutrition_status = 'PENDING', calories_total = null,
                        protein_total = null, carbohydrates_total = null, fat_total = null
                    where id = :r
                    """)
                    .param("r", recipeId).update();
        }
        return !existed;
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }
}
