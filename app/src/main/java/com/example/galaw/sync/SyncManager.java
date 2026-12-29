package com.example.galaw.sync;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

public final class SyncManager {

    private static final String UNIQUE_NOW = "galaw_sync_now";
    private static final String UNIQUE_DEBOUNCED = "galaw_sync_debounced";
    private static final String UNIQUE_PERIODIC = "galaw_sync_periodic";

    private SyncManager() {
    }

    public static void triggerSyncNow(@NonNull Context context) {
        TokenStore store = new TokenStore(context);
        if (!store.isSignedIn() || !store.isSyncEnabled() || store.isSyncAuthPaused()) {
            return;
        }
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniqueWork(UNIQUE_NOW, ExistingWorkPolicy.REPLACE, request);
    }

    /**
     * Batches rapid local edits into a single delta sync once connected.
     */
    public static void scheduleDebouncedSync(@NonNull Context context) {
        TokenStore store = new TokenStore(context);
        if (!store.isSignedIn() || !store.isSyncEnabled() || store.isSyncAuthPaused()) {
            return;
        }
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setInitialDelay(4, TimeUnit.SECONDS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniqueWork(UNIQUE_DEBOUNCED, ExistingWorkPolicy.REPLACE, request);
    }

    public static void schedulePeriodicSync(@NonNull Context context) {
        TokenStore store = new TokenStore(context);
        if (!store.isSignedIn() || !store.isSyncEnabled() || store.isSyncAuthPaused()) {
            return;
        }
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(SyncWorker.class, 6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniquePeriodicWork(UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    public static void pauseSyncWork(@NonNull Context context) {
        WorkManager wm = WorkManager.getInstance(context.getApplicationContext());
        wm.cancelUniqueWork(UNIQUE_NOW);
        wm.cancelUniqueWork(UNIQUE_DEBOUNCED);
        wm.cancelUniqueWork(UNIQUE_PERIODIC);
    }
}
