package me.cortex.voxy.client.core.rendering;

import me.cortex.voxy.common.world.WorldEngine;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

final class RenderDistanceTrackerTest {
    private static final long SECOND = 1_000_000_000L;
    private final HashSet<Long> loaded = new HashSet<>();
    private final RenderDistanceTracker tracker = new RenderDistanceTracker(4, 0, 0,
            pos -> assertTrue(loaded.add(pos)), pos -> assertTrue(loaded.remove(pos)));

    @Test
    void slowRemovalsAndFailedGrowthDoNotCompoundRadiusCuts() {
        tracker.setRenderDistance(8);
        checkDisk(8, 0);
        tracker.updateGeometryPressure(10, false, 0);
        tracker.updateGeometryPressure(10, false, 2 * SECOND);
        assertTrue(tracker.setCenterAndProcess(512, 0));
        tracker.updateGeometryPressure(10, false, 3 * SECOND);
        tracker.updateGeometryPressure(10, false, 6 * SECOND);
        checkDisk(6, 1);

        tracker.updateGeometryPressure(0, true, 7 * SECOND);
        tracker.updateGeometryPressure(0, true, 17 * SECOND);
        checkDisk(7, 1);
        tracker.updateGeometryPressure(5, true, 18 * SECOND);
        tracker.updateGeometryPressure(5, true, 20 * SECOND);
        checkDisk(6, 1);

        tracker.updateGeometryPressure(0, true, 21 * SECOND);
        tracker.updateGeometryPressure(0, true, 31 * SECOND);
        checkDisk(6, 1);
        tracker.updateGeometryPressure(0, true, 41 * SECOND);
        checkDisk(7, 1);
        tracker.updateGeometryPressure(0, true, 42 * SECOND);
        tracker.updateGeometryPressure(0, true, 52 * SECOND);
        checkDisk(8, 1);
    }

    private void checkDisk(int radius, int centerX) {
        while (tracker.setCenterAndProcess(centerX * 512, 0)) {}
        var expected = new HashSet<Long>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x*x + z*z <= radius*radius) expected.add(WorldEngine.getWorldSectionId(4, centerX+x, 0, z));
            }
        }
        assertEquals(expected, loaded);
    }
}
