package com.example.galaw.ui.session;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.galaw.ui.common.UnitPreferences;
import java.util.Locale;

/**
 * Computes inline progression deltas (positive, neutral, negative) relative to a matching
 * previous session of the exact same workout template and exercise.
 */
public final class ProgressDeltaCalculator {

    public enum Sentiment {
        POSITIVE,
        NEUTRAL,
        NEGATIVE
    }

    public static final class DeltaResult {
        @NonNull
        public final String label;
        @NonNull
        public final Sentiment sentiment;

        public DeltaResult(@NonNull String label, @NonNull Sentiment sentiment) {
            this.label = label;
            this.sentiment = sentiment;
        }
    }

    private ProgressDeltaCalculator() {
    }

    @Nullable
    public static DeltaResult computeWeightDelta(
            @Nullable Double currentDisplayWeight,
            double previousWeightKg,
            boolean useLbs
    ) {
        if (currentDisplayWeight == null || previousWeightKg <= 0.0) {
            return null;
        }
        double prevDisplay = Math.round(UnitPreferences.toDisplayWeight(previousWeightKg, useLbs) * 10.0) / 10.0;
        double diff = Math.round((currentDisplayWeight - prevDisplay) * 10.0) / 10.0;

        if (Math.abs(diff) < 0.05) {
            return new DeltaResult("0", Sentiment.NEUTRAL);
        }
        String formatted = formatSignedDouble(diff);
        return new DeltaResult(formatted, diff > 0 ? Sentiment.POSITIVE : Sentiment.NEGATIVE);
    }

    @Nullable
    public static DeltaResult computeIntDelta(@Nullable Integer currentVal, @Nullable Integer previousVal) {
        if (currentVal == null || previousVal == null) {
            return null;
        }
        int diff = currentVal - previousVal;
        if (diff == 0) {
            return new DeltaResult("0", Sentiment.NEUTRAL);
        }
        String label = diff > 0 ? ("+" + diff) : String.valueOf(diff);
        return new DeltaResult(label, diff > 0 ? Sentiment.POSITIVE : Sentiment.NEGATIVE);
    }

    @NonNull
    private static String formatSignedDouble(double value) {
        String sign = value > 0 ? "+" : "-";
        double abs = Math.abs(value);
        if (Math.abs(abs - Math.rint(abs)) < 0.05) {
            return sign + String.format(Locale.US, "%.0f", Math.rint(abs));
        }
        return sign + String.format(Locale.US, "%.1f", abs);
    }

    public static boolean isValidWeightAndReps(@Nullable Double weight, @Nullable Integer reps) {
        return weight != null && weight >= 0.0 && reps != null && reps > 0;
    }

    @NonNull
    public static String formatWeightHint(double previousWeightKg, boolean useLbs) {
        if (previousWeightKg <= 0.0) {
            return UnitPreferences.weightUnitLabel(useLbs);
        }
        double val = UnitPreferences.toDisplayWeight(previousWeightKg, useLbs);
        if (Math.abs(val - Math.rint(val)) < 0.05) {
            return String.format(Locale.US, "%.0f", Math.rint(val));
        }
        return String.format(Locale.US, "%.1f", val);
    }

    @NonNull
    public static String formatPreviousReference(
            double previousWeightKg,
            int previousReps,
            @Nullable Integer previousRir,
            boolean useLbs
    ) {
        String weightStr = UnitPreferences.formatWeight(previousWeightKg, useLbs);
        if (previousRir != null) {
            return String.format(Locale.US, "Last: %s × %d reps • %d RIR", weightStr, previousReps, previousRir);
        }
        return String.format(Locale.US, "Last: %s × %d reps", weightStr, previousReps);
    }
}
