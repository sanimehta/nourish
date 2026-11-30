CREATE TABLE recipes (
                         id BIGSERIAL PRIMARY KEY,
                         source VARCHAR(20) NOT NULL,
                         source_recipe_id VARCHAR(40) NOT NULL,
                         name VARCHAR(255) NOT NULL,
                         instructions TEXT,
                         category VARCHAR(60),
                         cuisine VARCHAR(60),
                         image_url VARCHAR(500),
                         preparation_time_minutes INT,            -- TheMealDB does not provide it; entered at publish
                         servings INT,                            -- NULL means unknown; entered at publish
                         import_status VARCHAR(20) NOT NULL DEFAULT 'IMPORTED',
                         nutrition_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                         calories_total NUMERIC(10,1),            -- whole recipe, not per serving
                         protein_total NUMERIC(10,1),
                         carbohydrates_total NUMERIC(10,1),
                         fat_total NUMERIC(10,1),
                         last_imported_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         UNIQUE (source, source_recipe_id)
);
CREATE INDEX idx_recipes_nutrition_status ON recipes(nutrition_status);

CREATE TABLE food_nutrients (
                                id BIGSERIAL PRIMARY KEY,
                                fdc_id BIGINT NOT NULL UNIQUE,
                                food_description VARCHAR(500) NOT NULL,
                                energy_kcal_per_100g NUMERIC(8,2),       -- NULL means USDA did not report it, never zero
                                protein_g_per_100g NUMERIC(8,2),
                                carbohydrate_g_per_100g NUMERIC(8,2),
                                fat_g_per_100g NUMERIC(8,2),
                                data_type VARCHAR(40),
                                retrieved_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE ingredients (
                             id BIGSERIAL PRIMARY KEY,
                             name VARCHAR(255) NOT NULL,
                             normalized_name VARCHAR(255) NOT NULL UNIQUE,
                             fdc_id BIGINT REFERENCES food_nutrients(fdc_id),
                             match_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                             match_confidence VARCHAR(10),
                             match_note VARCHAR(500),
                             matched_at TIMESTAMP
);

CREATE TABLE recipe_ingredients (
                                    id BIGSERIAL PRIMARY KEY,
                                    recipe_id BIGINT NOT NULL REFERENCES recipes(id) ON DELETE CASCADE,
                                    ingredient_id BIGINT NOT NULL REFERENCES ingredients(id),
                                    position INT NOT NULL,
                                    source_measure_text VARCHAR(120),        -- always kept exactly as the source wrote it
                                    quantity_value NUMERIC(10,3),
                                    quantity_unit VARCHAR(20),
                                    quantity_grams NUMERIC(10,2),
                                    conversion_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                                    conversion_note VARCHAR(255),
                                    fdc_id BIGINT REFERENCES food_nutrients(fdc_id),
                                    match_confidence VARCHAR(10),
                                    UNIQUE (recipe_id, position)
);
CREATE INDEX idx_recipe_ingredients_ingredient ON recipe_ingredients(ingredient_id);

-- published recipes become ordinary meals; these columns trace where they came from
ALTER TABLE meals ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'SEED';
ALTER TABLE meals ADD COLUMN source_recipe_id VARCHAR(40);
ALTER TABLE meals ADD COLUMN nutrition_source VARCHAR(20) NOT NULL DEFAULT 'ESTIMATE';
ALTER TABLE meals ADD CONSTRAINT uk_meals_source_recipe UNIQUE (source, source_recipe_id);
