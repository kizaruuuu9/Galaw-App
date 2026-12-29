package com.example.galaw.data.local.model;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Embedded;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import java.util.ArrayList;
import java.util.List;

public class LoggedSetWithExercise {

    @Embedded
    public LoggedSetEntity set;

    @NonNull
    @ColumnInfo(name = "exercise_name")
    public String exerciseName = "";

    @NonNull
    @ColumnInfo(name = "exercise_category")
    public String exerciseCategory = "";

    @NonNull
    @ColumnInfo(name = "primary_muscles_json")
    public List<String> primaryMuscles = new ArrayList<>();

    @ColumnInfo(name = "session_started_at_ms")
    public long sessionStartedAtMs;
}
