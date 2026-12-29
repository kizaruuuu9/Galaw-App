package com.example.galaw.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.galaw.data.local.dao.ExerciseDao;
import com.example.galaw.data.local.dao.SessionDao;
import com.example.galaw.data.local.dao.WorkoutDao;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.data.local.entity.LoggedSetEntity;
import com.example.galaw.data.local.entity.TemplateExerciseEntity;
import com.example.galaw.data.local.entity.WorkoutFolderEntity;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.entity.WorkoutTemplateEntity;
import java.util.Collections;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class AppDatabaseDaoTest {

    @Rule
    public InstantTaskExecutorRule instantRule = new InstantTaskExecutorRule();

    private AppDatabase db;
    private ExerciseDao exerciseDao;
    private WorkoutDao workoutDao;
    private SessionDao sessionDao;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        exerciseDao = db.exerciseDao();
        workoutDao = db.workoutDao();
        sessionDao = db.sessionDao();
    }

    @After
    public void tearDown() {
        db.close();
    }

    @Test
    public void queriesFilterByUserId() {
        long now = 1_700_000_000_000L;
        WorkoutFolderEntity folderA = new WorkoutFolderEntity();
        folderA.id = "folder_a";
        folderA.userId = "user_a";
        folderA.name = "User A Folder";
        folderA.createdAtMs = now;
        folderA.updatedAtMs = now;

        WorkoutFolderEntity folderB = new WorkoutFolderEntity();
        folderB.id = "folder_b";
        folderB.userId = "user_b";
        folderB.name = "User B Folder";
        folderB.createdAtMs = now;
        folderB.updatedAtMs = now;

        workoutDao.upsertFolder(folderA);
        workoutDao.upsertFolder(folderB);

        List<WorkoutFolderEntity> userAFolders = workoutDao.getFoldersSync("user_a");
        assertEquals(1, userAFolders.size());
        assertEquals("folder_a", userAFolders.get(0).id);

        List<WorkoutFolderEntity> userBFolders = workoutDao.getFoldersSync("user_b");
        assertEquals(1, userBFolders.size());
        assertEquals("folder_b", userBFolders.get(0).id);
    }

    @Test
    public void softDeleteFolderCascadesToTemplatesAndExercisesInOneTransaction() {
        long now = 1_700_000_000_000L;

        ExerciseEntity ex = new ExerciseEntity();
        ex.id = "ex_1";
        ex.userId = "system";
        ex.name = "Bench Press";
        ex.category = "Chest";
        ex.primaryMuscles = Collections.singletonList("chest");
        ex.createdAtMs = now;
        ex.updatedAtMs = now;
        exerciseDao.upsert(ex);

        WorkoutFolderEntity folder = new WorkoutFolderEntity();
        folder.id = "folder_1";
        folder.userId = "user_a";
        folder.name = "Push";
        folder.createdAtMs = now;
        folder.updatedAtMs = now;
        workoutDao.upsertFolder(folder);

        WorkoutTemplateEntity template = new WorkoutTemplateEntity();
        template.id = "tpl_1";
        template.userId = "user_a";
        template.folderId = "folder_1";
        template.name = "Push Day";
        template.createdAtMs = now;
        template.updatedAtMs = now;
        workoutDao.upsertTemplate(template);

        TemplateExerciseEntity te = new TemplateExerciseEntity();
        te.id = "te_1";
        te.userId = "user_a";
        te.templateId = "tpl_1";
        te.exerciseId = "ex_1";
        te.createdAtMs = now;
        te.updatedAtMs = now;
        workoutDao.upsertTemplateExercise(te);

        long deleteAt = now + 5_000L;
        workoutDao.softDeleteFolderCascade("folder_1", "user_a", deleteAt);

        assertTrue(workoutDao.getFoldersSync("user_a").isEmpty());
        assertNull(workoutDao.getTemplateSync("tpl_1", "user_a"));
        assertTrue(workoutDao.getTemplateExercisesSync("tpl_1", "user_a").isEmpty());
        assertEquals(1, workoutDao.getDirtyFolders("user_a").get(0).isDeleted);
        assertEquals(1, workoutDao.getDirtyTemplates("user_a").get(0).isDeleted);
        assertEquals(1, workoutDao.getDirtyTemplateExercises("user_a").get(0).isDeleted);
    }

    @Test
    public void softDeleteSessionCascadesToLoggedSets() {
        long now = 1_700_000_000_000L;

        ExerciseEntity ex = new ExerciseEntity();
        ex.id = "ex_squat";
        ex.userId = "system";
        ex.name = "Back Squat";
        ex.category = "Legs";
        ex.primaryMuscles = Collections.singletonList("quads");
        ex.createdAtMs = now;
        ex.updatedAtMs = now;
        exerciseDao.upsert(ex);

        WorkoutSessionEntity session = new WorkoutSessionEntity();
        session.id = "sess_1";
        session.userId = "user_a";
        session.name = "Leg Day";
        session.startedAtMs = now;
        session.createdAtMs = now;
        session.updatedAtMs = now;
        sessionDao.upsertSession(session);

        LoggedSetEntity set = new LoggedSetEntity();
        set.id = "set_1";
        set.userId = "user_a";
        set.sessionId = "sess_1";
        set.exerciseId = "ex_squat";
        set.weightKg = 100.0;
        set.reps = 5;
        set.isCompleted = 1;
        set.createdAtMs = now;
        set.updatedAtMs = now;
        sessionDao.upsertSet(set);

        assertNotNull(sessionDao.getActiveSessionSync("user_a"));
        assertEquals(1, sessionDao.getSetsForSessionSync("sess_1", "user_a").size());

        sessionDao.softDeleteSessionCascade("sess_1", "user_a", now + 1_000L);

        assertNull(sessionDao.getActiveSessionSync("user_a"));
        assertTrue(sessionDao.getSetsForSessionSync("sess_1", "user_a").isEmpty());
        assertEquals(1, sessionDao.getDirtySessions("user_a").get(0).isDeleted);
        assertEquals(1, sessionDao.getDirtySets("user_a").get(0).isDeleted);
    }

    @Test
    public void previousTemplateSetsStrictlyMatchesSameTemplateId() {
        long now = 1_700_000_000_000L;

        ExerciseEntity ex = new ExerciseEntity();
        ex.id = "ex_bench";
        ex.userId = "system";
        ex.name = "Bench Press";
        ex.category = "Chest";
        ex.primaryMuscles = Collections.singletonList("chest");
        ex.createdAtMs = now;
        ex.updatedAtMs = now;
        exerciseDao.upsert(ex);

        // Previous completed session of Workout A: 60kg x 8
        WorkoutSessionEntity sessA = new WorkoutSessionEntity();
        sessA.id = "sess_a_prev";
        sessA.userId = "user_a";
        sessA.templateId = "tpl_a";
        sessA.name = "Workout A";
        sessA.startedAtMs = now;
        sessA.endedAtMs = now + 3_600_000L;
        sessA.createdAtMs = now;
        sessA.updatedAtMs = now;
        sessionDao.upsertSession(sessA);

        LoggedSetEntity setA = new LoggedSetEntity();
        setA.id = "set_a_prev";
        setA.userId = "user_a";
        setA.sessionId = sessA.id;
        setA.exerciseId = ex.id;
        setA.setIndex = 1;
        setA.weightKg = 60.0;
        setA.reps = 8;
        setA.isCompleted = 1;
        setA.createdAtMs = now;
        setA.updatedAtMs = now;
        sessionDao.upsertSet(setA);

        // More recent completed session of DIFFERENT Workout B: 100kg x 12
        WorkoutSessionEntity sessB = new WorkoutSessionEntity();
        sessB.id = "sess_b_prev";
        sessB.userId = "user_a";
        sessB.templateId = "tpl_b";
        sessB.name = "Workout B";
        sessB.startedAtMs = now + 10_000_000L;
        sessB.endedAtMs = now + 13_600_000L;
        sessB.createdAtMs = now + 10_000_000L;
        sessB.updatedAtMs = now + 10_000_000L;
        sessionDao.upsertSession(sessB);

        LoggedSetEntity setB = new LoggedSetEntity();
        setB.id = "set_b_prev";
        setB.userId = "user_a";
        setB.sessionId = sessB.id;
        setB.exerciseId = ex.id;
        setB.setIndex = 1;
        setB.weightKg = 100.0;
        setB.reps = 12;
        setB.isCompleted = 1;
        setB.createdAtMs = now + 10_000_000L;
        setB.updatedAtMs = now + 10_000_000L;
        sessionDao.upsertSet(setB);

        // Query previous sets strictly for Workout A
        androidx.lifecycle.LiveData<List<LoggedSetEntity>> live =
                sessionDao.observePreviousTemplateSets("user_a", "tpl_a", "sess_a_current");
        List<LoggedSetEntity> result = new java.util.ArrayList<>();
        live.observeForever(result::addAll);

        assertEquals(1, result.size());
        assertEquals(60.0, result.get(0).weightKg, 0.001);
        assertEquals(8, result.get(0).reps);
    }

    @Test
    public void newUserStartsEmptyAndCustomExercisesAreStrictlyIsolated() {
        long now = 1_700_000_000_000L;

        ExerciseEntity globalEx = new ExerciseEntity();
        globalEx.id = "fedb_bench";
        globalEx.userId = StarterDataSeeder.SYSTEM_USER_ID;
        globalEx.name = "Bench Press";
        globalEx.category = "Chest";
        globalEx.primaryMuscles = Collections.singletonList("chest");
        globalEx.isCustom = 0;
        globalEx.createdAtMs = now;
        globalEx.updatedAtMs = now;
        exerciseDao.upsert(globalEx);

        ExerciseEntity customUserA = new ExerciseEntity();
        customUserA.id = "custom_a";
        customUserA.userId = "user_a";
        customUserA.name = "User A Custom Fly";
        customUserA.category = "Chest";
        customUserA.primaryMuscles = Collections.singletonList("chest");
        customUserA.isCustom = 1;
        customUserA.createdAtMs = now;
        customUserA.updatedAtMs = now;
        exerciseDao.upsert(customUserA);

        // User B starts with zero folders/sessions and sees global exercises but NOT User A's custom exercise
        assertTrue(workoutDao.getFoldersSync("user_b").isEmpty());
        assertTrue(sessionDao.getCompletedSessionsSync("user_b").isEmpty());

        List<ExerciseEntity> userBAvailable = exerciseDao.getAvailableSync("user_b");
        assertEquals(1, userBAvailable.size());
        assertEquals("fedb_bench", userBAvailable.get(0).id);

        List<ExerciseEntity> userAAvailable = exerciseDao.getAvailableSync("user_a");
        assertEquals(2, userAAvailable.size());
    }
}
