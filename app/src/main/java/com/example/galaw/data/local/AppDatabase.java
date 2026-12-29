package com.example.galaw.data.local;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import com.example.galaw.data.local.dao.ExerciseDao;
import com.example.galaw.data.local.dao.RestTimerDao;
import com.example.galaw.data.local.dao.SessionDao;
import com.example.galaw.data.local.dao.SyncMetadataDao;
import com.example.galaw.data.local.dao.WorkoutDao;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.RestTimerStateEntity;
import com.example.galaw.data.local.entity.SyncMetadataEntity;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(
    entities = {
        ExerciseEntity.class,
        WorkoutFolderEntity.class,
        WorkoutTemplateEntity.class,
        TemplateExerciseEntity.class,
        WorkoutSessionEntity.class,
        LoggedSetEntity.class,
        RestTimerStateEntity.class,
        SyncMetadataEntity.class
    },
    version = 4,
    exportSchema = true
)
@TypeConverters({Converters.class})
public abstract class AppDatabase extends RoomDatabase {

    public static final String DATABASE_NAME = "galaw.db";

    /**
     * Explicit, non-destructive schema migrations matching D1 migrations.
     */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE exercises ADD COLUMN is_unilateral INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE template_exercises ADD COLUMN is_unilateral INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE logged_sets ADD COLUMN side TEXT");
        }
    };

    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE exercises ADD COLUMN exercise_type TEXT");
            db.execSQL("ALTER TABLE exercises ADD COLUMN profile TEXT");
            db.execSQL("ALTER TABLE exercises ADD COLUMN position TEXT");
            db.execSQL("ALTER TABLE exercises ADD COLUMN is_alternating INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE exercises ADD COLUMN track_bodyweight INTEGER NOT NULL DEFAULT 0");
        }
    };

    /**
     * Clears legacy mock/seeded user data (local_guest rows and StarterDataSeeder templates/folders)
     * while preserving real user-created records and the shared global exercise catalog.
     */
    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("DELETE FROM logged_sets WHERE user_id = 'local_guest'");
            db.execSQL("DELETE FROM workout_sessions WHERE user_id = 'local_guest'");
            db.execSQL(
                    "DELETE FROM template_exercises WHERE user_id = 'local_guest' "
                            + "OR id LIKE '%\\_te\\_m1\\_%' ESCAPE '\\' "
                            + "OR id LIKE '%\\_te\\_mw\\_%' ESCAPE '\\' "
                            + "OR id LIKE 'te\\_m1\\_%' ESCAPE '\\' "
                            + "OR id LIKE 'te\\_mw\\_%' ESCAPE '\\'"
            );
            db.execSQL(
                    "DELETE FROM workout_templates WHERE user_id = 'local_guest' "
                            + "OR id LIKE '%\\_tpl\\_fullbody\\_m1' ESCAPE '\\' "
                            + "OR id LIKE '%\\_tpl\\_my\\_workout' ESCAPE '\\' "
                            + "OR id IN ('tpl_fullbody_m1', 'tpl_my_workout')"
            );
            db.execSQL(
                    "DELETE FROM workout_folders WHERE user_id = 'local_guest' "
                            + "OR id LIKE '%\\_folder\\_fullbody' ESCAPE '\\' "
                            + "OR id LIKE '%\\_folder\\_my\\_workouts' ESCAPE '\\' "
                            + "OR id IN ('folder_fullbody', 'folder_my_workouts')"
            );
            db.execSQL("DELETE FROM exercises WHERE user_id = 'local_guest' AND is_custom = 1");
            db.execSQL("DELETE FROM rest_timer_state WHERE user_id = 'local_guest'");
            db.execSQL("DELETE FROM sync_metadata WHERE user_id = 'local_guest'");
        }
    };

    public static final Migration[] ALL_MIGRATIONS = new Migration[]{MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4};

    private static volatile AppDatabase instance;
    private static final ExecutorService IO_EXECUTOR = Executors.newFixedThreadPool(4);

    public abstract ExerciseDao exerciseDao();

    public abstract WorkoutDao workoutDao();

    public abstract SessionDao sessionDao();

    public abstract RestTimerDao restTimerDao();

    public abstract SyncMetadataDao syncMetadataDao();

    public static ExecutorService ioExecutor() {
        return IO_EXECUTOR;
    }

    public static AppDatabase getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    Context appContext = context.getApplicationContext();
                    RoomDatabase.Builder<AppDatabase> builder = Room.databaseBuilder(
                            appContext,
                            AppDatabase.class,
                            DATABASE_NAME
                    ).addCallback(new RoomDatabase.Callback() {
                        @Override
                        public void onCreate(@NonNull SupportSQLiteDatabase db) {
                            super.onCreate(db);
                            ExerciseLibrarySeeder.seedInBackground(appContext);
                        }
                    });
                    if (ALL_MIGRATIONS.length > 0) {
                        builder.addMigrations(ALL_MIGRATIONS);
                    }
                    instance = builder.build();
                }
            }
        }
        return instance;
    }
}
