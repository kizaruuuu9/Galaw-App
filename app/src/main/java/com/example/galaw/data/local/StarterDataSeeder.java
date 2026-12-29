package com.example.galaw.data.local;

import com.example.galaw.data.local.dao.ExerciseDao;
import com.example.galaw.data.local.dao.WorkoutDao;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Seeds starter exercises and sample workouts on initial database creation so Phase 2 UI
 * renders immediately offline. Idempotent by deterministic IDs.
 */
public final class StarterDataSeeder {

    public static final String LOCAL_GUEST_USER_ID = "local_guest";
    public static final String SYSTEM_USER_ID = "system";

    private StarterDataSeeder() {
    }

    public static void seedIfEmpty(AppDatabase db) {
        seedTemplatesForUser(db, LOCAL_GUEST_USER_ID);
    }

    public static void seedTemplatesForUser(AppDatabase db, String targetUserId) {
        long now = System.currentTimeMillis();
        ExerciseDao exerciseDao = db.exerciseDao();
        WorkoutDao workoutDao = db.workoutDao();

        if (!workoutDao.getFoldersSync(targetUserId).isEmpty()) {
            return;
        }

        List<ExerciseEntity> exercises = new ArrayList<>();
        exercises.add(makeExercise(
                "ex_db_bench",
                "Dumbbell Bench Press",
                "Chest",
                "Dumbbell",
                "Dumbbell Bench Press belongs to the chest exercise category that primarily targets Chest.",
                Collections.singletonList("chest"),
                Arrays.asList("anterior_delts", "triceps"),
                now
        ));
        exercises.add(makeExercise(
                "ex_cable_tri_ext",
                "Triceps Over The Shoulder Cable Extension",
                "Arms",
                "Cable",
                "Overhead cable extension isolating the long head of the triceps.",
                Collections.singletonList("triceps"),
                Collections.emptyList(),
                now
        ));
        exercises.add(makeExercise(
                "ex_jm_press_machine",
                "Icarian Pin Loaded Machine Press (JM Press)",
                "Arms",
                "Machine",
                "Pin-loaded machine press variation emphasizing triceps and lower chest lockout.",
                Arrays.asList("triceps", "chest"),
                Collections.singletonList("anterior_delts"),
                now
        ));
        exercises.add(makeExercise(
                "ex_pec_deck",
                "Pec Deck/Machine Fly",
                "Chest",
                "Machine",
                "Seated machine fly isolating the sternal and clavicular pectoral fibers.",
                Collections.singletonList("chest"),
                Collections.singletonList("anterior_delts"),
                now
        ));
        exercises.add(makeExercise(
                "ex_lat_raise_machine",
                "Unilateral Lateral Raise Machine",
                "Shoulders",
                "Machine",
                "Single-arm machine lateral raise targeting the medial deltoid.",
                Collections.singletonList("lateral_delts"),
                Collections.singletonList("traps"),
                now
        ));
        exercises.add(makeExercise(
                "ex_susp_pec_fly",
                "Suspension Sternal Pec Fly",
                "Chest",
                "Bodyweight",
                "Suspension trainer chest fly targeting the sternal pectoralis major.",
                Collections.singletonList("chest"),
                Collections.singletonList("abs"),
                now
        ));

        db.runInTransaction(() -> {
            exerciseDao.upsertAll(exercises);

            WorkoutFolderEntity fullbodyFolder = new WorkoutFolderEntity();
            fullbodyFolder.id = folderId(targetUserId, "folder_fullbody");
            fullbodyFolder.userId = targetUserId;
            fullbodyFolder.name = "FULLBODY";
            fullbodyFolder.sortOrder = 0;
            fullbodyFolder.isExpanded = 1;
            fullbodyFolder.createdAtMs = now;
            fullbodyFolder.updatedAtMs = now;
            fullbodyFolder.dirty = 1;
            workoutDao.upsertFolder(fullbodyFolder);

            WorkoutFolderEntity myWorkoutsFolder = new WorkoutFolderEntity();
            myWorkoutsFolder.id = folderId(targetUserId, "folder_my_workouts");
            myWorkoutsFolder.userId = targetUserId;
            myWorkoutsFolder.name = "My Workouts";
            myWorkoutsFolder.sortOrder = 1;
            myWorkoutsFolder.isExpanded = 1;
            myWorkoutsFolder.createdAtMs = now;
            myWorkoutsFolder.updatedAtMs = now;
            myWorkoutsFolder.dirty = 1;
            workoutDao.upsertFolder(myWorkoutsFolder);

            WorkoutTemplateEntity fullbodyM1 = new WorkoutTemplateEntity();
            fullbodyM1.id = folderId(targetUserId, "tpl_fullbody_m1");
            fullbodyM1.userId = targetUserId;
            fullbodyM1.folderId = fullbodyFolder.id;
            fullbodyM1.name = "FULLBODY M-1";
            fullbodyM1.splitTag = "Full Body";
            fullbodyM1.isEdited = 0;
            fullbodyM1.sortOrder = 0;
            fullbodyM1.createdAtMs = now;
            fullbodyM1.updatedAtMs = now;
            fullbodyM1.dirty = 1;
            workoutDao.upsertTemplate(fullbodyM1);

            WorkoutTemplateEntity myWorkout = new WorkoutTemplateEntity();
            myWorkout.id = folderId(targetUserId, "tpl_my_workout");
            myWorkout.userId = targetUserId;
            myWorkout.folderId = myWorkoutsFolder.id;
            myWorkout.name = "My Workout";
            myWorkout.splitTag = "Full Body";
            myWorkout.isEdited = 1;
            myWorkout.sortOrder = 0;
            myWorkout.createdAtMs = now;
            myWorkout.updatedAtMs = now;
            myWorkout.dirty = 1;
            workoutDao.upsertTemplate(myWorkout);

            List<TemplateExerciseEntity> items = Arrays.asList(
                    makeTemplateExercise(folderId(targetUserId, "te_m1_1"), targetUserId, fullbodyM1.id, "ex_db_bench", 1, 0, 0, 1, 6, 8, 180, now),
                    makeTemplateExercise(folderId(targetUserId, "te_m1_2"), targetUserId, fullbodyM1.id, "ex_cable_tri_ext", 2, 0, 1, 2, 6, 8, 120, now),
                    makeTemplateExercise(folderId(targetUserId, "te_m1_3"), targetUserId, fullbodyM1.id, "ex_jm_press_machine", 3, 0, 2, 1, 4, 8, 120, now),
                    makeTemplateExercise(folderId(targetUserId, "te_m1_4"), targetUserId, fullbodyM1.id, "ex_pec_deck", 4, 0, 3, 1, 6, 8, 180, now),
                    makeTemplateExercise(folderId(targetUserId, "te_m1_5"), targetUserId, fullbodyM1.id, "ex_lat_raise_machine", 5, 0, 4, 2, 6, 9, 120, now),
                    makeTemplateExercise(folderId(targetUserId, "te_mw_1"), targetUserId, myWorkout.id, "ex_db_bench", 1, 0, 0, 3, 6, 8, 180, now)
            );
            workoutDao.upsertTemplateExercises(items);
        });
    }

    private static String folderId(String userId, String baseId) {
        return LOCAL_GUEST_USER_ID.equals(userId) ? baseId : userId + "_" + baseId;
    }

    private static ExerciseEntity makeExercise(
            String id,
            String name,
            String category,
            String equipment,
            String instructions,
            List<String> primary,
            List<String> secondary,
            long now
    ) {
        ExerciseEntity entity = new ExerciseEntity();
        entity.id = id;
        entity.userId = SYSTEM_USER_ID;
        entity.name = name;
        entity.category = category;
        entity.equipment = equipment;
        entity.instructions = instructions;
        entity.primaryMuscles = primary;
        entity.secondaryMuscles = secondary;
        entity.isCustom = 0;
        entity.createdAtMs = now;
        entity.updatedAtMs = now;
        entity.isDeleted = 0;
        entity.dirty = 0;
        return entity;
    }

    private static TemplateExerciseEntity makeTemplateExercise(
            String id,
            String userId,
            String templateId,
            String exerciseId,
            int supersetGroup,
            int supersetIndex,
            int sortOrder,
            int targetSets,
            int repMin,
            int repMax,
            int restSeconds,
            long now
    ) {
        TemplateExerciseEntity entity = new TemplateExerciseEntity();
        entity.id = id;
        entity.userId = userId;
        entity.templateId = templateId;
        entity.exerciseId = exerciseId;
        entity.supersetGroup = supersetGroup;
        entity.supersetIndex = supersetIndex;
        entity.sortOrder = sortOrder;
        entity.targetSets = targetSets;
        entity.repMin = repMin;
        entity.repMax = repMax;
        entity.restSeconds = restSeconds;
        entity.createdAtMs = now;
        entity.updatedAtMs = now;
        entity.dirty = 1;
        return entity;
    }
}
