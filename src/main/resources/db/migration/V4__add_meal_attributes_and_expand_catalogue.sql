ALTER TABLE meals ADD COLUMN category VARCHAR(30) NOT NULL DEFAULT 'OTHER';
ALTER TABLE meals ADD COLUMN main_ingredient VARCHAR(30) NOT NULL DEFAULT 'OTHER';

-- Label the 18 meals you already have (matched by name)
UPDATE meals m SET category = v.category, main_ingredient = v.ingredient
FROM (VALUES
  ('Overnight Oats with Berries', 'PORRIDGE', 'OATS'),
  ('Greek Yogurt Bowl', 'BOWL', 'YOGURT'),
  ('Veggie Scrambled Eggs on Toast', 'EGGS', 'EGG'),
  ('Peanut Butter Banana Toast', 'TOAST', 'PEANUT_BUTTER'),
  ('Turkey Sausage Egg Wrap', 'WRAP', 'TURKEY'),
  ('Tofu Scramble Breakfast Burrito', 'WRAP', 'TOFU'),
  ('Chickpea Salad Sandwich', 'SANDWICH', 'CHICKPEAS'),
  ('Lentil Vegetable Soup', 'SOUP', 'LENTILS'),
  ('Caprese Pasta Salad', 'PASTA', 'CHEESE'),
  ('Grilled Chicken Rice Bowl', 'BOWL', 'CHICKEN'),
  ('Tuna Salad Whole Wheat Wrap', 'WRAP', 'TUNA'),
  ('Black Bean Burrito Bowl', 'BOWL', 'BEANS'),
  ('Tofu Stir Fry with Vegetables', 'STIR_FRY', 'TOFU'),
  ('Chicken Stir Fry', 'STIR_FRY', 'CHICKEN'),
  ('Baked Salmon with Quinoa and Broccoli', 'BOWL', 'SALMON'),
  ('Vegetable Chickpea Curry with Rice', 'CURRY', 'CHICKPEAS'),
  ('Spinach and Ricotta Stuffed Shells', 'PASTA', 'CHEESE'),
  ('Beef and Broccoli with Brown Rice', 'STIR_FRY', 'BEEF')
) AS v(name, category, ingredient)
WHERE m.name = v.name;

-- 24 new meals: 8 breakfast, 8 lunch, 8 dinner
INSERT INTO meals (name, meal_type, diet_type, preparation_time, calories, protein,
                   carbohydrates, fat, estimated_cost, category, main_ingredient) VALUES
('Banana Oat Pancakes', 'BREAKFAST', 'VEGAN', 15, 390, 10, 70, 8, 2.00, 'PANCAKE', 'OATS'),
('Chia Pudding with Mango', 'BREAKFAST', 'VEGAN', 5, 320, 9, 42, 13, 2.50, 'PORRIDGE', 'CHIA'),
('Avocado Toast with Tomato', 'BREAKFAST', 'VEGAN', 8, 360, 9, 38, 19, 3.25, 'TOAST', 'AVOCADO'),
('Cottage Cheese Fruit Bowl', 'BREAKFAST', 'VEGETARIAN', 5, 290, 24, 30, 8, 2.75, 'BOWL', 'CHEESE'),
('Spinach Feta Omelette', 'BREAKFAST', 'VEGETARIAN', 12, 340, 24, 6, 25, 3.00, 'EGGS', 'EGG'),
('Bean and Cheese Breakfast Quesadilla', 'BREAKFAST', 'VEGETARIAN', 15, 440, 22, 48, 18, 3.25, 'WRAP', 'BEANS'),
('Smoked Salmon Bagel with Cream Cheese', 'BREAKFAST', 'OMNIVORE', 7, 420, 24, 46, 15, 5.00, 'SANDWICH', 'SALMON'),
('Chicken Sausage Breakfast Hash', 'BREAKFAST', 'OMNIVORE', 25, 470, 28, 40, 22, 4.00, 'HASH', 'CHICKEN'),
('Veggie Hummus Wrap', 'LUNCH', 'VEGAN', 8, 420, 14, 56, 16, 3.25, 'WRAP', 'CHICKPEAS'),
('Quinoa Black Bean Salad', 'LUNCH', 'VEGAN', 20, 460, 18, 66, 14, 3.75, 'SALAD', 'BEANS'),
('Peanut Noodle Bowl with Tofu', 'LUNCH', 'VEGAN', 20, 520, 22, 66, 18, 4.25, 'BOWL', 'TOFU'),
('Grilled Cheese and Tomato Soup', 'LUNCH', 'VEGETARIAN', 20, 560, 20, 58, 28, 3.50, 'SANDWICH', 'CHEESE'),
('Egg Fried Rice with Vegetables', 'LUNCH', 'VEGETARIAN', 20, 480, 17, 70, 15, 3.00, 'RICE_DISH', 'EGG'),
('Chicken Caesar Wrap', 'LUNCH', 'OMNIVORE', 12, 510, 36, 38, 24, 5.00, 'WRAP', 'CHICKEN'),
('Shrimp and Avocado Salad', 'LUNCH', 'OMNIVORE', 15, 430, 32, 20, 25, 7.00, 'SALAD', 'SHRIMP'),
('Turkey and Swiss Sandwich', 'LUNCH', 'OMNIVORE', 8, 460, 34, 44, 16, 4.50, 'SANDWICH', 'TURKEY'),
('Sweet Potato and Black Bean Chili', 'DINNER', 'VEGAN', 40, 470, 20, 80, 8, 3.00, 'SOUP', 'BEANS'),
('Teriyaki Tofu with Rice and Broccoli', 'DINNER', 'VEGAN', 20, 530, 28, 74, 14, 4.25, 'RICE_DISH', 'TOFU'),
('Lentil Bolognese with Whole Wheat Spaghetti', 'DINNER', 'VEGAN', 35, 580, 28, 94, 10, 3.50, 'PASTA', 'LENTILS'),
('Eggplant Parmesan Bake', 'DINNER', 'VEGETARIAN', 45, 530, 24, 50, 26, 4.50, 'BAKE', 'CHEESE'),
('Veggie Quesadilla with Salsa', 'DINNER', 'VEGETARIAN', 15, 490, 22, 52, 22, 3.25, 'WRAP', 'CHEESE'),
('Garlic Shrimp with Rice and Peas', 'DINNER', 'OMNIVORE', 15, 490, 34, 56, 14, 7.50, 'RICE_DISH', 'SHRIMP'),
('Turkey Meatballs with Whole Wheat Pasta', 'DINNER', 'OMNIVORE', 35, 600, 42, 66, 18, 5.50, 'PASTA', 'TURKEY'),
('Chicken Fajita Bowl', 'DINNER', 'OMNIVORE', 25, 550, 40, 56, 18, 5.25, 'BOWL', 'CHICKEN');
