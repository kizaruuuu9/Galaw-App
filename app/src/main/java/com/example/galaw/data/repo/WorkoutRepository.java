package com.example.galaw.data.repo;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.dao.WorkoutDao;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.TemplateExerciseWithDetail;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import com.example.galaw.sync.SyncManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

public class WorkoutRepository {

    public interface TemplateCreatedCallback {
        void onCreated(@NonNull String templateId);
    }

    private final AppDatabase db;
    private final WorkoutDao workoutDao;
    private final ExecutorService executor;
    @Nullable
    private final Context appContext;

    public WorkoutRepository(@NonNull Context context) {
        this(context.getApplicationContext(), AppDatabase.getInstance(context));
    }

    public WorkoutRepository(@NonNull AppDatabase db) {
        this(null, db, db.workoutDao(), AppDatabase.ioExecutor());
    }

    private WorkoutRepository(@Nullable Context appContext, @NonNull AppDatabase db) {
        this(appContext, db, db.workoutDao(), AppDatabase.ioExecutor());
    }

    public WorkoutRepository(
            @NonNull AppDatabase db,
            @NonNull WorkoutDao workoutDao,
            @NonNull ExecutorService executor
    ) {
        this(null, db, workoutDao, executor);
    }

    private WorkoutRepository(
            @Nullable Context appContext,
            @NonNull AppDatabase db,
            @NonNull WorkoutDao workoutDao,
            @NonNull ExecutorService executor
    ) {
        this.appContext = appContext;
        this.db = db;
        this.workoutDao = workoutDao;
        this.executor = executor;
    }

    public LiveData<List<WorkoutFolderEntity>> observeFolders(@NonNull String userId) {
        return workoutDao.observeFolders(userId);
    }

    public LiveData<List<WorkoutTemplateSummary>> observeTemplateSummaries(@NonNull String userId) {
        return workoutDao.observeTemplateSummaries(userId);
    }

    public LiveData<WorkoutTemplateEntity> observeTemplate(@NonNull String templateId, @NonNull String userId) {
        return workoutDao.observeTemplate(templateId, userId);
    }

    public LiveData<List<TemplateExerciseWithDetail>> observeTemplateExercises(
            @NonNull String templateId,
            @NonNull String userId
    ) {
        return workoutDao.observeTemplateExercises(templateId, userId);
    }

    public LiveData<TemplateExerciseEntity> observeTemplateExercise(
            @NonNull String templateExerciseId,
            @NonNull String userId
    ) {
        return workoutDao.observeTemplateExercise(templateExerciseId, userId);
    }

    public void createFolder(@NonNull String userId, @NonNull String name) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            List<WorkoutFolderEntity> existing = workoutDao.getFoldersSync(userId);
            WorkoutFolderEntity folder = new WorkoutFolderEntity();
            folder.id = UUID.randomUUID().toString();
            folder.userId = userId;
            folder.name = name.trim();
            folder.sortOrder = existing.size();
            folder.isExpanded = 1;
            folder.createdAtMs = now;
            folder.updatedAtMs = now;
            folder.isDeleted = 0;
            folder.dirty = 1;
            workoutDao.upsertFolder(folder);
            scheduleSyncIfAvailable();
        });
    }

    public void renameFolder(@NonNull String folderId, @NonNull String userId, @NonNull String newName) {
        executor.execute(() -> {
            WorkoutFolderEntity folder = workoutDao.getFolderSync(folderId, userId);
            if (folder != null) {
                folder.name = newName.trim();
                folder.updatedAtMs = System.currentTimeMillis();
                folder.dirty = 1;
                workoutDao.upsertFolder(folder);
                scheduleSyncIfAvailable();
            }
        });
    }

    public void setFolderExpanded(@NonNull String folderId, @NonNull String userId, boolean expanded) {
        executor.execute(() -> {
            workoutDao.setFolderExpanded(
                    folderId, userId, expanded ? 1 : 0, System.currentTimeMillis()
            );
            scheduleSyncIfAvailable();
        });
    }

    public void createTemplate(
            @NonNull String userId,
            @Nullable String folderId,
            @NonNull String name,
            @Nullable String splitTag
    ) {
        createTemplateWithExercises(userId, folderId, name, splitTag, java.util.Collections.emptyList(), null);
    }

    public void createTemplateWithExercises(
            @NonNull String userId,
            @Nullable String folderId,
            @NonNull String name,
            @Nullable String splitTag,
            @NonNull List<String> exerciseIds,
            @Nullable TemplateCreatedCallback callback
    ) {
        executor.execute(() -> {
            String templateId = UUID.randomUUID().toString();
            db.runInTransaction(() -> {
                long now = System.currentTimeMillis();
                WorkoutTemplateEntity template = new WorkoutTemplateEntity();
                template.id = templateId;
                template.userId = userId;
                template.folderId = folderId;
                template.name = name.trim();
                template.splitTag = splitTag;
                template.isEdited = 0;
                template.scheduledDaysMask = 0;
                template.sortOrder = 0;
                template.createdAtMs = now;
                template.updatedAtMs = now;
                template.isDeleted = 0;
                template.dirty = 1;
                workoutDao.upsertTemplate(template);

                if (!exerciseIds.isEmpty()) {
                    List<TemplateExerciseEntity> entities = new ArrayList<>(exerciseIds.size());
                    for (int i = 0; i < exerciseIds.size(); i++) {
                        String exId = exerciseIds.get(i);
                        ExerciseEntity ex = db.exerciseDao().getByIdSync(exId, userId);
                        TemplateExerciseEntity item = new TemplateExerciseEntity();
                        item.id = UUID.randomUUID().toString();
                        item.userId = userId;
                        item.templateId = templateId;
                        item.exerciseId = exId;
                        item.supersetGroup = i + 1;
                        item.supersetIndex = 0;
                        item.sortOrder = i;
                        item.targetSets = 3;
                        item.repMin = 8;
                        item.repMax = 12;
                        item.restSeconds = 120;
                        item.isUnilateral = ex != null ? ex.isUnilateral : 0;
                        item.createdAtMs = now;
                        item.updatedAtMs = now;
                        item.isDeleted = 0;
                        item.dirty = 1;
                        entities.add(item);
                    }
                    workoutDao.upsertTemplateExercises(entities);
                }
            });
            scheduleSyncIfAvailable();
            if (callback != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onCreated(templateId));
            }
        });
    }

    public void createFolderAndAddWorkout(
            @NonNull String userId,
            @NonNull String folderName,
            @NonNull List<String> exerciseIds,
            @Nullable TemplateCreatedCallback callback
    ) {
        String trimmedFolder = folderName.trim();
        if (trimmedFolder.isEmpty() || exerciseIds.isEmpty()) {
            return;
        }
        executor.execute(() -> {
            String templateId = UUID.randomUUID().toString();
            db.runInTransaction(() -> {
                long now = System.currentTimeMillis();
                List<WorkoutFolderEntity> existing = workoutDao.getFoldersSync(userId);
                WorkoutFolderEntity folder = new WorkoutFolderEntity();
                folder.id = UUID.randomUUID().toString();
                folder.userId = userId;
                folder.name = trimmedFolder;
                folder.sortOrder = existing.size();
                folder.isExpanded = 1;
                folder.createdAtMs = now;
                folder.updatedAtMs = now;
                folder.isDeleted = 0;
                folder.dirty = 1;
                workoutDao.upsertFolder(folder);

                WorkoutTemplateEntity template = new WorkoutTemplateEntity();
                template.id = templateId;
                template.userId = userId;
                template.folderId = folder.id;
                template.name = trimmedFolder;
                template.splitTag = null;
                template.isEdited = 0;
                template.scheduledDaysMask = 0;
                template.sortOrder = 0;
                template.createdAtMs = now;
                template.updatedAtMs = now;
                template.isDeleted = 0;
                template.dirty = 1;
                workoutDao.upsertTemplate(template);

                List<TemplateExerciseEntity> entities = new ArrayList<>(exerciseIds.size());
                for (int i = 0; i < exerciseIds.size(); i++) {
                    String exId = exerciseIds.get(i);
                    ExerciseEntity ex = db.exerciseDao().getByIdSync(exId, userId);
                    TemplateExerciseEntity item = new TemplateExerciseEntity();
                    item.id = UUID.randomUUID().toString();
                    item.userId = userId;
                    item.templateId = templateId;
                    item.exerciseId = exId;
                    item.supersetGroup = i + 1;
                    item.supersetIndex = 0;
                    item.sortOrder = i;
                    item.targetSets = 3;
                    item.repMin = 8;
                    item.repMax = 12;
                    item.restSeconds = 120;
                    item.isUnilateral = ex != null ? ex.isUnilateral : 0;
                    item.createdAtMs = now;
                    item.updatedAtMs = now;
                    item.isDeleted = 0;
                    item.dirty = 1;
                    entities.add(item);
                }
                workoutDao.upsertTemplateExercises(entities);
            });
            scheduleSyncIfAvailable();
            if (callback != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onCreated(templateId));
            }
        });
    }

    public void addWorkoutToFolder(
            @NonNull String userId,
            @NonNull String folderId,
            @NonNull String folderName,
            @NonNull List<String> exerciseIds,
            @Nullable TemplateCreatedCallback callback
    ) {
        if (exerciseIds.isEmpty()) {
            return;
        }
        executor.execute(() -> {
            String templateId = UUID.randomUUID().toString();
            db.runInTransaction(() -> {
                long now = System.currentTimeMillis();
                int existingCount = workoutDao.countTemplatesInFolderSync(folderId, userId);
                String baseName = folderName.trim().isEmpty() ? "Workout" : folderName.trim();
                String autoName = existingCount == 0 ? baseName : baseName + " #" + (existingCount + 1);

                workoutDao.setFolderExpanded(folderId, userId, 1, now);

                WorkoutTemplateEntity template = new WorkoutTemplateEntity();
                template.id = templateId;
                template.userId = userId;
                template.folderId = folderId;
                template.name = autoName;
                template.splitTag = null;
                template.isEdited = 0;
                template.scheduledDaysMask = 0;
                template.sortOrder = existingCount;
                template.createdAtMs = now;
                template.updatedAtMs = now;
                template.isDeleted = 0;
                template.dirty = 1;
                workoutDao.upsertTemplate(template);

                List<TemplateExerciseEntity> entities = new ArrayList<>(exerciseIds.size());
                for (int i = 0; i < exerciseIds.size(); i++) {
                    String exId = exerciseIds.get(i);
                    ExerciseEntity ex = db.exerciseDao().getByIdSync(exId, userId);
                    TemplateExerciseEntity item = new TemplateExerciseEntity();
                    item.id = UUID.randomUUID().toString();
                    item.userId = userId;
                    item.templateId = templateId;
                    item.exerciseId = exId;
                    item.supersetGroup = i + 1;
                    item.supersetIndex = 0;
                    item.sortOrder = i;
                    item.targetSets = 3;
                    item.repMin = 8;
                    item.repMax = 12;
                    item.restSeconds = 120;
                    item.isUnilateral = ex != null ? ex.isUnilateral : 0;
                    item.createdAtMs = now;
                    item.updatedAtMs = now;
                    item.isDeleted = 0;
                    item.dirty = 1;
                    entities.add(item);
                }
                workoutDao.upsertTemplateExercises(entities);
            });
            scheduleSyncIfAvailable();
            if (callback != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onCreated(templateId));
            }
        });
    }

    public void renameTemplate(@NonNull String templateId, @NonNull String userId, @NonNull String newName) {
        executor.execute(() -> {
            WorkoutTemplateEntity template = workoutDao.getTemplateSync(templateId, userId);
            if (template != null) {
                template.name = newName.trim();
                template.isEdited = 1;
                template.updatedAtMs = System.currentTimeMillis();
                template.dirty = 1;
                workoutDao.upsertTemplate(template);
                scheduleSyncIfAvailable();
            }
        });
    }

    public void updateScheduleMask(@NonNull String templateId, @NonNull String userId, int daysMask) {
        executor.execute(() -> {
            WorkoutTemplateEntity template = workoutDao.getTemplateSync(templateId, userId);
            if (template != null) {
                template.scheduledDaysMask = daysMask;
                template.updatedAtMs = System.currentTimeMillis();
                template.dirty = 1;
                workoutDao.upsertTemplate(template);
                scheduleSyncIfAvailable();
            }
        });
    }

    public void duplicateTemplate(@NonNull String templateId, @NonNull String userId) {
        executor.execute(() -> {
            db.runInTransaction(() -> {
                WorkoutTemplateEntity src = workoutDao.getTemplateSync(templateId, userId);
                if (src == null) {
                    return;
                }
                long now = System.currentTimeMillis();
                WorkoutTemplateEntity copy = new WorkoutTemplateEntity();
                copy.id = UUID.randomUUID().toString();
                copy.userId = userId;
                copy.folderId = src.folderId;
                copy.name = src.name + " (Copy)";
                copy.splitTag = src.splitTag;
                copy.isEdited = 0;
                copy.scheduledDaysMask = src.scheduledDaysMask;
                copy.sortOrder = src.sortOrder + 1;
                copy.createdAtMs = now;
                copy.updatedAtMs = now;
                copy.isDeleted = 0;
                copy.dirty = 1;
                workoutDao.upsertTemplate(copy);

                List<TemplateExerciseEntity> items = workoutDao.getTemplateExercisesSync(templateId, userId);
                List<TemplateExerciseEntity> copiedItems = new ArrayList<>();
                for (TemplateExerciseEntity item : items) {
                    TemplateExerciseEntity te = cloneExercise(item, copy.id, item.sortOrder,
                            item.supersetGroup, item.supersetIndex, now);
                    copiedItems.add(te);
                }
                if (!copiedItems.isEmpty()) {
                    workoutDao.upsertTemplateExercises(copiedItems);
                }
            });
            scheduleSyncIfAvailable();
        });
    }

    public void addExerciseToTemplate(
            @NonNull String userId,
            @NonNull String templateId,
            @NonNull String exerciseId
    ) {
        addExercisesToTemplate(userId, templateId, java.util.Collections.singletonList(exerciseId));
    }

    public void addExercisesToTemplate(
            @NonNull String userId,
            @NonNull String templateId,
            @NonNull List<String> exerciseIds
    ) {
        if (exerciseIds.isEmpty()) {
            return;
        }
        executor.execute(() -> db.runInTransaction(() -> {
            long now = System.currentTimeMillis();
            List<TemplateExerciseEntity> current = workoutDao.getTemplateExercisesSync(templateId, userId);
            int maxGroup = 0;
            for (TemplateExerciseEntity item : current) {
                if (item.supersetGroup > maxGroup) {
                    maxGroup = item.supersetGroup;
                }
            }
            List<TemplateExerciseEntity> toInsert = new ArrayList<>(exerciseIds.size());
            for (int i = 0; i < exerciseIds.size(); i++) {
                String exerciseId = exerciseIds.get(i);
                ExerciseEntity ex = db.exerciseDao().getByIdSync(exerciseId, userId);
                TemplateExerciseEntity entity = new TemplateExerciseEntity();
                entity.id = UUID.randomUUID().toString();
                entity.userId = userId;
                entity.templateId = templateId;
                entity.exerciseId = exerciseId;
                entity.supersetGroup = maxGroup + 1 + i;
                entity.supersetIndex = 0;
                entity.sortOrder = current.size() + i;
                entity.targetSets = 3;
                entity.repMin = 8;
                entity.repMax = 12;
                entity.restSeconds = 120;
                entity.isUnilateral = ex != null ? ex.isUnilateral : 0;
                entity.createdAtMs = now;
                entity.updatedAtMs = now;
                entity.isDeleted = 0;
                entity.dirty = 1;
                toInsert.add(entity);
            }
            workoutDao.upsertTemplateExercises(toInsert);
            markTemplateEdited(templateId, userId, now);
        }));
    }

    public void replaceTemplateExercise(
            @NonNull String templateExerciseId,
            @NonNull String userId,
            @NonNull String newExerciseId
    ) {
        executor.execute(() -> db.runInTransaction(() -> {
            TemplateExerciseEntity current = workoutDao.getTemplateExerciseSync(templateExerciseId, userId);
            if (current == null) {
                return;
            }
            ExerciseEntity ex = db.exerciseDao().getByIdSync(newExerciseId, userId);
            long now = System.currentTimeMillis();
            current.exerciseId = newExerciseId;
            current.isUnilateral = ex != null ? ex.isUnilateral : 0;
            current.updatedAtMs = now;
            current.dirty = 1;
            workoutDao.upsertTemplateExercise(current);
            markTemplateEdited(current.templateId, userId, now);
        }));
    }

    public void duplicateTemplateExercise(@NonNull String templateExerciseId, @NonNull String userId) {
        executor.execute(() -> db.runInTransaction(() -> {
            TemplateExerciseEntity target = workoutDao.getTemplateExerciseSync(templateExerciseId, userId);
            if (target == null) {
                return;
            }
            long now = System.currentTimeMillis();
            List<TemplateExerciseEntity> all = workoutDao.getTemplateExercisesSync(target.templateId, userId);
            List<TemplateExerciseEntity> rebuilt = new ArrayList<>();
            boolean inserted = false;
            int sort = 0;
            int groupOffset = 0;
            for (TemplateExerciseEntity item : all) {
                item.sortOrder = sort++;
                item.supersetGroup += groupOffset;
                item.updatedAtMs = now;
                item.dirty = 1;
                rebuilt.add(item);
                if (item.id.equals(templateExerciseId) && !inserted) {
                    groupOffset = 1;
                    TemplateExerciseEntity copy = cloneExercise(
                            item,
                            item.templateId,
                            sort++,
                            item.supersetGroup + 1,
                            0,
                            now
                    );
                    rebuilt.add(copy);
                    inserted = true;
                }
            }
            workoutDao.upsertTemplateExercises(rebuilt);
            markTemplateEdited(target.templateId, userId, now);
        }));
    }

    public void toggleGroupWithNext(@NonNull String templateExerciseId, @NonNull String userId) {
        executor.execute(() -> db.runInTransaction(() -> {
            TemplateExerciseEntity target = workoutDao.getTemplateExerciseSync(templateExerciseId, userId);
            if (target == null) {
                return;
            }
            List<TemplateExerciseEntity> all = workoutDao.getTemplateExercisesSync(target.templateId, userId);
            int idx = -1;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).id.equals(templateExerciseId)) {
                    idx = i;
                    break;
                }
            }
            if (idx < 0 || idx >= all.size() - 1) {
                return;
            }
            long now = System.currentTimeMillis();
            TemplateExerciseEntity current = all.get(idx);
            TemplateExerciseEntity next = all.get(idx + 1);
            if (current.supersetGroup == next.supersetGroup) {
                // Split next and everything after it to a new group
                for (int i = idx + 1; i < all.size(); i++) {
                    all.get(i).supersetGroup += 1;
                }
            } else {
                // Merge next into current's group
                int oldNextGroup = next.supersetGroup;
                for (int i = idx + 1; i < all.size(); i++) {
                    if (all.get(i).supersetGroup == oldNextGroup) {
                        all.get(i).supersetGroup = current.supersetGroup;
                    } else {
                        all.get(i).supersetGroup -= 1;
                    }
                }
            }
            renumberGroupsAndIndices(all, now);
            workoutDao.upsertTemplateExercises(all);
            markTemplateEdited(target.templateId, userId, now);
        }));
    }

    public void saveReorderedExercises(
            @NonNull String templateId,
            @NonNull String userId,
            @NonNull List<String> orderedIds
    ) {
        executor.execute(() -> db.runInTransaction(() -> {
            List<TemplateExerciseEntity> existing = workoutDao.getTemplateExercisesSync(templateId, userId);
            if (existing.isEmpty()) {
                return;
            }
            long now = System.currentTimeMillis();
            List<TemplateExerciseEntity> reordered = new ArrayList<>();
            for (String id : orderedIds) {
                for (TemplateExerciseEntity item : existing) {
                    if (item.id.equals(id)) {
                        reordered.add(item);
                        break;
                    }
                }
            }
            for (int i = 0; i < reordered.size(); i++) {
                TemplateExerciseEntity item = reordered.get(i);
                item.sortOrder = i;
                item.supersetGroup = i + 1;
                item.supersetIndex = 0;
                item.updatedAtMs = now;
                item.dirty = 1;
            }
            workoutDao.upsertTemplateExercises(reordered);
            markTemplateEdited(templateId, userId, now);
        }));
    }

    public void updateTemplateExercise(@NonNull TemplateExerciseEntity updated) {
        executor.execute(() -> db.runInTransaction(() -> {
            long now = System.currentTimeMillis();
            updated.updatedAtMs = now;
            updated.dirty = 1;
            workoutDao.upsertTemplateExercise(updated);
            markTemplateEdited(updated.templateId, updated.userId, now);
        }));
    }

    public void softDeleteTemplateExercise(
            @NonNull String templateExerciseId,
            @NonNull String templateId,
            @NonNull String userId
    ) {
        executor.execute(() -> db.runInTransaction(() -> {
            long now = System.currentTimeMillis();
            workoutDao.softDeleteTemplateExercise(templateExerciseId, userId, now);
            List<TemplateExerciseEntity> remaining = workoutDao.getTemplateExercisesSync(templateId, userId);
            renumberGroupsAndIndices(remaining, now);
            if (!remaining.isEmpty()) {
                workoutDao.upsertTemplateExercises(remaining);
            }
            markTemplateEdited(templateId, userId, now);
        }));
    }

    public void softDeleteTemplateCascade(@NonNull String templateId, @NonNull String userId) {
        executor.execute(() -> {
            workoutDao.softDeleteTemplateCascade(
                    templateId, userId, System.currentTimeMillis()
            );
            scheduleSyncIfAvailable();
        });
    }

    public void softDeleteFolderCascade(@NonNull String folderId, @NonNull String userId) {
        executor.execute(() -> {
            workoutDao.softDeleteFolderCascade(
                    folderId, userId, System.currentTimeMillis()
            );
            scheduleSyncIfAvailable();
        });
    }

    private void markTemplateEdited(String templateId, String userId, long now) {
        WorkoutTemplateEntity template = workoutDao.getTemplateSync(templateId, userId);
        if (template != null) {
            template.isEdited = 1;
            template.updatedAtMs = now;
            template.dirty = 1;
            workoutDao.upsertTemplate(template);
        }
        scheduleSyncIfAvailable();
    }

    private void scheduleSyncIfAvailable() {
        if (appContext != null) {
            SyncManager.scheduleDebouncedSync(appContext);
        }
    }

    private static void renumberGroupsAndIndices(List<TemplateExerciseEntity> items, long now) {
        int currentGroup = 0;
        int lastSourceGroup = Integer.MIN_VALUE;
        int indexInGroup = 0;
        for (int i = 0; i < items.size(); i++) {
            TemplateExerciseEntity item = items.get(i);
            if (item.supersetGroup != lastSourceGroup) {
                currentGroup++;
                lastSourceGroup = item.supersetGroup;
                indexInGroup = 0;
            }
            item.supersetGroup = currentGroup;
            item.supersetIndex = indexInGroup++;
            item.sortOrder = i;
            item.updatedAtMs = now;
            item.dirty = 1;
        }
    }

    private static TemplateExerciseEntity cloneExercise(
            TemplateExerciseEntity src,
            String targetTemplateId,
            int sortOrder,
            int supersetGroup,
            int supersetIndex,
            long now
    ) {
        TemplateExerciseEntity copy = new TemplateExerciseEntity();
        copy.id = UUID.randomUUID().toString();
        copy.userId = src.userId;
        copy.templateId = targetTemplateId;
        copy.exerciseId = src.exerciseId;
        copy.supersetGroup = supersetGroup;
        copy.supersetIndex = supersetIndex;
        copy.sortOrder = sortOrder;
        copy.targetSets = src.targetSets;
        copy.repMin = src.repMin;
        copy.repMax = src.repMax;
        copy.targetRir = src.targetRir;
        copy.restSeconds = src.restSeconds;
        copy.tempo = src.tempo;
        copy.alternativeExerciseIds = new ArrayList<>(src.alternativeExerciseIds);
        copy.notes = src.notes;
        copy.isUnilateral = src.isUnilateral;
        copy.createdAtMs = now;
        copy.updatedAtMs = now;
        copy.isDeleted = 0;
        copy.dirty = 1;
        return copy;
    }
}
