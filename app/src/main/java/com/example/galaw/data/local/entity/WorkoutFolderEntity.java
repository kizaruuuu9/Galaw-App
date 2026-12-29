package com.example.galaw.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "workout_folders",
    indices = {
        @Index(value = {"user_id"}),
        @Index(value = {"updated_at_ms"})
    }
)
public class WorkoutFolderEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "local_guest";

    @NonNull
    @ColumnInfo(name = "name")
    public String name = "";

    @ColumnInfo(name = "sort_order")
    public int sortOrder;

    @ColumnInfo(name = "is_expanded")
    public int isExpanded = 1;

    @ColumnInfo(name = "created_at_ms")
    public long createdAtMs;

    @ColumnInfo(name = "updated_at_ms")
    public long updatedAtMs;

    @ColumnInfo(name = "is_deleted")
    public int isDeleted;

    @ColumnInfo(name = "dirty")
    public int dirty = 1;
}
