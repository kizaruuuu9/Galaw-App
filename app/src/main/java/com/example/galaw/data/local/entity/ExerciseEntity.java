package com.example.galaw.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;
import java.util.ArrayList;
import java.util.List;

@Entity(
    tableName = "exercises",
    indices = {
        @Index(value = {"user_id"}),
        @Index(value = {"category"}),
        @Index(value = {"updated_at_ms"})
    }
)
public class ExerciseEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "system";

    @NonNull
    @ColumnInfo(name = "name")
    public String name = "";

    @NonNull
    @ColumnInfo(name = "category")
    public String category = "";

    @Nullable
    @ColumnInfo(name = "equipment")
    public String equipment;

    @Nullable
    @ColumnInfo(name = "instructions")
    public String instructions;

    @NonNull
    @ColumnInfo(name = "primary_muscles_json")
    public List<String> primaryMuscles = new ArrayList<>();

    @NonNull
    @ColumnInfo(name = "secondary_muscles_json")
    public List<String> secondaryMuscles = new ArrayList<>();

    @Nullable
    @ColumnInfo(name = "exercise_type")
    public String exerciseType;

    @Nullable
    @ColumnInfo(name = "profile")
    public String profile;

    @Nullable
    @ColumnInfo(name = "position")
    public String position;

    @ColumnInfo(name = "is_custom")
    public int isCustom;

    @ColumnInfo(name = "is_unilateral")
    public int isUnilateral;

    @ColumnInfo(name = "is_alternating")
    public int isAlternating;

    @ColumnInfo(name = "track_bodyweight")
    public int trackBodyweight;

    @ColumnInfo(name = "created_at_ms")
    public long createdAtMs;

    @ColumnInfo(name = "updated_at_ms")
    public long updatedAtMs;

    @ColumnInfo(name = "is_deleted")
    public int isDeleted;

    @ColumnInfo(name = "dirty")
    public int dirty;
}
