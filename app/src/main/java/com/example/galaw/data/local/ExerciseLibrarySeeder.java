package com.example.galaw.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Imports the bundled public-domain free-exercise-db JSON text into Room once on background IO.
 */
public final class ExerciseLibrarySeeder {

    private static final String PREFS_NAME = "galaw_seed_prefs";
    private static final String KEY_SEEDED_V1 = "free_exercise_db_seeded_v1";

    public static class SeedItem {
        public String id;
        public String name;
        public String equipment;
        public String category;
        public List<String> primaryMuscles;
        public List<String> secondaryMuscles;
        public List<String> instructions;
    }

    private ExerciseLibrarySeeder() {
    }

    public static void seedInBackground(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        SharedPreferences prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_SEEDED_V1, false)) {
            return;
        }
        AppDatabase.ioExecutor().execute(() -> {
            if (prefs.getBoolean(KEY_SEEDED_V1, false)) {
                return;
            }
            try (InputStream in = appContext.getAssets().open("exercises.json")) {
                List<ExerciseEntity> entities = parseExercises(in, System.currentTimeMillis());
                if (!entities.isEmpty()) {
                    AppDatabase db = AppDatabase.getInstance(appContext);
                    db.runInTransaction(() -> db.exerciseDao().insertIgnoreAll(entities));
                }
                prefs.edit().putBoolean(KEY_SEEDED_V1, true).apply();
            } catch (IOException ignored) {
            }
        });
    }

    @NonNull
    public static List<ExerciseEntity> parseExercises(@NonNull InputStream inputStream, long nowMs) {
        Type listType = new TypeToken<List<SeedItem>>() {}.getType();
        List<SeedItem> raw;
        try (InputStreamReader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
            raw = new Gson().fromJson(reader, listType);
        } catch (IOException e) {
            return Collections.emptyList();
        }
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        List<ExerciseEntity> result = new ArrayList<>(raw.size());
        for (SeedItem item : raw) {
            if (item == null || item.id == null || item.name == null || item.name.trim().isEmpty()) {
                continue;
            }
            List<String> primary = normalizeMuscleList(item.primaryMuscles);
            List<String> secondary = normalizeMuscleList(item.secondaryMuscles);
            String category = mapCategory(item.category, primary);

            ExerciseEntity entity = new ExerciseEntity();
            entity.id = "fedb_" + item.id.trim();
            entity.userId = StarterDataSeeder.SYSTEM_USER_ID;
            entity.name = item.name.trim();
            entity.category = category;
            entity.equipment = formatEquipment(item.equipment);
            entity.instructions = joinInstructions(item.instructions);
            entity.primaryMuscles = primary;
            entity.secondaryMuscles = secondary;
            entity.isCustom = 0;
            entity.createdAtMs = nowMs;
            entity.updatedAtMs = nowMs;
            entity.isDeleted = 0;
            entity.dirty = 0;
            result.add(entity);
        }
        return result;
    }

    @NonNull
    public static List<String> normalizeMuscleList(@Nullable List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<>(raw.size());
        for (String m : raw) {
            if (m != null && !m.trim().isEmpty()) {
                String normalized = normalizeMuscle(m);
                if (!out.contains(normalized)) {
                    out.add(normalized);
                }
            }
        }
        return out;
    }

    @NonNull
    public static String normalizeMuscle(@NonNull String raw) {
        switch (raw.trim().toLowerCase(Locale.US)) {
            case "pectorals":
            case "chest":
                return "chest";
            case "shoulders":
                return "anterior_delts";
            case "biceps":
                return "biceps";
            case "triceps":
                return "triceps";
            case "forearms":
                return "forearms";
            case "abdominals":
            case "abs":
                return "abs";
            case "lats":
                return "lats";
            case "middle back":
            case "middle_back":
                return "middle_back";
            case "lower back":
            case "lower_back":
                return "lower_back";
            case "traps":
            case "neck":
                return "traps";
            case "quadriceps":
            case "quads":
            case "adductors":
                return "quads";
            case "hamstrings":
                return "hamstrings";
            case "glutes":
            case "abductors":
                return "glutes";
            case "calves":
                return "calves";
            default:
                return raw.trim().toLowerCase(Locale.US).replace(' ', '_');
        }
    }

    @NonNull
    private static String mapCategory(@Nullable String rawCategory, @NonNull List<String> primary) {
        if ("cardio".equalsIgnoreCase(rawCategory)) {
            return "Cardio";
        }
        if (!primary.isEmpty()) {
            switch (primary.get(0)) {
                case "chest":
                    return "Chest";
                case "lats":
                case "middle_back":
                case "lower_back":
                case "traps":
                    return "Back";
                case "anterior_delts":
                case "lateral_delts":
                case "rear_delts":
                    return "Shoulders";
                case "biceps":
                case "triceps":
                case "forearms":
                    return "Arms";
                case "quads":
                case "hamstrings":
                case "glutes":
                case "calves":
                    return "Legs";
                case "abs":
                case "obliques":
                    return "Core";
                default:
                    break;
            }
        }
        return "Strength";
    }

    @Nullable
    private static String formatEquipment(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String lower = raw.trim().toLowerCase(Locale.US);
        if ("body only".equals(lower)) {
            return "Bodyweight";
        }
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    @Nullable
    private static String joinInstructions(@Nullable List<String> steps) {
        if (steps == null || steps.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            String step = steps.get(i);
            if (step != null && !step.trim().isEmpty()) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append(step.trim());
            }
        }
        return sb.length() > 0 ? sb.toString() : null;
    }
}
