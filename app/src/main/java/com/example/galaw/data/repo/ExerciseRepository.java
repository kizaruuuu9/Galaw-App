package com.example.galaw.data.repo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.dao.ExerciseDao;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.sync.SyncManager;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

public class ExerciseRepository {

    public interface ExerciseCreatedCallback {
        void onCreated(@NonNull ExerciseEntity entity);
    }

    private final ExerciseDao exerciseDao;
    private final ExecutorService executor;
    @Nullable
    private final Context appContext;

    public ExerciseRepository(@NonNull Context context) {
        this(context.getApplicationContext(), AppDatabase.getInstance(context));
    }

    public ExerciseRepository(@NonNull AppDatabase db) {
        this(null, db.exerciseDao(), AppDatabase.ioExecutor());
    }

    private ExerciseRepository(@Nullable Context appContext, @NonNull AppDatabase db) {
        this(appContext, db.exerciseDao(), AppDatabase.ioExecutor());
    }

    public ExerciseRepository(@NonNull ExerciseDao exerciseDao, @NonNull ExecutorService executor) {
        this(null, exerciseDao, executor);
    }

    private ExerciseRepository(
            @Nullable Context appContext,
            @NonNull ExerciseDao exerciseDao,
            @NonNull ExecutorService executor
    ) {
        this.appContext = appContext;
        this.exerciseDao = exerciseDao;
        this.executor = executor;
    }

    public LiveData<List<ExerciseEntity>> observeAvailable(@NonNull String userId) {
        return exerciseDao.observeAvailable(userId);
    }

    public LiveData<List<ExerciseDao.ExerciseUsageStat>> observeUsageStats(@NonNull String userId) {
        return exerciseDao.observeUsageStats(userId);
    }

    public LiveData<ExerciseEntity> observeById(@NonNull String exerciseId, @NonNull String userId) {
        return exerciseDao.observeById(exerciseId, userId);
    }

    public LiveData<List<ExerciseEntity>> observeRelated(
            @NonNull String userId,
            @NonNull String category,
            @NonNull String excludeId,
            int limit
    ) {
        return exerciseDao.observeRelated(userId, category, excludeId, limit);
    }

    public void createCustomExercise(
            @NonNull String userId,
            @NonNull String name,
            @NonNull String category,
            @Nullable String equipment,
            @Nullable String instructions,
            @NonNull List<String> primaryMuscles,
            @NonNull List<String> secondaryMuscles
    ) {
        createCustomExercise(
                userId, name, category, equipment, instructions, primaryMuscles, secondaryMuscles,
                null, null, null, false, false, false, null
        );
    }

    public void createCustomExercise(
            @NonNull String userId,
            @NonNull String name,
            @NonNull String category,
            @Nullable String equipment,
            @Nullable String instructions,
            @NonNull List<String> primaryMuscles,
            @NonNull List<String> secondaryMuscles,
            boolean isUnilateral
    ) {
        createCustomExercise(
                userId, name, category, equipment, instructions, primaryMuscles, secondaryMuscles,
                null, null, null, isUnilateral, false, false, null
        );
    }

    public void createCustomExercise(
            @NonNull String userId,
            @NonNull String name,
            @NonNull String category,
            @Nullable String equipment,
            @Nullable String instructions,
            @NonNull List<String> primaryMuscles,
            @NonNull List<String> secondaryMuscles,
            @Nullable String exerciseType,
            @Nullable String profile,
            @Nullable String position,
            boolean isUnilateral,
            boolean isAlternating,
            boolean trackBodyweight,
            @Nullable ExerciseCreatedCallback callback
    ) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            ExerciseEntity entity = new ExerciseEntity();
            entity.id = UUID.randomUUID().toString();
            entity.userId = userId;
            entity.name = name.trim();
            entity.category = category.trim();
            entity.equipment = equipment != null && !equipment.trim().isEmpty() ? equipment.trim() : null;
            entity.instructions = instructions;
            entity.primaryMuscles = primaryMuscles;
            entity.secondaryMuscles = secondaryMuscles;
            entity.exerciseType = exerciseType != null && !exerciseType.trim().isEmpty() ? exerciseType.trim() : "Regular";
            entity.profile = profile != null && !profile.trim().isEmpty() ? profile.trim() : null;
            entity.position = position != null && !position.trim().isEmpty() ? position.trim() : null;
            entity.isCustom = 1;
            entity.isUnilateral = isUnilateral ? 1 : 0;
            entity.isAlternating = isAlternating ? 1 : 0;
            entity.trackBodyweight = trackBodyweight ? 1 : 0;
            entity.createdAtMs = now;
            entity.updatedAtMs = now;
            entity.isDeleted = 0;
            entity.dirty = 1;
            exerciseDao.upsert(entity);
            if (appContext != null) {
                SyncManager.scheduleDebouncedSync(appContext);
            }
            if (callback != null) {
                new Handler(Looper.getMainLooper()).post(() -> callback.onCreated(entity));
            }
        });
    }

    public void updateCustomExercise(
            @NonNull String exerciseId,
            @NonNull String userId,
            @NonNull String name,
            @NonNull String category,
            @Nullable String equipment,
            @Nullable String instructions,
            @NonNull List<String> primaryMuscles,
            @NonNull List<String> secondaryMuscles,
            @Nullable String exerciseType,
            @Nullable String profile,
            @Nullable String position,
            boolean isUnilateral,
            boolean isAlternating,
            boolean trackBodyweight,
            @Nullable ExerciseCreatedCallback callback
    ) {
        executor.execute(() -> {
            ExerciseEntity existing = exerciseDao.getByIdSync(exerciseId, userId);
            if (existing == null || existing.isCustom != 1 || !userId.equals(existing.userId)) {
                return;
            }
            long now = System.currentTimeMillis();
            existing.name = name.trim();
            existing.category = category.trim();
            existing.equipment = equipment != null && !equipment.trim().isEmpty() ? equipment.trim() : null;
            existing.instructions = instructions;
            existing.primaryMuscles = primaryMuscles;
            existing.secondaryMuscles = secondaryMuscles;
            existing.exerciseType = exerciseType != null && !exerciseType.trim().isEmpty() ? exerciseType.trim() : "Regular";
            existing.profile = profile != null && !profile.trim().isEmpty() ? profile.trim() : null;
            existing.position = position != null && !position.trim().isEmpty() ? position.trim() : null;
            existing.isUnilateral = isUnilateral ? 1 : 0;
            existing.isAlternating = isAlternating ? 1 : 0;
            existing.trackBodyweight = trackBodyweight ? 1 : 0;
            existing.updatedAtMs = now;
            existing.dirty = 1;
            exerciseDao.upsert(existing);
            if (appContext != null) {
                SyncManager.scheduleDebouncedSync(appContext);
            }
            if (callback != null) {
                new Handler(Looper.getMainLooper()).post(() -> callback.onCreated(existing));
            }
        });
    }

    public void softDeleteCustomExercise(@NonNull String exerciseId, @NonNull String userId) {
        executor.execute(() -> {
            exerciseDao.softDeleteCustom(exerciseId, userId, System.currentTimeMillis());
            if (appContext != null) {
                SyncManager.scheduleDebouncedSync(appContext);
            }
        });
    }
}
