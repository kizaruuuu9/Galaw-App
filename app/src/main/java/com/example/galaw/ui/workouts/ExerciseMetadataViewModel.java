package com.example.galaw.ui.workouts;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.StarterDataSeeder;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.repo.WorkoutRepository;
import java.util.ArrayList;
import java.util.List;

public class ExerciseMetadataViewModel extends AndroidViewModel {

    private final WorkoutRepository repository;
    private final String userId;

    public ExerciseMetadataViewModel(@NonNull Application application) {
        super(application);
        userId = new com.example.galaw.sync.TokenStore(application).getActiveUserId();
        repository = new WorkoutRepository(application);
    }

    public LiveData<TemplateExerciseEntity> observeTemplateExercise(@NonNull String templateExerciseId) {
        return repository.observeTemplateExercise(templateExerciseId, userId);
    }

    public void updateSets(@NonNull TemplateExerciseEntity current, int sets) {
        current.targetSets = Math.max(1, sets);
        repository.updateTemplateExercise(current);
    }

    public void updateReps(@NonNull TemplateExerciseEntity current, int repMin, int repMax) {
        current.repMin = Math.max(1, repMin);
        current.repMax = Math.max(current.repMin, repMax);
        repository.updateTemplateExercise(current);
    }

    public void updateRir(@NonNull TemplateExerciseEntity current, @Nullable Integer rir) {
        current.targetRir = rir;
        repository.updateTemplateExercise(current);
    }

    public void updateRest(@NonNull TemplateExerciseEntity current, int seconds) {
        current.restSeconds = Math.max(0, seconds);
        repository.updateTemplateExercise(current);
    }

    public void updateTempo(@NonNull TemplateExerciseEntity current, @Nullable String tempo) {
        current.tempo = (tempo == null || tempo.trim().isEmpty()) ? null : tempo.trim();
        repository.updateTemplateExercise(current);
    }

    public void updateNotes(@NonNull TemplateExerciseEntity current, @Nullable String notes) {
        current.notes = (notes == null || notes.trim().isEmpty()) ? null : notes.trim();
        repository.updateTemplateExercise(current);
    }

    public void updateAlternatives(@NonNull TemplateExerciseEntity current, @NonNull List<String> ids) {
        current.alternativeExerciseIds = new ArrayList<>(ids);
        repository.updateTemplateExercise(current);
    }

    public void updateUnilateral(@NonNull TemplateExerciseEntity current, boolean unilateral) {
        current.isUnilateral = unilateral ? 1 : 0;
        repository.updateTemplateExercise(current);
    }

    public void resetDefaults(@NonNull TemplateExerciseEntity current) {
        current.targetSets = 3;
        current.repMin = 8;
        current.repMax = 12;
        current.targetRir = null;
        current.restSeconds = 120;
        current.tempo = null;
        repository.updateTemplateExercise(current);
    }
}
