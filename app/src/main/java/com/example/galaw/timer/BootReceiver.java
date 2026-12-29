package com.example.galaw.timer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.content.ContextCompat;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.entity.RestTimerStateEntity;
import com.example.galaw.data.repo.RestTimerRepository;

/**
 * Restores an active or paused rest timer notification after device reboot.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        PendingResult pendingResult = goAsync();
        Context appContext = context.getApplicationContext();
        AppDatabase.ioExecutor().execute(() -> {
            try {
                RestTimerRepository repo = new RestTimerRepository(appContext);
                RestTimerStateEntity state = repo.getAnyActiveStateSync();
                if (state != null && (state.isRunning == 1 || state.pausedAtMs != null)) {
                    Intent serviceIntent = RestTimerService.actionIntent(
                            appContext,
                            RestTimerService.ACTION_RESTORE
                    );
                    ContextCompat.startForegroundService(appContext, serviceIntent);
                }
            } finally {
                pendingResult.finish();
            }
        });
    }
}
