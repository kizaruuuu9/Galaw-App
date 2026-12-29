-- D1 migration 0003: Add custom exercise metadata matching Room v3 schema

ALTER TABLE exercises ADD COLUMN exercise_type TEXT;
ALTER TABLE exercises ADD COLUMN profile TEXT;
ALTER TABLE exercises ADD COLUMN position TEXT;
ALTER TABLE exercises ADD COLUMN is_alternating INTEGER NOT NULL DEFAULT 0;
ALTER TABLE exercises ADD COLUMN track_bodyweight INTEGER NOT NULL DEFAULT 0;
