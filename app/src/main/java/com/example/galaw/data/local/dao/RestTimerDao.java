package com.example.galaw.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import com.example.galaw.data.local.entity.RestTimerStateEntity;

@Dao
public interface RestTimerDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(RestTimerStateEntity state);

    @Query("SELECT * FROM rest_timer_state WHERE id = 1 AND user_id = :userId LIMIT 1")
    LiveData<RestTimerStateEntity> observeState(String userId);

    @Query("SELECT * FROM rest_timer_state WHERE id = 1 AND user_id = :userId LIMIT 1")
    RestTimerStateEntity getStateSync(String userId);

    @Query("SELECT * FROM rest_timer_state WHERE id = 1 LIMIT 1")
    RestTimerStateEntity getAnyActiveStateSync();

    @Query("DELETE FROM rest_timer_state WHERE id = 1 AND user_id = :userId")
    void clear(String userId);
}
