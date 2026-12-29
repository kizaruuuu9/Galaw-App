package com.example.galaw.ui.assistant;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.ui.common.UnitPreferences;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Provides instant offline FAQ answers for Galaw features (saving API quota)
 * and builds compact workout-progress context digests for personalized questions.
 */
public final class AssistantFaqEngine {

    private static final Pattern PERSONAL_QUERY_PATTERN = Pattern.compile(
            "\\b(my|mine|pr|prs|best|heaviest|trending|last session|strongest|sessions)\\b"
    );

    private AssistantFaqEngine() {
    }

    @Nullable
    public static String matchLocalFaq(@Nullable String rawQuestion) {
        if (rawQuestion == null) {
            return null;
        }
        String q = rawQuestion.trim().toLowerCase(Locale.US);
        if (q.isEmpty()) {
            return null;
        }

        // Skip FAQ fast-path if the user asks about their own numbers/progress/PRs
        String stripped = q.replace("how do i ", "");
        boolean asksPersonalData = PERSONAL_QUERY_PATTERN.matcher(stripped).find();

        if (!asksPersonalData && ((q.contains("log") && q.contains("set"))
                || (q.contains("rest timer"))
                || q.contains("auto start") || q.contains("auto-log"))) {
            return "To log a set during an active workout, enter both Weight and Reps (in any order). "
                    + "Once both fields have values, the set logs automatically and starts the rest timer once per set. "
                    + "Editing that set afterward saves your changes without resetting the running timer.";
        }

        if (!asksPersonalData && (q.contains("progress indicator") || q.contains("+2")
                || q.contains("delta") || q.contains("green") || q.contains("red"))) {
            return "The small indicator in the top-right corner of Weight, Reps, and RIR compares your current set "
                    + "against your last completed session of that exact same workout template and exercise: "
                    + "green shows improvement, gray means unchanged, and red shows a decrease. "
                    + "On your very first session for a workout, no delta is shown.";
        }

        if ((q.contains("kg") || q.contains("lbs") || q.contains("pound") || q.contains("unit"))
                && (q.contains("how") || q.contains("switch") || q.contains("change") || q.contains("setting"))) {
            return "Open the navigation drawer (menu icon) -> Settings -> Preferred Weight Unit, then pick Kilograms (kg) or Pounds (lbs). "
                    + "Weights are converted consistently across active sets, workout history, and charts.";
        }

        if (!asksPersonalData && q.contains("schedule")
                && (q.contains("how") || q.contains("calendar") || q.contains("monday") || q.contains("week") || q.contains("workout"))) {
            return "You can schedule workouts on the Monday-Sunday Calendar from the navigation drawer (Calendar), "
                    + "from a workout's Schedule button, or via the in-session kebab menu -> Schedule Session. "
                    + "Green dots mark logged sessions and soft red dots mark planned days.";
        }

        if (q.contains("kebab") || q.contains("end session") || q.contains("pause session")
                || q.contains("reorder") || q.contains("reset workout")) {
            return "Tap the three-dot menu in the top-right of an active workout to Add Exercises, Pause/Resume the elapsed clock, "
                    + "End Session, Reorder Exercises, Hide/Show the Exercise Bar, Schedule Session, View Workout, Reset Workout, Share, or Delete Session.";
        }

        return null;
    }

    public static boolean isPersonalProgressQuestion(@Nullable String rawQuestion) {
        if (rawQuestion == null) {
            return false;
        }
        String q = rawQuestion.toLowerCase(Locale.US);
        return q.contains("my ") || q.contains("progress") || q.contains("pr") || q.contains("best")
                || q.contains("strongest") || q.contains("heaviest") || q.contains("volume")
                || q.contains("last session") || q.contains("sessions") || q.contains("trending")
                || q.contains("consistency") || q.contains("rir") || q.contains("bench")
                || q.contains("squat") || q.contains("deadlift") || q.contains("press");
    }

    @NonNull
    public static String buildCompactProgressSummary(
            @Nullable List<WorkoutSessionEntity> completedSessions,
            @Nullable List<LoggedSetWithExercise> recentSets,
            boolean useLbs,
            @Nullable String questionFilter
    ) {
        if (completedSessions == null || completedSessions.isEmpty()) {
            return "Completed sessions: 0. No completed workout history logged yet.";
        }

        SimpleDateFormat df = new SimpleDateFormat("MMM d", Locale.US);
        StringBuilder sb = new StringBuilder();
        sb.append("Preferred unit: ").append(UnitPreferences.weightUnitLabel(useLbs)).append("\n");
        sb.append("Completed sessions (recent ").append(completedSessions.size()).append("):\n");

        int sessionLimit = Math.min(5, completedSessions.size());
        for (int i = 0; i < sessionLimit; i++) {
            WorkoutSessionEntity s = completedSessions.get(i);
            long durMin = s.endedAtMs != null ? Math.max(1L, (s.endedAtMs - s.startedAtMs) / 60000L) : 0L;
            sb.append("- ").append(s.name).append(" (").append(df.format(new Date(s.startedAtMs)));
            if (durMin > 0L) {
                sb.append(", ").append(durMin).append("m");
            }
            sb.append(")\n");
        }

        if (recentSets != null && !recentSets.isEmpty()) {
            String filterLower = questionFilter != null ? questionFilter.toLowerCase(Locale.US) : "";
            Map<String, ExerciseDigest> byExercise = new LinkedHashMap<>();
            for (LoggedSetWithExercise row : recentSets) {
                if (row.exerciseName == null) {
                    continue;
                }
                ExerciseDigest digest = byExercise.get(row.exerciseName);
                if (digest == null) {
                    digest = new ExerciseDigest(row.exerciseName);
                    digest.latestWeightKg = row.set.weightKg;
                    digest.latestReps = row.set.reps;
                    digest.latestRir = row.set.rir;
                    byExercise.put(row.exerciseName, digest);
                }
                digest.loggedSets++;
                if (row.set.weightKg > digest.bestWeightKg
                        || (row.set.weightKg == digest.bestWeightKg && row.set.reps > digest.bestRepsAtBestWeight)) {
                    digest.bestWeightKg = row.set.weightKg;
                    digest.bestRepsAtBestWeight = row.set.reps;
                }
            }

            List<ExerciseDigest> ordered = new ArrayList<>(byExercise.values());
            // Prioritize exercises explicitly mentioned in the user's question
            if (!filterLower.isEmpty()) {
                ordered.sort((a, b) -> {
                    boolean aMatch = filterLower.contains(a.name.toLowerCase(Locale.US))
                            || sharesToken(a.name.toLowerCase(Locale.US), filterLower);
                    boolean bMatch = filterLower.contains(b.name.toLowerCase(Locale.US))
                            || sharesToken(b.name.toLowerCase(Locale.US), filterLower);
                    return Boolean.compare(bMatch, aMatch);
                });
            }

            sb.append("Exercises:\n");
            int exLimit = Math.min(8, ordered.size());
            for (int i = 0; i < exLimit; i++) {
                ExerciseDigest d = ordered.get(i);
                sb.append("- ").append(d.name)
                        .append(": best ").append(UnitPreferences.formatWeight(d.bestWeightKg, useLbs))
                        .append(" x ").append(d.bestRepsAtBestWeight)
                        .append(", latest ").append(UnitPreferences.formatWeight(d.latestWeightKg, useLbs))
                        .append(" x ").append(d.latestReps);
                if (d.latestRir != null) {
                    sb.append(" @ RIR ").append(d.latestRir);
                }
                sb.append(" (").append(d.loggedSets).append(" sets)\n");
            }
        }
        return sb.toString().trim();
    }

    private static boolean sharesToken(@NonNull String exName, @NonNull String questionLower) {
        for (String token : exName.split("\\s+")) {
            if (token.length() >= 4 && questionLower.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static final class ExerciseDigest {
        final String name;
        int loggedSets;
        double bestWeightKg;
        int bestRepsAtBestWeight;
        double latestWeightKg;
        int latestReps;
        @Nullable
        Integer latestRir;

        ExerciseDigest(String name) {
            this.name = name;
        }
    }
}
