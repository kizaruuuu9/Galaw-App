package com.example.galaw.ui.stats;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.StarterDataSeeder;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.data.repo.SessionRepository;
import java.util.List;

public class StatsViewModel extends AndroidViewModel {

    private final SessionRepository sessionRepository;
    private final String userId;

    public StatsViewModel(@NonNull Application application) {
        super(application);
        userId = new com.example.galaw.sync.TokenStore(application).getActiveUserId();
        sessionRepository = new SessionRepository(application);
    }

    public LiveData<List<WorkoutSessionEntity>> observeCompletedSessions() {
        return sessionRepository.observeCompletedSessions(userId);
    }

    public LiveData<List<LoggedSetWithExercise>> observeAllCompletedSets() {
        return sessionRepository.observeAllCompletedSetsWithExercise(userId);
    }

    public void deleteSession(@NonNull String sessionId) {
        sessionRepository.softDeleteSessionCascade(sessionId, userId);
    }

    public static double computeEpley1Rm(double weightKg, int reps) {
        if (weightKg <= 0.0 || reps <= 0) {
            return 0.0;
        }
        if (reps == 1) {
            return weightKg;
        }
        return weightKg * (1.0 + reps / 30.0);
    }
}
