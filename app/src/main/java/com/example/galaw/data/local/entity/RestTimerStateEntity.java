package com.example.galaw.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "rest_timer_state")
public class RestTimerStateEntity {

    @PrimaryKey
    @ColumnInfo(name = "id")
    public int id = 1;

    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "local_guest";

    @Nullable
    @ColumnInfo(name = "session_id")
    public String sessionId;

    @Nullable
    @ColumnInfo(name = "exercise_name")
    public String exerciseName;

    @ColumnInfo(name = "duration_sec")
    public int durationSec;

    @ColumnInfo(name = "started_at_ms")
    public long startedAtMs;

    @Nullable
    @ColumnInfo(name = "paused_at_ms")
    public Long pausedAtMs;

    @ColumnInfo(name = "accumulated_pause_ms")
    public long accumulatedPauseMs;

    @ColumnInfo(name = "is_running")
    public int isRunning;

    @ColumnInfo(name = "is_completed")
    public int isCompleted;
}
