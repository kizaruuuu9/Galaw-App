package com.example.galaw.data.repo;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.dao.RestTimerDao;
import com.example.galaw.data.local.entity.RestTimerStateEntity;
import com.example.galaw.timer.RestTimerCalculator;
import java.util.concurrent.ExecutorService;

public class RestTimerRepository {

    private final RestTimerDao restTimerDao;
    private final ExecutorService executor;

    public RestTimerRepository(@NonNull Context context) {
        this(AppDatabase.getInstance(context));
    }

    public RestTimerRepository(@NonNull AppDatabase db) {
        this(db.restTimerDao(), AppDatabase.ioExecutor());
    }

    public RestTimerRepository(@NonNull RestTimerDao restTimerDao, @NonNull ExecutorService executor) {
        this.restTimerDao = restTimerDao;
        this.executor = executor;
    }

    public LiveData<RestTimerStateEntity> observeState(@NonNull String userId) {
        return restTimerDao.observeState(userId);
    }

    @Nullable
    public RestTimerStateEntity getStateSync(@NonNull String userId) {
        return restTimerDao.getStateSync(userId);
    }

    @Nullable
    public RestTimerStateEntity getAnyActiveStateSync() {
        return restTimerDao.getAnyActiveStateSync();
    }

    public void startTimerSync(
            @NonNull String userId,
            @Nullable String sessionId,
            @Nullable String exerciseName,
            int durationSec,
            long nowMs
    ) {
        RestTimerStateEntity state = RestTimerCalculator.createStarted(
                userId, sessionId, exerciseName, durationSec, nowMs
        );
        restTimerDao.upsert(state);
    }

    public void upsertSync(@NonNull RestTimerStateEntity state) {
        restTimerDao.upsert(state);
    }

    public void clearSync(@NonNull String userId) {
        restTimerDao.clear(userId);
    }

    public void clearAsync(@NonNull String userId) {
        executor.execute(() -> restTimerDao.clear(userId));
    }
}
