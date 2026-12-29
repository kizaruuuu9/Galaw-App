package com.example.galaw.timer;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import com.example.galaw.R;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.StarterDataSeeder;
import com.example.galaw.data.local.entity.RestTimerStateEntity;
import com.example.galaw.data.repo.RestTimerRepository;
import com.example.galaw.ui.MainActivity;

public class RestTimerService extends Service {

    public static final String ACTION_START = "com.example.galaw.timer.START";
    public static final String ACTION_PAUSE = "com.example.galaw.timer.PAUSE";
    public static final String ACTION_RESUME = "com.example.galaw.timer.RESUME";
    public static final String ACTION_ADJUST = "com.example.galaw.timer.ADJUST";
    public static final String ACTION_STOP = "com.example.galaw.timer.STOP";
    public static final String ACTION_RESTORE = "com.example.galaw.timer.RESTORE";
    public static final String ACTION_COMPLETE_ALARM = "com.example.galaw.timer.COMPLETE_ALARM";

    public static final String EXTRA_USER_ID = "user_id";
    public static final String EXTRA_SESSION_ID = "session_id";
    public static final String EXTRA_EXERCISE_NAME = "exercise_name";
    public static final String EXTRA_DURATION_SEC = "duration_sec";
    public static final String EXTRA_DELTA_SEC = "delta_sec";

    private static final String CHANNEL_ONGOING = "galaw_rest_timer";
    private static final String CHANNEL_DONE = "galaw_rest_timer_done";
    private static final String PREFS_TIMER = "galaw_rest_timer_prefs";
    private static final String KEY_END_TIME_MS = "end_time_ms";
    private static final String KEY_SESSION_ID = "session_id";
    private static final String KEY_EXERCISE_NAME = "exercise_name";
    public static final int NOTIFICATION_ID = 3001;
    private static final int ALARM_REQ_CODE = 3002;

    private RestTimerRepository repository;
    private NotificationManager notificationManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile RestTimerStateEntity cachedState;

    private final Runnable refreshRunnable = new Runnable() {
        @Override
        public void run() {
            RestTimerStateEntity state = cachedState;
            if (state == null) {
                return;
            }
            long now = System.currentTimeMillis();
            RestTimerCalculator.TimerSnapshot snap = RestTimerCalculator.compute(state, now);
            boolean newlyCompleted = state.isCompleted == 0 && snap.remainingMs <= 0L;
            if (newlyCompleted) {
                state.isCompleted = 1;
                AppDatabase.ioExecutor().execute(() -> repository.upsertSync(state));
                cancelCompletionAlarm(RestTimerService.this);
                clearPrefsSnapshot(RestTimerService.this);
                postCompletionAlert(state, snap);
            } else if (snap.isRunning) {
                long remaining = Math.max(250L, Math.min(1000L, snap.remainingMs));
                handler.postDelayed(this, remaining);
            }
        }
    };

    public static Intent startIntent(
            @NonNull Context context,
            @NonNull String userId,
            @Nullable String sessionId,
            @Nullable String exerciseName,
            int durationSec
    ) {
        Intent intent = new Intent(context, RestTimerService.class);
        intent.setAction(ACTION_START);
        intent.putExtra(EXTRA_USER_ID, userId);
        intent.putExtra(EXTRA_SESSION_ID, sessionId);
        intent.putExtra(EXTRA_EXERCISE_NAME, exerciseName);
        intent.putExtra(EXTRA_DURATION_SEC, durationSec);
        return intent;
    }

    public static Intent actionIntent(@NonNull Context context, @NonNull String action) {
        Intent intent = new Intent(context, RestTimerService.class);
        intent.setAction(action);
        return intent;
    }

    public static Intent adjustIntent(@NonNull Context context, int deltaSec) {
        Intent intent = new Intent(context, RestTimerService.class);
        intent.setAction(ACTION_ADJUST);
        intent.putExtra(EXTRA_DELTA_SEC, deltaSec);
        return intent;
    }

    public static void cancelNotificationAndStop(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        cancelCompletionAlarm(appContext);
        clearPrefsSnapshot(appContext);
        NotificationManager nm = (NotificationManager) appContext.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIFICATION_ID);
        }
        appContext.stopService(new Intent(appContext, RestTimerService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        repository = new RestTimerRepository(this);
        notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        createChannels();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null && intent.getAction() != null ? intent.getAction() : ACTION_RESTORE;
        String initialSessionId = intent != null ? intent.getStringExtra(EXTRA_SESSION_ID) : getSavedSessionId(this);
        startForegroundSafe(buildNotification("Rest Timer", "Timer running", false, true, initialSessionId, 0L));

        AppDatabase.ioExecutor().execute(() -> {
            long now = System.currentTimeMillis();
            if (ACTION_START.equals(action) && intent != null) {
                String userId = intent.getStringExtra(EXTRA_USER_ID);
                if (userId == null) {
                    userId = StarterDataSeeder.LOCAL_GUEST_USER_ID;
                }
                String sessionId = intent.getStringExtra(EXTRA_SESSION_ID);
                String exName = intent.getStringExtra(EXTRA_EXERCISE_NAME);
                int duration = intent.getIntExtra(EXTRA_DURATION_SEC, 120);
                repository.startTimerSync(userId, sessionId, exName, duration, now);
                cachedState = repository.getStateSync(userId);
                syncNotificationAndAlarm(cachedState, now);
            } else if (ACTION_PAUSE.equals(action)) {
                RestTimerStateEntity current = repository.getAnyActiveStateSync();
                if (current != null) {
                    RestTimerCalculator.pause(current, now);
                    repository.upsertSync(current);
                    cachedState = current;
                    cancelCompletionAlarm(this);
                    syncNotificationAndAlarm(cachedState, now);
                } else {
                    stopSelfSafely();
                }
            } else if (ACTION_RESUME.equals(action)) {
                RestTimerStateEntity current = repository.getAnyActiveStateSync();
                if (current != null) {
                    RestTimerCalculator.resume(current, now);
                    repository.upsertSync(current);
                    cachedState = current;
                    syncNotificationAndAlarm(cachedState, now);
                } else {
                    stopSelfSafely();
                }
            } else if (ACTION_ADJUST.equals(action) && intent != null) {
                int delta = intent.getIntExtra(EXTRA_DELTA_SEC, 30);
                RestTimerStateEntity current = repository.getAnyActiveStateSync();
                if (current != null) {
                    RestTimerCalculator.adjustDuration(current, delta, now);
                    repository.upsertSync(current);
                    cachedState = current;
                    syncNotificationAndAlarm(cachedState, now);
                } else {
                    stopSelfSafely();
                }
            } else if (ACTION_COMPLETE_ALARM.equals(action)) {
                RestTimerStateEntity current = repository.getAnyActiveStateSync();
                if (current != null) {
                    cachedState = current;
                    RestTimerCalculator.TimerSnapshot snap = RestTimerCalculator.compute(current, now);
                    if (snap.remainingMs <= 0L) {
                        current.isCompleted = 1;
                        repository.upsertSync(current);
                        clearPrefsSnapshot(this);
                        postCompletionAlert(current, snap);
                    } else {
                        syncNotificationAndAlarm(current, now);
                    }
                } else {
                    stopSelfSafely();
                }
            } else if (ACTION_STOP.equals(action)) {
                RestTimerStateEntity current = repository.getAnyActiveStateSync();
                if (current != null) {
                    repository.clearSync(current.userId);
                }
                cachedState = null;
                cancelCompletionAlarm(this);
                clearPrefsSnapshot(this);
                stopSelfSafely();
            } else {
                // ACTION_RESTORE (process restart, task swipe, or reboot)
                RestTimerStateEntity current = repository.getAnyActiveStateSync();
                if (current != null) {
                    cachedState = current;
                    syncNotificationAndAlarm(current, now);
                } else {
                    cancelCompletionAlarm(this);
                    clearPrefsSnapshot(this);
                    stopSelfSafely();
                }
            }
        });

        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        RestTimerStateEntity state = cachedState;
        if (state != null && state.isCompleted == 0) {
            long now = System.currentTimeMillis();
            RestTimerCalculator.TimerSnapshot snap = RestTimerCalculator.compute(state, now);
            if (snap.isRunning && snap.remainingMs > 0L) {
                scheduleCompletionAlarm(this, now + snap.remainingMs);
            }
        }
    }

    private void syncNotificationAndAlarm(@Nullable RestTimerStateEntity state, long nowMs) {
        if (state == null) {
            stopSelfSafely();
            return;
        }
        RestTimerCalculator.TimerSnapshot snap = RestTimerCalculator.compute(state, nowMs);
        if (snap.isCompleted) {
            state.isCompleted = 1;
            repository.upsertSync(state);
            cancelCompletionAlarm(this);
            clearPrefsSnapshot(this);
            handler.post(() -> {
                handler.removeCallbacks(refreshRunnable);
                postCompletionAlert(state, snap);
            });
            return;
        }

        long endTimeMs = nowMs + Math.max(0L, snap.remainingMs);
        if (snap.isRunning) {
            savePrefsSnapshot(this, endTimeMs, state.sessionId, state.exerciseName);
            scheduleCompletionAlarm(this, endTimeMs);
        } else {
            cancelCompletionAlarm(this);
        }

        handler.post(() -> {
            handler.removeCallbacks(refreshRunnable);
            updateOngoingNotification(state, snap, endTimeMs);
            if (snap.isRunning) {
                handler.postDelayed(refreshRunnable, Math.min(1000L, Math.max(250L, snap.remainingMs)));
            }
        });
    }

    private void stopSelfSafely() {
        handler.post(() -> {
            handler.removeCallbacks(refreshRunnable);
            stopForeground(STOP_FOREGROUND_REMOVE);
            if (notificationManager != null) {
                notificationManager.cancel(NOTIFICATION_ID);
            }
            stopSelf();
        });
    }

    private void updateOngoingNotification(
            @NonNull RestTimerStateEntity state,
            @NonNull RestTimerCalculator.TimerSnapshot snap,
            long endTimeMs
    ) {
        if (snap.isCompleted) {
            postCompletionAlert(state, snap);
            return;
        }
        String title = state.exerciseName != null && !state.exerciseName.isEmpty()
                ? "Rest • " + state.exerciseName
                : "Rest Timer";
        String countdown = RestTimerCalculator.formatCountdown(snap.remainingMs);
        String body = snap.isPaused ? "Paused • " + countdown : "Counting down • Tap to return";
        notifySafely(buildNotification(title, body, snap.isPaused, false, state.sessionId, endTimeMs));
    }

    private void postCompletionAlert(
            @NonNull RestTimerStateEntity state,
            @NonNull RestTimerCalculator.TimerSnapshot snap
    ) {
        String title = state.exerciseName != null && !state.exerciseName.isEmpty()
                ? "Rest Complete • " + state.exerciseName
                : "Rest Complete";
        String countdown = RestTimerCalculator.formatCountdown(snap.remainingMs);
        Notification doneNotif = new NotificationCompat.Builder(this, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_galaw_brand)
                .setContentTitle(title)
                .setContentText("Rest complete (" + countdown + ") • Tap to return to workout")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOnlyAlertOnce(true)
                .setAutoCancel(false)
                .setOngoing(true)
                .setUsesChronometer(false)
                .setContentIntent(openAppPendingIntent(state.sessionId))
                .addAction(0, "+30s", servicePendingIntent(adjustIntent(this, 30), 203))
                .addAction(0, "Dismiss", servicePendingIntent(actionIntent(this, ACTION_STOP), 204))
                .build();
        notifySafely(doneNotif);
    }

    private void notifySafely(@NonNull Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return;
        }
        notificationManager.notify(NOTIFICATION_ID, notification);
    }

    private Notification buildNotification(
            String title,
            String content,
            boolean paused,
            boolean initial,
            @Nullable String sessionId,
            long endTimeMs
    ) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ONGOING)
                .setSmallIcon(R.drawable.ic_galaw_brand)
                .setContentTitle(title)
                .setContentText(content)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setContentIntent(openAppPendingIntent(sessionId));

        if (!initial && !paused && endTimeMs > System.currentTimeMillis()) {
            builder.setWhen(endTimeMs)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true);
        } else {
            builder.setUsesChronometer(false);
        }

        if (!initial) {
            if (paused) {
                builder.addAction(0, "Resume", servicePendingIntent(actionIntent(this, ACTION_RESUME), 201));
            } else {
                builder.addAction(0, "Pause", servicePendingIntent(actionIntent(this, ACTION_PAUSE), 202));
            }
            builder.addAction(0, "+30s", servicePendingIntent(adjustIntent(this, 30), 203));
            builder.addAction(0, "Skip", servicePendingIntent(actionIntent(this, ACTION_STOP), 204));
        }
        return builder.build();
    }

    private PendingIntent openAppPendingIntent(@Nullable String sessionId) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (sessionId != null && !sessionId.isEmpty()) {
            intent.putExtra(MainActivity.EXTRA_OPEN_SESSION_ID, sessionId);
        }
        return PendingIntent.getActivity(
                this,
                100,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private PendingIntent servicePendingIntent(Intent intent, int reqCode) {
        return PendingIntent.getService(
                this,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static PendingIntent alarmPendingIntent(@NonNull Context context) {
        Intent intent = new Intent(context, RestTimerService.class);
        intent.setAction(ACTION_COMPLETE_ALARM);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return PendingIntent.getForegroundService(context, ALARM_REQ_CODE, intent, flags);
        }
        return PendingIntent.getService(context, ALARM_REQ_CODE, intent, flags);
    }

    private static void scheduleCompletionAlarm(@NonNull Context context, long triggerAtMs) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        PendingIntent pi = alarmPendingIntent(context);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
            }
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
        }
    }

    private static void cancelCompletionAlarm(@NonNull Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(alarmPendingIntent(context));
        }
    }

    private static void savePrefsSnapshot(
            @NonNull Context context,
            long endTimeMs,
            @Nullable String sessionId,
            @Nullable String exerciseName
    ) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_TIMER, Context.MODE_PRIVATE);
        prefs.edit()
                .putLong(KEY_END_TIME_MS, endTimeMs)
                .putString(KEY_SESSION_ID, sessionId)
                .putString(KEY_EXERCISE_NAME, exerciseName)
                .apply();
    }

    private static void clearPrefsSnapshot(@NonNull Context context) {
        context.getSharedPreferences(PREFS_TIMER, Context.MODE_PRIVATE).edit().clear().apply();
    }

    @Nullable
    private static String getSavedSessionId(@NonNull Context context) {
        return context.getSharedPreferences(PREFS_TIMER, Context.MODE_PRIVATE)
                .getString(KEY_SESSION_ID, null);
    }

    private void startForegroundSafe(Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ongoing = new NotificationChannel(
                    CHANNEL_ONGOING,
                    "Rest Timer",
                    NotificationManager.IMPORTANCE_LOW
            );
            ongoing.setDescription("Ongoing workout rest timer countdown");
            notificationManager.createNotificationChannel(ongoing);

            NotificationChannel done = new NotificationChannel(
                    CHANNEL_DONE,
                    "Rest Complete Alerts",
                    NotificationManager.IMPORTANCE_HIGH
            );
            done.setDescription("Alerts when your rest interval completes");
            notificationManager.createNotificationChannel(done);
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(refreshRunnable);
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (notificationManager != null) {
            notificationManager.cancel(NOTIFICATION_ID);
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
