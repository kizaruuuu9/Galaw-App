package com.example.galaw.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.database.Cursor;
import androidx.room.testing.MigrationTestHelper;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.IOException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class AppDatabaseMigrationTest {

    private static final String TEST_DB = "galaw-migration-test.db";

    @Rule
    public MigrationTestHelper helper = new MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            AppDatabase.class
    );

    @Test
    public void createVersion1SchemaAndVerifyTables() throws IOException {
        try (SupportSQLiteDatabase db = helper.createDatabase(TEST_DB, 1)) {
            db.execSQL(
                    "INSERT INTO workout_folders (id, user_id, name, sort_order, is_expanded, created_at_ms, updated_at_ms, is_deleted, dirty) " +
                    "VALUES ('f1', 'user_a', 'FULLBODY', 0, 1, 1000, 1000, 0, 1)"
            );
            try (Cursor cursor = db.query("SELECT name FROM workout_folders WHERE id = 'f1' AND user_id = 'user_a'")) {
                assertTrue(cursor.moveToFirst());
                assertEquals("FULLBODY", cursor.getString(0));
            }
        }
    }

    @Test
    public void migrate2To3PreservesExercisesAndAddsMetadataColumns() throws IOException {
        try (SupportSQLiteDatabase db = helper.createDatabase(TEST_DB, 2)) {
            db.execSQL(
                    "INSERT INTO exercises (id, user_id, name, category, primary_muscles_json, secondary_muscles_json, is_custom, is_unilateral, created_at_ms, updated_at_ms, is_deleted, dirty) " +
                    "VALUES ('ex_1', 'user_a', 'Cable Curl', 'Arms', '[\"biceps\"]', '[]', 1, 1, 1000, 1000, 0, 1)"
            );
        }
        try (SupportSQLiteDatabase migrated = helper.runMigrationsAndValidate(
                TEST_DB, 3, true, AppDatabase.MIGRATION_2_3)) {
            migrated.execSQL(
                    "UPDATE exercises SET profile = 'Lengthened', position = 'Mid-Lengthened', exercise_type = 'Regular', is_alternating = 1, track_bodyweight = 0 WHERE id = 'ex_1'"
            );
            try (Cursor cursor = migrated.query(
                    "SELECT name, profile, position, exercise_type, is_unilateral, is_alternating, track_bodyweight FROM exercises WHERE id = 'ex_1'")) {
                assertTrue(cursor.moveToFirst());
                assertEquals("Cable Curl", cursor.getString(0));
                assertEquals("Lengthened", cursor.getString(1));
                assertEquals("Mid-Lengthened", cursor.getString(2));
                assertEquals("Regular", cursor.getString(3));
                assertEquals(1, cursor.getInt(4));
                assertEquals(1, cursor.getInt(5));
                assertEquals(0, cursor.getInt(6));
            }
        }
    }
}
