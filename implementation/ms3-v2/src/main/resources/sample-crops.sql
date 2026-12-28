-- ===================================================
-- MS3 Crop Suitability Service - Sample Data
-- ===================================================
-- This script seeds the crop database with sample crops
-- and their Kc (crop coefficient) stages for testing
-- and demonstration purposes.

-- ===================================================
-- SAMPLE CROPS
-- ===================================================
INSERT INTO crop_profiles (name, source, description) VALUES
('Tomato', 'FAO_56', 'Warm-season vegetable crop with moderate water requirements'),
('Wheat', 'FAO_56', 'Cool-season cereal crop with lower water needs'),
('Corn', 'FAO_56', 'Warm-season grain crop with high water demand'),
('Potato', 'FAO_56', 'Root vegetable with moderate water requirements'),
('Lettuce', 'FAO_56', 'Cool-season leafy vegetable with low water needs'),
('Alfalfa', 'FAO_56', 'Perennial forage crop with high water demand'),
('Cotton', 'FAO_56', 'Warm-season industrial crop with moderate water needs'),
('Rice', 'FAO_56', 'Flooded tropical crop with high water demand'),
('Citrus', 'FAO_56', 'Tree crop with moderate water requirements'),
('Apple', 'FAO_56', 'Temperate tree crop with moderate water needs')
ON DUPLICATE KEY UPDATE description=VALUES(description);

-- ===================================================
-- KC STAGES FOR TOMATO (Early Season, 100 days)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Tomato'), 'Initial', 0.3, 0, 15),
((SELECT id FROM crop_profiles WHERE name='Tomato'), 'Development', 0.6, 16, 40),
((SELECT id FROM crop_profiles WHERE name='Tomato'), 'Mid-season', 1.0, 41, 80),
((SELECT id FROM crop_profiles WHERE name='Tomato'), 'Late-season', 0.75, 81, 100)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR WHEAT (120 days)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Wheat'), 'Initial', 0.3, 0, 20),
((SELECT id FROM crop_profiles WHERE name='Wheat'), 'Development', 0.5, 21, 50),
((SELECT id FROM crop_profiles WHERE name='Wheat'), 'Mid-season', 1.0, 51, 90),
((SELECT id FROM crop_profiles WHERE name='Wheat'), 'Late-season', 0.5, 91, 120)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR CORN (140 days)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Corn'), 'Initial', 0.3, 0, 20),
((SELECT id FROM crop_profiles WHERE name='Corn'), 'Development', 0.7, 21, 50),
((SELECT id FROM crop_profiles WHERE name='Corn'), 'Mid-season', 1.15, 51, 100),
((SELECT id FROM crop_profiles WHERE name='Corn'), 'Late-season', 0.6, 101, 140)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR POTATO (120 days)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Potato'), 'Initial', 0.4, 0, 25),
((SELECT id FROM crop_profiles WHERE name='Potato'), 'Development', 0.7, 26, 50),
((SELECT id FROM crop_profiles WHERE name='Potato'), 'Mid-season', 1.0, 51, 90),
((SELECT id FROM crop_profiles WHERE name='Potato'), 'Late-season', 0.6, 91, 120)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR LETTUCE (60 days)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Lettuce'), 'Initial', 0.5, 0, 15),
((SELECT id FROM crop_profiles WHERE name='Lettuce'), 'Development', 0.75, 16, 35),
((SELECT id FROM crop_profiles WHERE name='Lettuce'), 'Mid-season', 0.9, 36, 60)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR ALFALFA (Multi-cut, 300 days)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Alfalfa'), 'Initial', 0.4, 0, 30),
((SELECT id FROM crop_profiles WHERE name='Alfalfa'), 'Growth', 0.9, 31, 300)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR COTTON (160 days)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Cotton'), 'Initial', 0.35, 0, 25),
((SELECT id FROM crop_profiles WHERE name='Cotton'), 'Development', 0.65, 26, 55),
((SELECT id FROM crop_profiles WHERE name='Cotton'), 'Mid-season', 1.0, 56, 110),
((SELECT id FROM crop_profiles WHERE name='Cotton'), 'Late-season', 0.6, 111, 160)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR RICE (120 days flooded)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Rice'), 'Initial', 1.0, 0, 20),
((SELECT id FROM crop_profiles WHERE name='Rice'), 'Development', 1.1, 21, 50),
((SELECT id FROM crop_profiles WHERE name='Rice'), 'Mid-season', 1.15, 51, 90),
((SELECT id FROM crop_profiles WHERE name='Rice'), 'Late-season', 0.9, 91, 120)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR CITRUS (Perennial, annual average)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Citrus'), 'Growing Season', 0.7, 0, 365)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);

-- ===================================================
-- KC STAGES FOR APPLE (Perennial, annual average)
-- ===================================================
INSERT INTO kc_stages (crop_id, stage, kc, days_from, days_to) VALUES
((SELECT id FROM crop_profiles WHERE name='Apple'), 'Growing Season', 0.6, 0, 365)
ON DUPLICATE KEY UPDATE kc=VALUES(kc);
