package com.example.galaw.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "logged_sets",
    foreignKeys = {
        @ForeignKey(
            entity = WorkoutSessionEntity.class,
            parentColumns = "id",
            childColumns = "session_id",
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
        @Index(value = {"session_id"}),
        @Index(value = {"exercise_id"}),
        @Index(value = {"updated_at_ms"})
    }
)
public class LoggedSetEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "local_guest";

    @NonNull
    @ColumnInfo(name = "session_id")
    public String sessionId = "";

    @NonNull
    @ColumnInfo(name = "exercise_id")
    public String exerciseId = "";

    @ColumnInfo(name = "set_index")
    public int setIndex;

    @ColumnInfo(name = "weight_kg")
    public double weightKg;

    @ColumnInfo(name = "reps")
    public int reps;

    @ColumnInfo(name = "distance_m")
    public double distanceM;

    @ColumnInfo(name = "duration_sec")
    public int durationSec;

    @Nullable
    @ColumnInfo(name = "rir")
    public Integer rir;

    @ColumnInfo(name = "is_warmup")
    public int isWarmup;

    @ColumnInfo(name = "is_completed")
    public int isCompleted;

    @Nullable
    @ColumnInfo(name = "side")
    public String side;

    @Nullable
    @ColumnInfo(name = "completed_at_ms")
    public Long completedAtMs;

    @ColumnInfo(name = "created_at_ms")
    public long createdAtMs;

    @ColumnInfo(name = "updated_at_ms")
    public long updatedAtMs;

    @ColumnInfo(name = "is_deleted")
    public int isDeleted;

    @ColumnInfo(name = "dirty")
    public int dirty = 1;
}
