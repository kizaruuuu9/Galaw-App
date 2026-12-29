package com.example.galaw.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;
import java.util.ArrayList;
import java.util.List;

@Entity(
    tableName = "template_exercises",
    foreignKeys = {
        @ForeignKey(
            entity = WorkoutTemplateEntity.class,
            parentColumns = "id",
            childColumns = "template_id",
            onDelete = ForeignKey.NO_ACTION
        ),
        @ForeignKey(
            entity = ExerciseEntity.class,
            parentColumns = "id",
            childColumns = "exercise_id",
            onDelete = ForeignKey.NO_ACTION
        )
    },
    indices = {
        @Index(value = {"user_id"}),
        @Index(value = {"template_id"}),
        @Index(value = {"exercise_id"}),
        @Index(value = {"updated_at_ms"})
    }
)
public class TemplateExerciseEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "local_guest";

    @NonNull
    @ColumnInfo(name = "template_id")
    public String templateId = "";

    @NonNull
    @ColumnInfo(name = "exercise_id")
    public String exerciseId = "";

    @ColumnInfo(name = "superset_group")
    public int supersetGroup = 1;

    @ColumnInfo(name = "superset_index")
    public int supersetIndex;

    @ColumnInfo(name = "sort_order")
    public int sortOrder;

    @ColumnInfo(name = "target_sets")
    public int targetSets = 3;

    @ColumnInfo(name = "rep_min")
    public int repMin = 8;

    @ColumnInfo(name = "rep_max")
    public int repMax = 12;

    @Nullable
    @ColumnInfo(name = "target_rir")
    public Integer targetRir;

    @ColumnInfo(name = "rest_seconds")
    public int restSeconds = 120;

    @Nullable
    @ColumnInfo(name = "tempo")
    public String tempo;

    @NonNull
    @ColumnInfo(name = "alternative_exercise_ids_json")
    public List<String> alternativeExerciseIds = new ArrayList<>();

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @ColumnInfo(name = "is_unilateral")
    public int isUnilateral;

    @ColumnInfo(name = "created_at_ms")
    public long createdAtMs;

    @ColumnInfo(name = "updated_at_ms")
    public long updatedAtMs;

    @ColumnInfo(name = "is_deleted")
    public int isDeleted;

    @ColumnInfo(name = "dirty")
    public int dirty = 1;
}
