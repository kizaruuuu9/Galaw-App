package com.example.galaw.data.local.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Embedded;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import java.util.ArrayList;
import java.util.List;

public class TemplateExerciseWithDetail {

    @Embedded
    public TemplateExerciseEntity item;

    @NonNull
    @ColumnInfo(name = "exercise_name")
    public String exerciseName = "";

    @NonNull
    @ColumnInfo(name = "exercise_category")
    public String exerciseCategory = "";

    @Nullable
    @ColumnInfo(name = "exercise_equipment")
    public String exerciseEquipment;

    @NonNull
    @ColumnInfo(name = "primary_muscles_json")
    public List<String> primaryMuscles = new ArrayList<>();

    @NonNull
    @ColumnInfo(name = "secondary_muscles_json")
    public List<String> secondaryMuscles = new ArrayList<>();

    @ColumnInfo(name = "is_custom")
    public int isCustom;
}
