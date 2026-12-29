package com.example.galaw.timer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.galaw.data.local.AppDatabase;
import com.example.galaw.data.local.entity.RestTimerStateEntity;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Verifies timer timestamps survive database close/reopen (simulating process kill or device reboot).
 */
@RunWith(AndroidJUnit4.class)
public class RestTimerPersistenceTest {

    private static final String TEST_DB_NAME = "timer-reboot-test.db";
    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(TEST_DB_NAME);
    }

    @After
    public void tearDown() {
        context.deleteDatabase(TEST_DB_NAME);
    }

    @Test
    public void activeAndPausedTimerSurvivesDbReopenReboot() {
        long startMs = 1_700_000_000_000L;
        AppDatabase db1 = Room.databaseBuilder(context, AppDatabase.class, TEST_DB_NAME)
                .allowMainThreadQueries()
                .build();

        RestTimerStateEntity state = RestTimerCalculator.createStarted(
                "user_a", "sess_1", "Bench Press", 180, startMs
        );
        RestTimerCalculator.pause(state, startMs + 30_000L);
        RestTimerCalculator.resume(state, startMs + 50_000L); // 20s accumulated pause
        db1.restTimerDao().upsert(state);
        db1.close();

        // Simulate reboot / fresh process opening the persisted Room database
        AppDatabase db2 = Room.databaseBuilder(context, AppDatabase.class, TEST_DB_NAME)
                .allowMainThreadQueries()
                .build();

        RestTimerStateEntity restored = db2.restTimerDao().getAnyActiveStateSync();
        assertNotNull(restored);
        assertEquals(20_000L, restored.accumulatedPauseMs);
        assertEquals(1, restored.isRunning);

        // At t = start + 80s, active elapsed = 80s - 20s = 60s -> 120s remaining
        RestTimerCalculator.TimerSnapshot snap = RestTimerCalculator.compute(restored, startMs + 80_000L);
        assertEquals(60_000L, snap.elapsedMs);
        assertEquals(120_000L, snap.remainingMs);
        assertTrue(snap.isRunning);

        db2.close();
    }
}
