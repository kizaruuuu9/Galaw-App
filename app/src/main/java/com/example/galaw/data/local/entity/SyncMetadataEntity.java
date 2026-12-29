package com.example.galaw.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "sync_metadata")
public class SyncMetadataEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "local_guest";

    @ColumnInfo(name = "last_pull_cursor_ms")
    public long lastPullCursorMs;

    @ColumnInfo(name = "last_sync_at_ms")
    public long lastSyncAtMs;
}
