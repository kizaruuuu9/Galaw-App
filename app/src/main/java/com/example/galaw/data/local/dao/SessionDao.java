package com.example.galaw.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import java.util.List;

@Dao
public interface SessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertSession(WorkoutSessionEntity session);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertSet(LoggedSetEntity set);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertSets(List<LoggedSetEntity> sets);

    @Query("SELECT * FROM workout_sessions WHERE user_id = :userId AND is_deleted = 0 ORDER BY started_at_ms DESC")
    LiveData<List<WorkoutSessionEntity>> observeSessions(String userId);

    @Query("SELECT * FROM workout_sessions WHERE user_id = :userId AND is_deleted = 0 AND ended_at_ms IS NOT NULL ORDER BY started_at_ms DESC")
    LiveData<List<WorkoutSessionEntity>> observeCompletedSessions(String userId);

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId AND user_id = :userId AND is_deleted = 0 LIMIT 1")
    LiveData<WorkoutSessionEntity> observeSession(String sessionId, String userId);

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId AND user_id = :userId LIMIT 1")
    WorkoutSessionEntity getRawSessionSync(String sessionId, String userId);

    @Query("SELECT * FROM workout_sessions WHERE user_id = :userId AND is_deleted = 0 AND ended_at_ms IS NULL ORDER BY started_at_ms DESC LIMIT 1")
    LiveData<WorkoutSessionEntity> observeActiveSession(String userId);

    @Query("SELECT * FROM workout_sessions WHERE user_id = :userId AND is_deleted = 0 AND ended_at_ms IS NULL ORDER BY started_at_ms DESC LIMIT 1")
    WorkoutSessionEntity getActiveSessionSync(String userId);

    @Query("SELECT * FROM workout_sessions WHERE user_id = :userId AND is_deleted = 0 AND ended_at_ms IS NULL ORDER BY started_at_ms DESC")
    List<WorkoutSessionEntity> getActiveSessionsSync(String userId);

    @Query("SELECT * FROM workout_sessions WHERE user_id = :userId AND template_id = :templateId AND is_deleted = 0 AND ended_at_ms IS NULL ORDER BY started_at_ms DESC LIMIT 1")
    WorkoutSessionEntity getActiveSessionForTemplateSync(String userId, String templateId);

    @Query("SELECT * FROM logged_sets WHERE session_id = :sessionId AND user_id = :userId AND is_deleted = 0 ORDER BY exercise_id ASC, set_index ASC")
    LiveData<List<LoggedSetEntity>> observeSetsForSession(String sessionId, String userId);

    @Query("SELECT ls.*, e.name AS exercise_name, e.category AS exercise_category, " +
            "e.primary_muscles_json AS primary_muscles_json, ws.started_at_ms AS session_started_at_ms " +
            "FROM logged_sets ls " +
            "INNER JOIN exercises e ON e.id = ls.exercise_id " +
            "INNER JOIN workout_sessions ws ON ws.id = ls.session_id " +
            "WHERE ls.session_id = :sessionId AND ls.user_id = :userId AND ws.user_id = :userId AND ls.is_deleted = 0 " +
            "AND ((e.is_custom = 0 AND (e.user_id = 'system' OR e.user_id IS NULL)) OR e.user_id = :userId) " +
            "ORDER BY ls.created_at_ms ASC, ls.set_index ASC")
    LiveData<List<LoggedSetWithExercise>> observeSessionSetsWithExercise(String sessionId, String userId);

    @Query("SELECT ls.*, e.name AS exercise_name, e.category AS exercise_category, " +
            "e.primary_muscles_json AS primary_muscles_json, ws.started_at_ms AS session_started_at_ms " +
            "FROM logged_sets ls " +
            "INNER JOIN exercises e ON e.id = ls.exercise_id " +
            "INNER JOIN workout_sessions ws ON ws.id = ls.session_id " +
            "WHERE ls.user_id = :userId AND ws.user_id = :userId AND ls.is_deleted = 0 AND ls.is_completed = 1 AND ws.is_deleted = 0 " +
            "AND ((e.is_custom = 0 AND (e.user_id = 'system' OR e.user_id IS NULL)) OR e.user_id = :userId) " +
            "ORDER BY ws.started_at_ms ASC, ls.set_index ASC")
    LiveData<List<LoggedSetWithExercise>> observeAllCompletedSetsWithExercise(String userId);

    @Query("SELECT * FROM workout_sessions WHERE user_id = :userId AND is_deleted = 0 AND ended_at_ms IS NOT NULL ORDER BY started_at_ms DESC LIMIT 20")
    List<WorkoutSessionEntity> getCompletedSessionsSync(String userId);

    @Query("SELECT ls.*, e.name AS exercise_name, e.category AS exercise_category, " +
            "e.primary_muscles_json AS primary_muscles_json, ws.started_at_ms AS session_started_at_ms " +
            "FROM logged_sets ls " +
            "INNER JOIN exercises e ON e.id = ls.exercise_id " +
            "INNER JOIN workout_sessions ws ON ws.id = ls.session_id " +
            "WHERE ls.user_id = :userId AND ws.user_id = :userId AND ls.is_deleted = 0 AND ls.is_completed = 1 AND ws.is_deleted = 0 " +
            "AND ((e.is_custom = 0 AND (e.user_id = 'system' OR e.user_id IS NULL)) OR e.user_id = :userId) " +
            "ORDER BY ws.started_at_ms DESC, ls.set_index ASC LIMIT 80")
    List<LoggedSetWithExercise> getRecentCompletedSetsWithExerciseSync(String userId);

    @Query("SELECT * FROM logged_sets WHERE session_id = :sessionId AND user_id = :userId AND is_deleted = 0 ORDER BY exercise_id ASC, set_index ASC")
    List<LoggedSetEntity> getSetsForSessionSync(String sessionId, String userId);

    @Query("SELECT * FROM logged_sets WHERE id = :setId AND user_id = :userId LIMIT 1")
    LoggedSetEntity getRawSetSync(String setId, String userId);

    @Query("SELECT * FROM logged_sets WHERE exercise_id = :exerciseId AND user_id = :userId AND is_deleted = 0 AND is_completed = 1 ORDER BY completed_at_ms DESC, created_at_ms DESC")
    LiveData<List<LoggedSetEntity>> observeCompletedSetsForExercise(String exerciseId, String userId);

    @Query("SELECT ls.* FROM logged_sets ls " +
            "WHERE ls.user_id = :userId AND ls.is_deleted = 0 AND ls.is_completed = 1 " +
            "AND ls.session_id = (" +
            "  SELECT ws.id FROM workout_sessions ws " +
            "  WHERE ws.user_id = :userId AND ws.template_id = :templateId " +
            "  AND ws.id != :currentSessionId AND ws.ended_at_ms IS NOT NULL " +
            "  AND ws.started_at_ms < :currentStartedAtMs AND ws.is_deleted = 0 " +
            "  ORDER BY ws.ended_at_ms DESC, ws.started_at_ms DESC LIMIT 1" +
            ")")
    LiveData<List<LoggedSetEntity>> observePreviousTemplateSetsBefore(
            String userId,
            String templateId,
            String currentSessionId,
            long currentStartedAtMs
    );

    @Query("SELECT ls.* FROM logged_sets ls " +
            "WHERE ls.user_id = :userId AND ls.is_deleted = 0 AND ls.is_completed = 1 " +
            "AND ls.session_id = (" +
            "  SELECT ws.id FROM workout_sessions ws " +
            "  WHERE ws.user_id = :userId AND ws.template_id = :templateId " +
            "  AND ws.id != :currentSessionId AND ws.ended_at_ms IS NOT NULL AND ws.is_deleted = 0 " +
            "  ORDER BY ws.started_at_ms DESC LIMIT 1" +
            ")")
    LiveData<List<LoggedSetEntity>> observePreviousTemplateSets(
            String userId,
            String templateId,
            String currentSessionId
    );

    @Query("UPDATE logged_sets SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE id = :setId AND user_id = :userId")
    int softDeleteSet(String setId, String userId, long nowMs);

    @Query("UPDATE logged_sets SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE session_id = :sessionId AND user_id = :userId AND is_deleted = 0")
    int softDeleteSetsBySession(String sessionId, String userId, long nowMs);

    @Query("UPDATE workout_sessions SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE id = :sessionId AND user_id = :userId")
    int softDeleteSessionOnly(String sessionId, String userId, long nowMs);

    @Transaction
    default void softDeleteSessionCascade(String sessionId, String userId, long nowMs) {
        softDeleteSetsBySession(sessionId, userId, nowMs);
        softDeleteSessionOnly(sessionId, userId, nowMs);
    }

    @Query("DELETE FROM logged_sets WHERE id = :setId AND user_id = :userId")
    int hardDeleteSetById(String setId, String userId);

    @Query("DELETE FROM logged_sets WHERE session_id = :sessionId AND user_id = :userId")
    int hardDeleteSetsBySession(String sessionId, String userId);

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId AND user_id = :userId")
    int hardDeleteSessionOnly(String sessionId, String userId);

    @Query("DELETE FROM logged_sets WHERE user_id = :userId AND is_deleted = 1")
    int purgeSoftDeletedSets(String userId);

    @Query("DELETE FROM workout_sessions WHERE user_id = :userId AND is_deleted = 1")
    int purgeSoftDeletedSessions(String userId);

    @Transaction
    default void hardDeleteSessionCascade(String sessionId, String userId) {
        hardDeleteSetsBySession(sessionId, userId);
        hardDeleteSessionOnly(sessionId, userId);
    }

    @Query("UPDATE logged_sets SET is_completed = 0, completed_at_ms = NULL, dirty = 1, updated_at_ms = :nowMs WHERE session_id = :sessionId AND user_id = :userId AND is_deleted = 0")
    int resetSetsCompletionBySession(String sessionId, String userId, long nowMs);

    @Query("UPDATE workout_sessions SET started_at_ms = :nowMs, dirty = 1, updated_at_ms = :nowMs WHERE id = :sessionId AND user_id = :userId AND is_deleted = 0")
    int resetSessionStartedAt(String sessionId, String userId, long nowMs);

    @Transaction
    default void resetSessionCascade(String sessionId, String userId, long nowMs) {
        resetSetsCompletionBySession(sessionId, userId, nowMs);
        resetSessionStartedAt(sessionId, userId, nowMs);
    }

    @Query("SELECT * FROM workout_sessions WHERE dirty = 1 AND user_id = :userId")
    List<WorkoutSessionEntity> getDirtySessions(String userId);

    @Query("SELECT * FROM logged_sets WHERE dirty = 1 AND user_id = :userId")
    List<LoggedSetEntity> getDirtySets(String userId);

    @Query("UPDATE workout_sessions SET dirty = 0 WHERE id IN (:ids) AND user_id = :userId")
    void markSessionsSynced(List<String> ids, String userId);

    @Query("UPDATE logged_sets SET dirty = 0 WHERE id IN (:ids) AND user_id = :userId")
    void markSetsSynced(List<String> ids, String userId);
}
