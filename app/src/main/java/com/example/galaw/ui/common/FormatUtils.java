package com.example.galaw.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.Locale;

public final class FormatUtils {

    private FormatUtils() {
    }

    @NonNull
    public static String formatSupersetCode(int group, int index) {
        char letter = (char) ('A' + Math.max(0, Math.min(25, index)));
        return group + String.valueOf(letter);
    }

    @NonNull
    public static String formatRepRange(int repMin, int repMax) {
        if (repMin == repMax) {
            return String.valueOf(repMin);
        }
        return repMin + "-" + repMax;
    }

    @NonNull
    public static String formatRestDuration(int seconds) {
        if (seconds <= 0) {
            return "None";
        }
        if (seconds % 60 == 0) {
            int mins = seconds / 60;
            return mins == 1 ? "1 minute" : mins + " minutes";
        }
        if (seconds > 60) {
            int mins = seconds / 60;
            int rem = seconds % 60;
            return mins + "m " + rem + "s";
        }
        return seconds + " seconds";
    }

    @NonNull
    public static String formatRestChip(int seconds) {
        return "REST " + formatRestDuration(seconds).toUpperCase(Locale.US);
    }

    @NonNull
    public static String formatMuscleName(@Nullable String canonicalId) {
        if (canonicalId == null || canonicalId.isEmpty()) {
            return "Other";
        }
        switch (canonicalId.toLowerCase(Locale.US)) {
            case "chest":
            case "pectorals":
                return "Chest";
            case "anterior_delts":
            case "lateral_delts":
            case "rear_delts":
            case "shoulders":
                return "Delts";
            case "biceps":
                return "Biceps";
            case "triceps":
                return "Triceps";
            case "forearms":
                return "Forearms";
            case "lats":
                return "Lats";
            case "middle_back":
            case "lower_back":
            case "traps":
                return "Back";
            case "abs":
            case "abdominals":
            case "obliques":
                return "Abs";
            case "quads":
            case "quadriceps":
                return "Quads";
            case "hamstrings":
                return "Hamstrings";
            case "glutes":
                return "Glutes";
            case "calves":
                return "Calves";
            default:
                String spaced = canonicalId.replace('_', ' ');
                return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
        }
    }
}
