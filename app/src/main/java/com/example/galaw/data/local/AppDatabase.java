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
    version = 3,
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

    public static final Migration[] ALL_MIGRATIONS = new Migration[]{MIGRATION_1_2, MIGRATION_2_3};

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
                            IO_EXECUTOR.execute(() -> StarterDataSeeder.seedIfEmpty(getInstance(appContext)));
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
