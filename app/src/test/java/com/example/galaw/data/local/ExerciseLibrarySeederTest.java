package com.example.galaw.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.example.galaw.data.local.entity.ExerciseEntity;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;
import org.junit.Test;

public class ExerciseLibrarySeederTest {

    @Test
    public void parsesBundledFreeExerciseDbJson() throws Exception {
        File assetFile = new File("src/main/assets/exercises.json");
        if (!assetFile.exists()) {
            assetFile = new File("app/src/main/assets/exercises.json");
        }
        assertTrue("Expected bundled assets/exercises.json", assetFile.exists());

        try (InputStream in = new FileInputStream(assetFile)) {
            List<ExerciseEntity> parsed = ExerciseLibrarySeeder.parseExercises(in, 1_700_000_000_000L);
            assertTrue("Expected 800+ exercises", parsed.size() >= 800);

            ExerciseEntity first = parsed.get(0);
            assertTrue(first.id.startsWith("fedb_"));
            assertEquals("system", first.userId);
            assertEquals(0, first.isCustom);
            assertFalse(first.name.isEmpty());
            assertNotNull(first.category);
        }
    }

    @Test
    public void normalizesMuscleIdentifiersForMuscleMap() {
        assertEquals("abs", ExerciseLibrarySeeder.normalizeMuscle("abdominals"));
        assertEquals("quads", ExerciseLibrarySeeder.normalizeMuscle("quadriceps"));
        assertEquals("anterior_delts", ExerciseLibrarySeeder.normalizeMuscle("shoulders"));
        assertEquals("middle_back", ExerciseLibrarySeeder.normalizeMuscle("middle back"));
    }
}
