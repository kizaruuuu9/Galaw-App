package com.example.galaw.ui.exercises;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Canonical option lists for custom exercise creation (Category, Muscles, Type, Equipment,
 * Profile, and Position).
 */
public final class ExerciseFormOptions {

    private ExerciseFormOptions() {
    }

    public static final List<String> CATEGORIES = Collections.unmodifiableList(Arrays.asList(
            "Chest",
            "Back",
            "Shoulders",
            "Arms",
            "Legs",
            "Core",
            "Full Body",
            "Cardio",
            "Strength"
    ));

    public static final List<String> EXERCISE_TYPES = Collections.unmodifiableList(Arrays.asList(
            "Regular",
            "Bodyweight",
            "Assisted Bodyweight",
            "Weighted Bodyweight",
            "Time / Isometric",
            "Distance / Cardio"
    ));

    public static final List<String> EQUIPMENT_PRESETS = Collections.unmodifiableList(Arrays.asList(
            "Barbell",
            "Dumbbell",
            "Cable",
            "Machine",
            "Bodyweight",
            "Kettlebell",
            "Bands",
            "Smith Machine",
            "EZ Bar",
            "Trap Bar",
            "Suspension"
    ));

    public static final List<String> PROFILES = Collections.unmodifiableList(Arrays.asList(
            "Descending",
            "Eccentric Overload",
            "Flat",
            "Lengthened",
            "Matches Strength Curve",
            "Mid-Lengthened",
            "Mid-Shortened",
            "Middle",
            "Shortened",
            "Variable by Cable Angle",
            "Variable by Resistance",
            "Variable by Torque"
    ));

    public static final List<String> POSITIONS = Collections.unmodifiableList(Arrays.asList(
            "Shortened",
            "Mid-Shortened",
            "Midrange",
            "Mid-Lengthened",
            "Lengthened",
            "Full Range"
    ));

    public static final Map<String, String> MUSCLE_OPTIONS;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("chest", "Chest");
        m.put("anterior_delts", "Anterior Delts");
        m.put("lateral_delts", "Lateral Delts");
        m.put("rear_delts", "Rear Delts");
        m.put("biceps", "Biceps");
        m.put("triceps", "Triceps");
        m.put("forearms", "Forearms");
        m.put("lats", "Lats");
        m.put("middle_back", "Middle Back");
        m.put("lower_back", "Lower Back");
        m.put("traps", "Traps");
        m.put("abs", "Abs");
        m.put("obliques", "Obliques");
        m.put("quads", "Quads");
        m.put("hamstrings", "Hamstrings");
        m.put("glutes", "Glutes");
        m.put("calves", "Calves");
        MUSCLE_OPTIONS = Collections.unmodifiableMap(m);
    }

    @NonNull
    public static String formatMuscleList(@Nullable List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            String label = MUSCLE_OPTIONS.getOrDefault(key, key);
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(label);
        }
        return sb.toString();
    }
}
