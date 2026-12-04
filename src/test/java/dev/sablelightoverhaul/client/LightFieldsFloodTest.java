package dev.sablelightoverhaul.client;

import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LightFieldsFloodTest {
    private static final int SIZE = LightFields.SIZE;
    private static final int SOURCE = 15 + SIZE * (15 + SIZE * 15);

    @Test
    void successiveWorkerJobsPreservePreviouslyPublishedLevels() throws Exception {
        try (var worker = Executors.newSingleThreadExecutor()) {
            byte[] costs = new byte[SIZE * SIZE * SIZE];
            costs[SOURCE] = 15;
            costs[SOURCE + 1] = 2;
            costs[SOURCE - 1] = 15;
            var bright = worker.submit(() -> LightFields.flood(costs, 8)).get();
            assertTrue(bright.useful());
            assertEquals(8, LightFields.levelOf(bright.levels()[SOURCE]));
            assertEquals(5, LightFields.levelOf(bright.levels()[SOURCE + 1]));
            assertEquals(LightFields.SOLID_BIT, bright.levels()[SOURCE - 1]);

            var dim = worker.submit(() -> LightFields.flood(new byte[costs.length], 1)).get();
            assertFalse(dim.useful());
            assertEquals(0, LightFields.levelOf(dim.levels()[SOURCE + 1]));
            assertEquals(5, LightFields.levelOf(bright.levels()[SOURCE + 1]));
        }
    }
}
