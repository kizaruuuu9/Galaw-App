package com.example.galaw.ui.common;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import java.util.Locale;

/**
 * UI display unit preference (kg vs lbs). Room always stores canonical kg, metres, and seconds.
 */
public final class UnitPreferences {

    private static final String PREFS_NAME = "galaw_prefs";
    private static final String KEY_USE_LBS = "use_lbs";
    private static final double KG_TO_LBS = 2.2046226218;
    private static final MutableLiveData<Boolean> USE_LBS_LIVE_DATA = new MutableLiveData<>();

    private UnitPreferences() {
    }

    public static boolean isLbs(@NonNull Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        boolean val = prefs.getBoolean(KEY_USE_LBS, false);
        Boolean current = USE_LBS_LIVE_DATA.getValue();
        if (current == null || current != val) {
            USE_LBS_LIVE_DATA.postValue(val);
        }
        return val;
    }

    @NonNull
    public static LiveData<Boolean> observeIsLbs(@NonNull Context context) {
        boolean val = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_USE_LBS, false);
        Boolean current = USE_LBS_LIVE_DATA.getValue();
        if (current == null || current != val) {
            USE_LBS_LIVE_DATA.setValue(val);
        }
        return USE_LBS_LIVE_DATA;
    }

    public static void setUseLbs(@NonNull Context context, boolean useLbs) {
        context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_USE_LBS, useLbs)
                .apply();
        USE_LBS_LIVE_DATA.setValue(useLbs);
    }

    public static double toDisplayWeight(double kg, boolean useLbs) {
        return useLbs ? kg * KG_TO_LBS : kg;
    }

    public static double toCanonicalKg(double displayValue, boolean useLbs) {
        return useLbs ? displayValue / KG_TO_LBS : displayValue;
    }

    @NonNull
    public static String weightUnitLabel(boolean useLbs) {
        return useLbs ? "lbs" : "kg";
    }

    @NonNull
    public static String formatWeight(double kg, boolean useLbs) {
        double val = toDisplayWeight(kg, useLbs);
        if (Math.abs(val - Math.rint(val)) < 0.05) {
            return String.format(Locale.US, "%.0f %s", Math.rint(val), weightUnitLabel(useLbs));
        }
        return String.format(Locale.US, "%.1f %s", val, weightUnitLabel(useLbs));
    }
}
