package com.example.galaw.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import com.example.galaw.data.local.entity.SyncMetadataEntity;

@Dao
public interface SyncMetadataDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(SyncMetadataEntity metadata);

    @Query("SELECT * FROM sync_metadata WHERE user_id = :userId LIMIT 1")
    SyncMetadataEntity getForUser(String userId);
}
