package com.example.galaw.ui.exercises;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.galaw.data.local.dao.ExerciseDao;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.repo.ExerciseRepository;
import com.example.galaw.data.repo.WorkoutRepository;
import com.example.galaw.sync.TokenStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ExercisePickerViewModel extends AndroidViewModel {

    private final ExerciseRepository exerciseRepository;
    private final WorkoutRepository workoutRepository;
    private final String userId;

    private final LiveData<List<ExerciseEntity>> allExercises;
    private final LiveData<List<ExerciseDao.ExerciseUsageStat>> usageStats;
    private final LiveData<List<WorkoutFolderEntity>> folders;

    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> categoryFilter = new MutableLiveData<>(null);
    private final MutableLiveData<String> equipmentFilter = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> customOnlyFilter = new MutableLiveData<>(false);
    private final MediatorLiveData<List<ExerciseEntity>> filteredExercises = new MediatorLiveData<>();

    public ExercisePickerViewModel(@NonNull Application application) {
        super(application);
        userId = new TokenStore(application).getActiveUserId();
        exerciseRepository = new ExerciseRepository(application);
        workoutRepository = new WorkoutRepository(application);
        allExercises = exerciseRepository.observeAvailable(userId);
        usageStats = exerciseRepository.observeUsageStats(userId);
        folders = workoutRepository.observeFolders(userId);

        filteredExercises.addSource(allExercises, list -> applyFilter());
        filteredExercises.addSource(usageStats, stats -> applyFilter());
        filteredExercises.addSource(searchQuery, q -> applyFilter());
        filteredExercises.addSource(categoryFilter, c -> applyFilter());
        filteredExercises.addSource(equipmentFilter, e -> applyFilter());
        filteredExercises.addSource(customOnlyFilter, customOnly -> applyFilter());
    }

    public LiveData<List<ExerciseEntity>> getFilteredExercises() {
        return filteredExercises;
    }

    public LiveData<List<WorkoutFolderEntity>> getFolders() {
        return folders;
    }

    public void setSearchQuery(@NonNull String query) {
        searchQuery.setValue(query);
    }

    @Nullable
    public String getCategoryFilter() {
        return categoryFilter.getValue();
    }

    @Nullable
    public String getEquipmentFilter() {
        return equipmentFilter.getValue();
    }

    public boolean isCustomOnlyFilter() {
        return Boolean.TRUE.equals(customOnlyFilter.getValue());
    }

    public boolean toggleCustomOnlyFilter() {
        boolean next = !isCustomOnlyFilter();
        customOnlyFilter.setValue(next);
        return next;
    }

    public void setCustomOnlyFilter(boolean customOnly) {
        customOnlyFilter.setValue(customOnly);
    }

    public void setFilters(@Nullable String category, @Nullable String equipment, boolean customOnly) {
        categoryFilter.setValue(category);
        equipmentFilter.setValue(equipment);
        customOnlyFilter.setValue(customOnly);
    }

    public boolean hasActiveFilters() {
        return (categoryFilter.getValue() != null && !categoryFilter.getValue().isEmpty())
                || (equipmentFilter.getValue() != null && !equipmentFilter.getValue().isEmpty())
                || Boolean.TRUE.equals(customOnlyFilter.getValue());
    }

    public void addExercisesToTemplate(@NonNull String templateId, @NonNull List<String> exerciseIds) {
        workoutRepository.addExercisesToTemplate(userId, templateId, exerciseIds);
    }

    public void replaceTemplateExercise(@NonNull String templateExerciseId, @NonNull String newExerciseId) {
        workoutRepository.replaceTemplateExercise(templateExerciseId, userId, newExerciseId);
    }

    public void addWorkoutToFolder(
            @NonNull WorkoutFolderEntity folder,
            @NonNull List<String> exerciseIds,
            @Nullable WorkoutRepository.TemplateCreatedCallback callback
    ) {
        workoutRepository.addWorkoutToFolder(userId, folder.id, folder.name, exerciseIds, callback);
    }

    public void createFolderAndAddWorkout(
            @NonNull String folderName,
            @NonNull List<String> exerciseIds,
            @Nullable WorkoutRepository.TemplateCreatedCallback callback
    ) {
        workoutRepository.createFolderAndAddWorkout(userId, folderName, exerciseIds, callback);
    }

    private void applyFilter() {
        List<ExerciseEntity> source = allExercises.getValue();
        if (source == null) {
            return;
        }
        String q = searchQuery.getValue() == null ? "" : searchQuery.getValue().trim().toLowerCase(Locale.US);
        String cat = categoryFilter.getValue();
        String equip = equipmentFilter.getValue();
        boolean customOnly = Boolean.TRUE.equals(customOnlyFilter.getValue());

        Map<String, ExerciseDao.ExerciseUsageStat> statsById = new HashMap<>();
        List<ExerciseDao.ExerciseUsageStat> stats = usageStats.getValue();
        if (stats != null) {
            for (ExerciseDao.ExerciseUsageStat st : stats) {
                if (st.exerciseId != null) {
                    statsById.put(st.exerciseId, st);
                }
            }
        }

        List<ExerciseEntity> out = new ArrayList<>();
        for (ExerciseEntity ex : source) {
            if (customOnly && ex.isCustom != 1) {
                continue;
            }
            if (cat != null && !cat.isEmpty() && !cat.equalsIgnoreCase(ex.category)) {
                continue;
            }
            if (equip != null && !equip.isEmpty()) {
                if (ex.equipment == null || !ex.equipment.equalsIgnoreCase(equip)) {
                    continue;
                }
            }
            if (!q.isEmpty()) {
                boolean matchesName = ex.name.toLowerCase(Locale.US).contains(q);
                boolean matchesCat = ex.category.toLowerCase(Locale.US).contains(q);
                boolean matchesEquip = ex.equipment != null && ex.equipment.toLowerCase(Locale.US).contains(q);
                boolean matchesMuscles = containsIgnoreCase(ex.primaryMuscles, q)
                        || containsIgnoreCase(ex.secondaryMuscles, q);
                if (!matchesName && !matchesCat && !matchesEquip && !matchesMuscles) {
                    continue;
                }
            }
            out.add(ex);
        }

        // Order RECENT / most-tracked first, then custom exercises, then alphabetical
        out.sort((a, b) -> {
            ExerciseDao.ExerciseUsageStat sa = statsById.get(a.id);
            ExerciseDao.ExerciseUsageStat sb = statsById.get(b.id);
            int countA = sa != null ? sa.trackedCount : 0;
            int countB = sb != null ? sb.trackedCount : 0;
            if (countA != countB) {
                return Integer.compare(countB, countA);
            }
            long lastA = sa != null ? sa.lastTrackedMs : 0L;
            long lastB = sb != null ? sb.lastTrackedMs : 0L;
            if (lastA != lastB) {
                return Long.compare(lastB, lastA);
            }
            if (a.isCustom != b.isCustom) {
                return Integer.compare(b.isCustom, a.isCustom);
            }
            return a.name.compareToIgnoreCase(b.name);
        });

        filteredExercises.setValue(out);
    }

    private static boolean containsIgnoreCase(@Nullable List<String> list, @NonNull String query) {
        if (list == null) {
            return false;
        }
        for (String item : list) {
            if (item != null && item.toLowerCase(Locale.US).contains(query)) {
                return true;
            }
        }
        return false;
    }
}
