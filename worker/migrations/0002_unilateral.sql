-- D1 migration 0002: Add unilateral support matching Room v2 schema

ALTER TABLE exercises ADD COLUMN is_unilateral INTEGER NOT NULL DEFAULT 0;
ALTER TABLE template_exercises ADD COLUMN is_unilateral INTEGER NOT NULL DEFAULT 0;
ALTER TABLE logged_sets ADD COLUMN side TEXT;
