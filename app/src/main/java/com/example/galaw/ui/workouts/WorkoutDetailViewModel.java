package com.example.galaw.ui.workouts;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;
import com.example.galaw.data.local.StarterDataSeeder;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.TemplateExerciseWithDetail;
import com.example.galaw.data.repo.WorkoutRepository;
import com.example.galaw.ui.common.FormatUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class WorkoutDetailViewModel extends AndroidViewModel {

    public static class MuscleBreakdownItem {
        public final String muscleName;
        public final int workingSets;

        public MuscleBreakdownItem(String muscleName, int workingSets) {
            this.muscleName = muscleName;
            this.workingSets = workingSets;
        }
    }

    public static class BreakdownSummary {
        public final int exerciseCount;
        public final int workingSets;
        public final String totalRepsLabel;
        public final int muscleGroupCount;
        public final String muscleSummaryLine;
        public final List<MuscleBreakdownItem> muscleBreakdown;

        public BreakdownSummary(
                int exerciseCount,
                int workingSets,
                String totalRepsLabel,
                int muscleGroupCount,
                String muscleSummaryLine,
                List<MuscleBreakdownItem> muscleBreakdown
        ) {
            this.exerciseCount = exerciseCount;
            this.workingSets = workingSets;
            this.totalRepsLabel = totalRepsLabel;
            this.muscleGroupCount = muscleGroupCount;
            this.muscleSummaryLine = muscleSummaryLine;
            this.muscleBreakdown = muscleBreakdown;
        }
    }

    private final WorkoutRepository repository;
    private final com.example.galaw.data.repo.SessionRepository sessionRepository;
    private final String userId;

    public WorkoutDetailViewModel(@NonNull Application application) {
        super(application);
        userId = new com.example.galaw.sync.TokenStore(application).getActiveUserId();
        repository = new WorkoutRepository(application);
        sessionRepository = new com.example.galaw.data.repo.SessionRepository(application);
    }

    public void startOrResumeSession(
            @NonNull String templateId,
            @NonNull String fallbackName,
            @NonNull com.example.galaw.data.repo.SessionRepository.SessionStartCallback callback
    ) {
        sessionRepository.startOrResumeFromTemplate(userId, templateId, fallbackName, callback);
    }

    public LiveData<WorkoutTemplateEntity> observeTemplate(@NonNull String templateId) {
        return repository.observeTemplate(templateId, userId);
    }

    public LiveData<List<TemplateExerciseWithDetail>> observeExercises(@NonNull String templateId) {
        return repository.observeTemplateExercises(templateId, userId);
    }

    public LiveData<BreakdownSummary> observeBreakdown(@NonNull String templateId) {
        return Transformations.map(observeExercises(templateId), WorkoutDetailViewModel::computeBreakdown);
    }

    public void duplicateExercise(@NonNull String templateExerciseId) {
        repository.duplicateTemplateExercise(templateExerciseId, userId);
    }

    public void toggleGroupWithNext(@NonNull String templateExerciseId) {
        repository.toggleGroupWithNext(templateExerciseId, userId);
    }

    public void removeExercise(@NonNull String templateExerciseId, @NonNull String templateId) {
        repository.softDeleteTemplateExercise(templateExerciseId, templateId, userId);
    }

    public void saveReordered(@NonNull String templateId, @NonNull List<String> orderedIds) {
        repository.saveReorderedExercises(templateId, userId, orderedIds);
    }

    public void renameTemplate(@NonNull String templateId, @NonNull String newName) {
        if (!newName.trim().isEmpty()) {
            repository.renameTemplate(templateId, userId, newName);
        }
    }

    public void duplicateTemplate(@NonNull String templateId) {
        repository.duplicateTemplate(templateId, userId);
    }

    public void deleteTemplate(@NonNull String templateId) {
        repository.softDeleteTemplateCascade(templateId, userId);
    }

    public void updateScheduleMask(@NonNull String templateId, int daysMask) {
        repository.updateScheduleMask(templateId, userId, daysMask);
    }

    @NonNull
    public static BreakdownSummary computeBreakdown(List<TemplateExerciseWithDetail> list) {
        if (list == null || list.isEmpty()) {
            return new BreakdownSummary(0, 0, "0", 0, "No exercises added yet", Collections.emptyList());
        }
        int totalSets = 0;
        int minTotalReps = 0;
        int maxTotalReps = 0;
        Map<String, Integer> muscleSets = new LinkedHashMap<>();

        for (TemplateExerciseWithDetail row : list) {
            int sets = Math.max(0, row.item.targetSets);
            totalSets += sets;
            minTotalReps += sets * Math.max(0, row.item.repMin);
            maxTotalReps += sets * Math.max(row.item.repMin, row.item.repMax);

            for (String m : row.primaryMuscles) {
                String label = FormatUtils.formatMuscleName(m);
                muscleSets.put(label, muscleSets.getOrDefault(label, 0) + sets);
            }
            for (String m : row.secondaryMuscles) {
                String label = FormatUtils.formatMuscleName(m);
                if (!muscleSets.containsKey(label)) {
                    muscleSets.put(label, Math.max(1, sets / 2));
                }
            }
        }

        List<MuscleBreakdownItem> breakdown = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : muscleSets.entrySet()) {
            breakdown.add(new MuscleBreakdownItem(entry.getKey(), entry.getValue()));
        }
        breakdown.sort((a, b) -> Integer.compare(b.workingSets, a.workingSets));

        String repsLabel = minTotalReps == maxTotalReps
                ? String.valueOf(minTotalReps)
                : minTotalReps + "-" + maxTotalReps;

        StringBuilder summary = new StringBuilder();
        int previewCount = Math.min(3, breakdown.size());
        for (int i = 0; i < previewCount; i++) {
            if (i > 0) {
                summary.append(" • ");
            }
            summary.append(breakdown.get(i).muscleName);
        }
        if (breakdown.size() > 3) {
            summary.append(" +").append(breakdown.size() - 3).append(" more");
        }
        if (breakdown.isEmpty()) {
            summary.append("No target muscles");
        }

        return new BreakdownSummary(
                list.size(),
                totalSets,
                repsLabel,
                breakdown.size(),
                summary.toString(),
                breakdown
        );
    }
}
