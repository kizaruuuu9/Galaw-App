package com.example.galaw.ui.session;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.NavController;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.repo.RestTimerRepository;
import com.example.galaw.data.repo.SessionRepository;
import com.example.galaw.databinding.BottomSheetActiveSessionPromptBinding;
import com.example.galaw.sync.TokenStore;
import com.example.galaw.timer.RestTimerService;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Handles launching a workout template while checking for:
 * 1) Same-workout active session -> Continue Session / End Session prompt.
 * 2) Different-workout active session -> Simultaneous sessions notice ("Don't show this again").
 */
public final class SessionLaunchHelper {

    private static final String PREFS_NAME = "galaw_prefs";
    private static final String KEY_SUPPRESS_MULTI_NOTICE = "suppress_multi_session_notice";

    private SessionLaunchHelper() {
    }

    public static void launchTemplateWorkout(
            @NonNull Activity activity,
            @NonNull NavController navController,
            @Nullable String templateId,
            @NonNull String templateName
    ) {
        Context appContext = activity.getApplicationContext();
        String userId = new TokenStore(appContext).getActiveUserId();
        SessionRepository sessionRepo = new SessionRepository(appContext);

        sessionRepo.inspectSessionLaunch(userId, templateId, (sameActive, otherActive) -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            activity.runOnUiThread(() -> {
                if (sameActive != null) {
                    showContinueOrEndPrompt(activity, navController, sessionRepo, userId, sameActive);
                } else if (otherActive != null && !isMultiSessionNoticeSuppressed(appContext)) {
                    showSimultaneousNotice(activity, navController, sessionRepo, userId, templateId, templateName);
                } else {
                    startAndOpen(activity, navController, sessionRepo, userId, templateId, templateName);
                }
            });
        });
    }

    private static void showContinueOrEndPrompt(
            @NonNull Activity activity,
            @NonNull NavController navController,
            @NonNull SessionRepository sessionRepo,
            @NonNull String userId,
            @NonNull WorkoutSessionEntity activeSession
    ) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        BottomSheetActiveSessionPromptBinding sheetBinding =
                BottomSheetActiveSessionPromptBinding.inflate(LayoutInflater.from(activity));
        dialog.setContentView(sheetBinding.getRoot());

        sheetBinding.tvPromptWorkoutName.setText(activeSession.name);
        long elapsedMs = Math.max(0L, System.currentTimeMillis() - activeSession.startedAtMs);
        sheetBinding.tvPromptElapsed.setText(
                "In progress • " + ActiveWorkoutViewModel.formatElapsedClock(elapsedMs)
        );

        sheetBinding.btnContinueSession.setOnClickListener(v -> {
            dialog.dismiss();
            openSession(navController, activeSession.id);
        });

        sheetBinding.btnEndSession.setOnClickListener(v -> {
            dialog.dismiss();
            RestTimerService.cancelNotificationAndStop(activity);
            new RestTimerRepository(activity).clearAsync(userId);
            sessionRepo.finishSession(activeSession.id, userId);
            Toast.makeText(activity, "Session ended", Toast.LENGTH_SHORT).show();
        });

        dialog.show();
    }

    private static void showSimultaneousNotice(
            @NonNull Activity activity,
            @NonNull NavController navController,
            @NonNull SessionRepository sessionRepo,
            @NonNull String userId,
            @Nullable String templateId,
            @NonNull String templateName
    ) {
        float density = activity.getResources().getDisplayMetrics().density;
        int pad = (int) (20 * density);
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, (int) (10 * density), pad, 0);

        TextView msg = new TextView(activity);
        msg.setText("You already have an active workout session in progress. "
                + "You can run multiple sessions at the same time—do you want to start this one too?");
        msg.setTextColor(activity.getColor(R.color.text_secondary));
        msg.setTextSize(14f);
        layout.addView(msg);

        CheckBox cbDontShow = new CheckBox(activity);
        cbDontShow.setText("Don't show this again");
        cbDontShow.setChecked(false);
        cbDontShow.setTextColor(activity.getColor(R.color.text_primary));
        cbDontShow.setPadding(0, (int) (12 * density), 0, 0);
        layout.addView(cbDontShow);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Another Session Active")
                .setView(layout)
                .setPositiveButton("Start Anyway", (d, w) -> {
                    if (cbDontShow.isChecked()) {
                        setSuppressMultiSessionNotice(activity, true);
                    }
                    startAndOpen(activity, navController, sessionRepo, userId, templateId, templateName);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void startAndOpen(
            @NonNull Activity activity,
            @NonNull NavController navController,
            @NonNull SessionRepository sessionRepo,
            @NonNull String userId,
            @Nullable String templateId,
            @NonNull String templateName
    ) {
        sessionRepo.startNewSessionFromTemplate(userId, templateId, templateName, sessionId -> {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                activity.runOnUiThread(() -> openSession(navController, sessionId));
            }
        });
    }

    private static void openSession(@NonNull NavController navController, @NonNull String sessionId) {
        Bundle args = new Bundle();
        args.putString("sessionId", sessionId);
        navController.navigate(R.id.activeWorkoutFragment, args);
    }

    public static boolean isMultiSessionNoticeSuppressed(@NonNull Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_SUPPRESS_MULTI_NOTICE, false);
    }

    public static void setSuppressMultiSessionNotice(@NonNull Context context, boolean suppress) {
        context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SUPPRESS_MULTI_NOTICE, suppress)
                .apply();
    }
}
