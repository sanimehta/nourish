CREATE TABLE diet_programs (
                               id BIGSERIAL PRIMARY KEY,
                               profile_id BIGINT NOT NULL REFERENCES user_profiles(id),
                               goal VARCHAR(30) NOT NULL,
                               daily_calorie_target INT NOT NULL,
                               daily_protein_target INT NOT NULL,
                               avg_daily_budget NUMERIC(10,2) NOT NULL,
                               avg_max_cooking_time INT NOT NULL,
                               start_date DATE NOT NULL,
                               duration_days INT NOT NULL CHECK (duration_days >= 7),
                               status VARCHAR(30) NOT NULL,
                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- at most one ACTIVE program per profile
CREATE UNIQUE INDEX uk_one_active_program_per_profile
    ON diet_programs(profile_id) WHERE status = 'ACTIVE';

ALTER TABLE meal_plans ADD COLUMN program_id BIGINT REFERENCES diet_programs(id);
ALTER TABLE meal_plans ADD COLUMN day_mode VARCHAR(20) NOT NULL DEFAULT 'HOME';
ALTER TABLE planned_meals ADD COLUMN suggested_meal_id BIGINT REFERENCES meals(id);
ALTER TABLE planned_meals ADD COLUMN user_selected BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE meal_feedback (
                               id BIGSERIAL PRIMARY KEY,
                               profile_id BIGINT NOT NULL REFERENCES user_profiles(id),
                               meal_id BIGINT NOT NULL REFERENCES meals(id),
                               planned_meal_id BIGINT REFERENCES planned_meals(id) ON DELETE SET NULL,
                               event_type VARCHAR(30) NOT NULL,
                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_feedback_profile ON meal_feedback(profile_id);
CREATE INDEX idx_feedback_planned_meal ON meal_feedback(planned_meal_id);

CREATE TABLE preference_weights (
                                    id BIGSERIAL PRIMARY KEY,
                                    profile_id BIGINT NOT NULL REFERENCES user_profiles(id),
                                    attribute_key VARCHAR(80) NOT NULL,
                                    weight DOUBLE PRECISION NOT NULL,
                                    UNIQUE (profile_id, attribute_key)
);

CREATE TABLE food_dislikes (
                               id BIGSERIAL PRIMARY KEY,
                               profile_id BIGINT NOT NULL REFERENCES user_profiles(id),
                               dislike_type VARCHAR(20) NOT NULL,
                               dislike_value VARCHAR(80) NOT NULL,
                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               UNIQUE (profile_id, dislike_type, dislike_value)
);
