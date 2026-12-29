package com.example.galaw.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "workout_templates",
    foreignKeys = {
        @ForeignKey(
            entity = WorkoutFolderEntity.class,
            parentColumns = "id",
            childColumns = "folder_id",
            onDelete = ForeignKey.NO_ACTION
        )
    },
    indices = {
        @Index(value = {"user_id"}),
        @Index(value = {"folder_id"}),
        @Index(value = {"updated_at_ms"})
    }
)
public class WorkoutTemplateEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "local_guest";

    @Nullable
    @ColumnInfo(name = "folder_id")
    public String folderId;

    @NonNull
    @ColumnInfo(name = "name")
    public String name = "";

    @Nullable
    @ColumnInfo(name = "split_tag")
    public String splitTag;

    @ColumnInfo(name = "is_edited")
    public int isEdited;

    @ColumnInfo(name = "scheduled_days_mask")
    public int scheduledDaysMask;

    @ColumnInfo(name = "sort_order")
    public int sortOrder;

    @ColumnInfo(name = "created_at_ms")
    public long createdAtMs;

    @ColumnInfo(name = "updated_at_ms")
    public long updatedAtMs;

    @ColumnInfo(name = "is_deleted")
    public int isDeleted;

    @ColumnInfo(name = "dirty")
    public int dirty = 1;
}
