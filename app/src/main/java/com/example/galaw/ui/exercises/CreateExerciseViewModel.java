package com.example.galaw.ui.exercises;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.repo.ExerciseRepository;
import com.example.galaw.sync.TokenStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Holds draft state and live duplicate/suggestion matching for CreateExerciseFragment.
 */
public class CreateExerciseViewModel extends AndroidViewModel {

    private static final int MAX_SUGGESTIONS = 25;

    private final ExerciseRepository exerciseRepository;
    private final String userId;
    private final LiveData<List<ExerciseEntity>> allExercises;
    private final MutableLiveData<String> draftName = new MutableLiveData<>("");
    private final MediatorLiveData<List<ExerciseEntity>> suggestions = new MediatorLiveData<>();
    private final MediatorLiveData<Boolean> exactDuplicateExists = new MediatorLiveData<>();

    public String category = "";
    public final List<String> primaryMuscles = new ArrayList<>();
    public final List<String> secondaryMuscles = new ArrayList<>();
    public String exerciseType = "Regular";
    @Nullable
    public String equipment = null;
    @Nullable
    public String profile = null;
    @Nullable
    public String position = null;
    public boolean isUnilateral = false;
    public boolean isAlternating = false;
    public boolean trackBodyweight = false;

    @Nullable
    private String editingExerciseId = null;
    private boolean editLoaded = false;

    public CreateExerciseViewModel(@NonNull Application application) {
        super(application);
        userId = new TokenStore(application).getActiveUserId();
        exerciseRepository = new ExerciseRepository(application);
        allExercises = exerciseRepository.observeAvailable(userId);

        suggestions.addSource(allExercises, list -> updateSuggestions());
        suggestions.addSource(draftName, name -> updateSuggestions());

        exactDuplicateExists.addSource(allExercises, list -> updateDuplicateFlag());
        exactDuplicateExists.addSource(draftName, name -> updateDuplicateFlag());
    }

    public boolean isEditMode() {
        return editingExerciseId != null && !editingExerciseId.isEmpty();
    }

    public LiveData<ExerciseEntity> observeExerciseForEdit(@NonNull String exerciseId) {
        editingExerciseId = exerciseId;
        return exerciseRepository.observeById(exerciseId, userId);
    }

    public boolean populateForEditIfNeeded(@NonNull ExerciseEntity entity) {
        if (editLoaded) {
            return false;
        }
        editLoaded = true;
        editingExerciseId = entity.id;
        applyTemplateFromSuggestion(entity);
        return true;
    }

    public LiveData<List<ExerciseEntity>> getSuggestions() {
        return suggestions;
    }

    public LiveData<Boolean> getExactDuplicateExists() {
        return exactDuplicateExists;
    }

    public void setName(@NonNull String name) {
        draftName.setValue(name);
    }

    @NonNull
    public String getName() {
        String val = draftName.getValue();
        return val != null ? val.trim() : "";
    }

    public boolean isValidToSave() {
        return !getName().isEmpty() && category != null && !category.trim().isEmpty();
    }

    public void applyTemplateFromSuggestion(@NonNull ExerciseEntity template) {
        setName(template.name);
        category = template.category != null ? template.category : "";
        primaryMuscles.clear();
        if (template.primaryMuscles != null) {
            primaryMuscles.addAll(template.primaryMuscles);
        }
        secondaryMuscles.clear();
        if (template.secondaryMuscles != null) {
            secondaryMuscles.addAll(template.secondaryMuscles);
        }
        exerciseType = template.exerciseType != null && !template.exerciseType.isEmpty()
                ? template.exerciseType
                : "Regular";
        equipment = template.equipment;
        profile = template.profile;
        position = template.position;
        isUnilateral = template.isUnilateral == 1;
        isAlternating = template.isAlternating == 1;
        trackBodyweight = template.trackBodyweight == 1;
    }

    public void saveCustomExercise(@Nullable ExerciseRepository.ExerciseCreatedCallback callback) {
        if (!isValidToSave()) {
            return;
        }
        String cleanName = getName();
        String cleanCategory = category.trim();
        StringBuilder desc = new StringBuilder();
        desc.append(cleanName).append(" targets ").append(cleanCategory);
        if (profile != null && !profile.isEmpty()) {
            desc.append(" (Profile: ").append(profile).append(")");
        }
        if (position != null && !position.isEmpty()) {
            desc.append(" (Position: ").append(position).append(")");
        }
        desc.append(".");

        if (isEditMode() && editingExerciseId != null) {
            exerciseRepository.updateCustomExercise(
                    editingExerciseId,
                    userId,
                    cleanName,
                    cleanCategory,
                    equipment,
                    desc.toString(),
                    new ArrayList<>(primaryMuscles),
                    new ArrayList<>(secondaryMuscles),
                    exerciseType,
                    profile,
                    position,
                    isUnilateral,
                    isAlternating,
                    trackBodyweight,
                    callback
            );
            return;
        }

        exerciseRepository.createCustomExercise(
                userId,
                cleanName,
                cleanCategory,
                equipment,
                desc.toString(),
                new ArrayList<>(primaryMuscles),
                new ArrayList<>(secondaryMuscles),
                exerciseType,
                profile,
                position,
                isUnilateral,
                isAlternating,
                trackBodyweight,
                callback
        );
    }

    private void updateDuplicateFlag() {
        List<ExerciseEntity> list = allExercises.getValue();
        String q = getName().toLowerCase(Locale.US);
        if (list == null || q.isEmpty()) {
            exactDuplicateExists.setValue(false);
            return;
        }
        for (ExerciseEntity ex : list) {
            if (editingExerciseId != null && editingExerciseId.equals(ex.id)) {
                continue;
            }
            if (ex.name != null && ex.name.trim().toLowerCase(Locale.US).equals(q)) {
                exactDuplicateExists.setValue(true);
                return;
            }
        }
        exactDuplicateExists.setValue(false);
    }

    private void updateSuggestions() {
        List<ExerciseEntity> list = allExercises.getValue();
        if (list == null) {
            suggestions.setValue(Collections.emptyList());
            return;
        }
        String q = getName().toLowerCase(Locale.US);
        if (q.isEmpty()) {
            suggestions.setValue(Collections.emptyList());
            return;
        }
        List<ExerciseEntity> startsWith = new ArrayList<>();
        List<ExerciseEntity> contains = new ArrayList<>();
        for (ExerciseEntity ex : list) {
            if (ex.name == null) {
                continue;
            }
            String lower = ex.name.toLowerCase(Locale.US);
            if (lower.startsWith(q)) {
                startsWith.add(ex);
            } else if (lower.contains(q)) {
                contains.add(ex);
            }
        }
        List<ExerciseEntity> combined = new ArrayList<>(Math.min(MAX_SUGGESTIONS, startsWith.size() + contains.size()));
        for (ExerciseEntity ex : startsWith) {
            if (combined.size() >= MAX_SUGGESTIONS) {
                break;
            }
            combined.add(ex);
        }
        for (ExerciseEntity ex : contains) {
            if (combined.size() >= MAX_SUGGESTIONS) {
                break;
            }
            combined.add(ex);
        }
        suggestions.setValue(combined);
    }
}
