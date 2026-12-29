package com.example.galaw.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import com.example.galaw.data.local.model.TemplateExerciseWithDetail;
import com.example.galaw.data.local.model.WorkoutTemplateSummary;
import java.util.List;

@Dao
public interface WorkoutDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertFolder(WorkoutFolderEntity folder);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertTemplate(WorkoutTemplateEntity template);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertTemplateExercise(TemplateExerciseEntity templateExercise);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertTemplateExercises(List<TemplateExerciseEntity> templateExercises);

    @Query("SELECT * FROM workout_folders WHERE user_id = :userId AND is_deleted = 0 ORDER BY sort_order ASC, created_at_ms ASC")
    LiveData<List<WorkoutFolderEntity>> observeFolders(String userId);

    @Query("SELECT * FROM workout_folders WHERE user_id = :userId AND is_deleted = 0 ORDER BY sort_order ASC, created_at_ms ASC")
    List<WorkoutFolderEntity> getFoldersSync(String userId);

    @Query("SELECT * FROM workout_folders WHERE id = :folderId AND user_id = :userId AND is_deleted = 0 LIMIT 1")
    WorkoutFolderEntity getFolderSync(String folderId, String userId);

    @Query("SELECT * FROM workout_folders WHERE id = :folderId AND user_id = :userId LIMIT 1")
    WorkoutFolderEntity getRawFolderSync(String folderId, String userId);

    @Query("UPDATE workout_folders SET is_expanded = :expanded, updated_at_ms = :nowMs, dirty = 1 WHERE id = :folderId AND user_id = :userId AND is_deleted = 0")
    void setFolderExpanded(String folderId, String userId, int expanded, long nowMs);

    @Query("SELECT wt.*, " +
            "(SELECT COUNT(*) FROM template_exercises te WHERE te.template_id = wt.id AND te.user_id = wt.user_id AND te.is_deleted = 0) AS exercise_count, " +
            "(SELECT COALESCE(SUM(te.target_sets), 0) FROM template_exercises te WHERE te.template_id = wt.id AND te.user_id = wt.user_id AND te.is_deleted = 0) AS total_sets " +
            "FROM workout_templates wt " +
            "WHERE wt.user_id = :userId AND wt.is_deleted = 0 " +
            "ORDER BY wt.sort_order ASC, wt.created_at_ms ASC")
    LiveData<List<WorkoutTemplateSummary>> observeTemplateSummaries(String userId);

    @Query("SELECT * FROM workout_templates WHERE id = :templateId AND user_id = :userId AND is_deleted = 0 LIMIT 1")
    LiveData<WorkoutTemplateEntity> observeTemplate(String templateId, String userId);

    @Query("SELECT * FROM workout_templates WHERE id = :templateId AND user_id = :userId AND is_deleted = 0 LIMIT 1")
    WorkoutTemplateEntity getTemplateSync(String templateId, String userId);

    @Query("SELECT COUNT(*) FROM workout_templates WHERE folder_id = :folderId AND user_id = :userId AND is_deleted = 0")
    int countTemplatesInFolderSync(String folderId, String userId);

    @Query("SELECT * FROM workout_templates WHERE id = :templateId AND user_id = :userId LIMIT 1")
    WorkoutTemplateEntity getRawTemplateSync(String templateId, String userId);

    @Query("SELECT te.*, e.name AS exercise_name, e.category AS exercise_category, e.equipment AS exercise_equipment, " +
            "e.primary_muscles_json AS primary_muscles_json, e.secondary_muscles_json AS secondary_muscles_json, e.is_custom AS is_custom " +
            "FROM template_exercises te " +
            "INNER JOIN exercises e ON e.id = te.exercise_id " +
            "WHERE te.template_id = :templateId AND te.user_id = :userId AND te.is_deleted = 0 AND e.is_deleted = 0 " +
            "ORDER BY te.sort_order ASC")
    LiveData<List<TemplateExerciseWithDetail>> observeTemplateExercises(String templateId, String userId);

    @Query("SELECT * FROM template_exercises WHERE template_id = :templateId AND user_id = :userId AND is_deleted = 0 ORDER BY sort_order ASC")
    List<TemplateExerciseEntity> getTemplateExercisesSync(String templateId, String userId);

    @Query("SELECT * FROM template_exercises WHERE id = :templateExerciseId AND user_id = :userId AND is_deleted = 0 LIMIT 1")
    LiveData<TemplateExerciseEntity> observeTemplateExercise(String templateExerciseId, String userId);

    @Query("SELECT * FROM template_exercises WHERE id = :templateExerciseId AND user_id = :userId AND is_deleted = 0 LIMIT 1")
    TemplateExerciseEntity getTemplateExerciseSync(String templateExerciseId, String userId);

    @Query("SELECT * FROM template_exercises WHERE id = :templateExerciseId AND user_id = :userId LIMIT 1")
    TemplateExerciseEntity getRawTemplateExerciseSync(String templateExerciseId, String userId);

    @Query("UPDATE template_exercises SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE id = :templateExerciseId AND user_id = :userId")
    int softDeleteTemplateExercise(String templateExerciseId, String userId, long nowMs);

    @Query("UPDATE template_exercises SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE template_id = :templateId AND user_id = :userId AND is_deleted = 0")
    int softDeleteTemplateExercisesByTemplate(String templateId, String userId, long nowMs);

    @Query("UPDATE workout_templates SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE id = :templateId AND user_id = :userId")
    int softDeleteTemplateOnly(String templateId, String userId, long nowMs);

    @Query("UPDATE template_exercises SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs " +
            "WHERE user_id = :userId AND is_deleted = 0 AND template_id IN " +
            "(SELECT id FROM workout_templates WHERE folder_id = :folderId AND user_id = :userId)")
    int softDeleteTemplateExercisesByFolder(String folderId, String userId, long nowMs);

    @Query("UPDATE workout_templates SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE folder_id = :folderId AND user_id = :userId AND is_deleted = 0")
    int softDeleteTemplatesByFolder(String folderId, String userId, long nowMs);

    @Query("UPDATE workout_folders SET is_deleted = 1, dirty = 1, updated_at_ms = :nowMs WHERE id = :folderId AND user_id = :userId")
    int softDeleteFolderOnly(String folderId, String userId, long nowMs);

    @Transaction
    default void softDeleteTemplateCascade(String templateId, String userId, long nowMs) {
        softDeleteTemplateExercisesByTemplate(templateId, userId, nowMs);
        softDeleteTemplateOnly(templateId, userId, nowMs);
    }

    @Transaction
    default void softDeleteFolderCascade(String folderId, String userId, long nowMs) {
        softDeleteTemplateExercisesByFolder(folderId, userId, nowMs);
        softDeleteTemplatesByFolder(folderId, userId, nowMs);
        softDeleteFolderOnly(folderId, userId, nowMs);
    }

    @Query("SELECT * FROM workout_folders WHERE dirty = 1 AND user_id = :userId")
    List<WorkoutFolderEntity> getDirtyFolders(String userId);

    @Query("SELECT * FROM workout_templates WHERE dirty = 1 AND user_id = :userId")
    List<WorkoutTemplateEntity> getDirtyTemplates(String userId);

    @Query("SELECT * FROM template_exercises WHERE dirty = 1 AND user_id = :userId")
    List<TemplateExerciseEntity> getDirtyTemplateExercises(String userId);

    @Query("UPDATE workout_folders SET dirty = 0 WHERE id IN (:ids) AND user_id = :userId")
    void markFoldersSynced(List<String> ids, String userId);

    @Query("UPDATE workout_templates SET dirty = 0 WHERE id IN (:ids) AND user_id = :userId")
    void markTemplatesSynced(List<String> ids, String userId);

    @Query("UPDATE template_exercises SET dirty = 0 WHERE id IN (:ids) AND user_id = :userId")
    void markTemplateExercisesSynced(List<String> ids, String userId);

    @Query("UPDATE workout_folders SET user_id = :newUserId, dirty = 1 WHERE user_id = :oldUserId")
    void reassignFoldersUser(String oldUserId, String newUserId);

    @Query("UPDATE workout_templates SET user_id = :newUserId, dirty = 1 WHERE user_id = :oldUserId")
    void reassignTemplatesUser(String oldUserId, String newUserId);

    @Query("UPDATE template_exercises SET user_id = :newUserId, dirty = 1 WHERE user_id = :oldUserId")
    void reassignTemplateExercisesUser(String oldUserId, String newUserId);
}
