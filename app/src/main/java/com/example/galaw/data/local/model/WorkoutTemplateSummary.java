package com.example.galaw.data.local.model;

import androidx.room.ColumnInfo;
import androidx.room.Embedded;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;

public class WorkoutTemplateSummary {

    @Embedded
    public WorkoutTemplateEntity template;

    @ColumnInfo(name = "exercise_count")
    public int exerciseCount;

    @ColumnInfo(name = "total_sets")
    public int totalSets;
}
