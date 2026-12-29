-- D1 migration 0004: Remove any legacy StarterDataSeeder mock folders, templates,
-- and template_exercises while preserving real user data.

DELETE FROM template_exercises
WHERE user_id = 'local_guest'
   OR id LIKE '%\_te\_m1\_%' ESCAPE '\'
   OR id LIKE '%\_te\_mw\_%' ESCAPE '\'
   OR id LIKE 'te\_m1\_%' ESCAPE '\'
   OR id LIKE 'te\_mw\_%' ESCAPE '\';

DELETE FROM workout_templates
WHERE user_id = 'local_guest'
   OR id LIKE '%\_tpl\_fullbody\_m1' ESCAPE '\'
   OR id LIKE '%\_tpl\_my\_workout' ESCAPE '\'
   OR id IN ('tpl_fullbody_m1', 'tpl_my_workout');

DELETE FROM workout_folders
WHERE user_id = 'local_guest'
   OR id LIKE '%\_folder\_fullbody' ESCAPE '\'
   OR id LIKE '%\_folder\_my\_workouts' ESCAPE '\'
   OR id IN ('folder_fullbody', 'folder_my_workouts');

DELETE FROM workout_sessions WHERE user_id = 'local_guest';
DELETE FROM logged_sets WHERE user_id = 'local_guest';
DELETE FROM exercises WHERE user_id = 'local_guest' AND is_custom = 1;
