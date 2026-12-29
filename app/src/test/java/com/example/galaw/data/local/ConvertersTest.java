package com.example.galaw.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class ConvertersTest {

    @Test
    public void roundTripStringList() {
        List<String> input = Arrays.asList("chest", "triceps", "anterior_delts");
        String json = Converters.fromStringList(input);
        List<String> decoded = Converters.toStringList(json);
        assertEquals(input, decoded);
    }

    @Test
    public void emptyAndNullJsonProduceEmptyList() {
        assertTrue(Converters.toStringList(null).isEmpty());
        assertTrue(Converters.toStringList("").isEmpty());
        assertEquals("[]", Converters.fromStringList(null));
    }
}
