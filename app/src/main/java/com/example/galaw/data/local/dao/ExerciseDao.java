package com.example.galaw.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import com.example.galaw.data.local.entity.ExerciseEntity;
import java.util.List;

@Dao
public interface ExerciseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(ExerciseEntity exercise);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<ExerciseEntity> exercises);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertIgnoreAll(List<ExerciseEntity> exercises);

    @Query("SELECT * FROM exercises WHERE is_deleted = 0 AND ((is_custom = 0 AND (user_id = 'system' OR user_id IS NULL)) OR user_id = :userId) ORDER BY name COLLATE NOCASE ASC")
    LiveData<List<ExerciseEntity>> observeAvailable(String userId);

    @Query("SELECT * FROM exercises WHERE is_deleted = 0 AND ((is_custom = 0 AND (user_id = 'system' OR user_id IS NULL)) OR user_id = :userId) ORDER BY name COLLATE NOCASE ASC")
    List<ExerciseEntity> getAvailableSync(String userId);

    @Query("SELECT * FROM exercises WHERE id = :exerciseId AND is_deleted = 0 AND ((is_custom = 0 AND (user_id = 'system' OR user_id IS NULL)) OR user_id = :userId) LIMIT 1")
    LiveData<ExerciseEntity> observeById(String exerciseId, String userId);

    @Query("SELECT * FROM exercises WHERE id = :exerciseId AND is_deleted = 0 AND ((is_custom = 0 AND (user_id = 'system' OR user_id IS NULL)) OR user_id = :userId) LIMIT 1")
    ExerciseEntity getByIdSync(String exerciseId, String userId);

    @Query("SELECT * FROM exercises WHERE id = :exerciseId AND user_id = :userId LIMIT 1")
    ExerciseEntity getRawForUserSync(String exerciseId, String userId);

    @Query("SELECT * FROM exercises WHERE is_deleted = 0 AND ((is_custom = 0 AND (user_id = 'system' OR user_id IS NULL)) OR user_id = :userId) AND category = :category AND id != :excludeId ORDER BY name COLLATE NOCASE ASC LIMIT :limit")
    LiveData<List<ExerciseEntity>> observeRelated(String userId, String category, String excludeId, int limit);

    @Query("UPDATE exercises SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE id = :exerciseId AND user_id = :userId AND is_custom = 1")
    int softDeleteCustom(String exerciseId, String userId, long nowMs);

    class ExerciseUsageStat {
        public String exerciseId;
        public int trackedCount;
        public long lastTrackedMs;
    }

    @Query("SELECT exercise_id AS exerciseId, COUNT(*) AS trackedCount, MAX(COALESCE(completed_at_ms, created_at_ms)) AS lastTrackedMs " +
            "FROM logged_sets " +
            "WHERE user_id = :userId AND is_deleted = 0 AND is_completed = 1 " +
            "GROUP BY exercise_id")
    LiveData<List<ExerciseUsageStat>> observeUsageStats(String userId);

    @Query("SELECT * FROM exercises WHERE dirty = 1 AND user_id = :userId AND is_custom = 1")
    List<ExerciseEntity> getDirtyForUser(String userId);

    @Query("UPDATE exercises SET dirty = 0 WHERE id IN (:ids) AND user_id = :userId")
    void markSynced(List<String> ids, String userId);
}
