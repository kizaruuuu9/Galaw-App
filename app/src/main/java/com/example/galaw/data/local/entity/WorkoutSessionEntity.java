package com.example.galaw.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "workout_sessions",
    indices = {
        @Index(value = {"user_id"}),
        @Index(value = {"started_at_ms"}),
        @Index(value = {"updated_at_ms"})
    }
)
public class WorkoutSessionEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "local_guest";

    @Nullable
    @ColumnInfo(name = "template_id")
    public String templateId;

    @NonNull
    @ColumnInfo(name = "name")
    public String name = "";

    @ColumnInfo(name = "started_at_ms")
    public long startedAtMs;

    @Nullable
    @ColumnInfo(name = "ended_at_ms")
    public Long endedAtMs;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @ColumnInfo(name = "created_at_ms")
    public long createdAtMs;

    @ColumnInfo(name = "updated_at_ms")
    public long updatedAtMs;

    @ColumnInfo(name = "is_deleted")
    public int isDeleted;

    @ColumnInfo(name = "dirty")
    public int dirty = 1;
}
