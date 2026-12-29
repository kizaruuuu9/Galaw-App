package com.example.galaw.ui.home;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Offline SharedPreferences store for daily Home metrics (steps, goals, and cardio)
 * scoped by active userId so no Room/D1 schema migration is needed.
 */
public final class HomeMetricsPreferences {

    private static final String PREFS_NAME = "galaw_home_metrics";

    private final SharedPreferences prefs;
    private final String userId;

    public HomeMetricsPreferences(@NonNull Context context, @NonNull String userId) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.userId = userId;
    }

    @NonNull
    public static String dateKey(long epochMs) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(epochMs));
    }

    public int getSteps(@NonNull String dayKey) {
        return prefs.getInt(k("steps_" + dayKey), 0);
    }

    public int getStepTarget() {
        return prefs.getInt(k("steps_target"), 10000);
    }

    public void setSteps(@NonNull String dayKey, int steps) {
        prefs.edit().putInt(k("steps_" + dayKey), Math.max(0, steps)).apply();
    }

    public void setStepTarget(int target) {
        prefs.edit().putInt(k("steps_target"), Math.max(500, target)).apply();
    }

    public int getCardioMinutes(@NonNull String dayKey) {
        return prefs.getInt(k("cardio_" + dayKey), 0);
    }

    public void addCardioMinutes(@NonNull String dayKey, int minutes) {
        int updated = Math.max(0, getCardioMinutes(dayKey) + minutes);
        prefs.edit().putInt(k("cardio_" + dayKey), updated).apply();
    }

    public void setCardioMinutes(@NonNull String dayKey, int minutes) {
        prefs.edit().putInt(k("cardio_" + dayKey), Math.max(0, minutes)).apply();
    }

    public int getRolling7DayCardioMinutes(long anchorDayMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(anchorDayMs);
        int sum = 0;
        for (int i = 0; i < 7; i++) {
            sum += getCardioMinutes(dateKey(cal.getTimeInMillis()));
            cal.add(Calendar.DAY_OF_YEAR, -1);
        }
        return sum;
    }

    private String k(@NonNull String suffix) {
        return userId + "_" + suffix;
    }
}
