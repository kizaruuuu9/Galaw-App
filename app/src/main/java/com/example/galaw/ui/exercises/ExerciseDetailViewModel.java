package com.example.galaw.ui.exercises;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.StarterDataSeeder;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.repo.ExerciseRepository;
import com.example.galaw.data.repo.SessionRepository;
import java.util.List;

public class ExerciseDetailViewModel extends AndroidViewModel {

    private final ExerciseRepository exerciseRepository;
    private final SessionRepository sessionRepository;
    private final String userId;

    public ExerciseDetailViewModel(@NonNull Application application) {
        super(application);
        userId = new com.example.galaw.sync.TokenStore(application).getActiveUserId();
        exerciseRepository = new ExerciseRepository(application);
        sessionRepository = new SessionRepository(application);
    }

    public LiveData<ExerciseEntity> observeExercise(@NonNull String exerciseId) {
        return exerciseRepository.observeById(exerciseId, userId);
    }

    public LiveData<List<ExerciseEntity>> observeRelated(@NonNull String category, @NonNull String excludeId) {
        return exerciseRepository.observeRelated(userId, category, excludeId, 5);
    }

    public LiveData<List<LoggedSetEntity>> observeSetHistory(@NonNull String exerciseId) {
        return sessionRepository.observeCompletedSetsForExercise(exerciseId, userId);
    }

    public void deleteCustomExercise(@NonNull String exerciseId) {
        exerciseRepository.softDeleteCustomExercise(exerciseId, userId);
    }
}
