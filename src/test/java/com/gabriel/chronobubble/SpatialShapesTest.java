package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SpatialShapesTest {
    @Test
    void straightLineVisitsEachBlockOnce() {
        assertArrayEquals(new int[][] { { 0, 0, 0 }, { 1, 0, 0 }, { 2, 0, 0 }, { 3, 0, 0 } },
                SpatialShapes.line(0.5, 0.5, 0.5, 1, 0, 0, 3));
        assertEquals(1, SpatialShapes.line(0.5, 0.5, 0.5, 0, 0, 1, 0.2).length);
    }

    @Test
    void diagonalLineIsContiguous() {
        int[][] d = SpatialShapes.line(0.5, 0.5, 0.5, 1, 1, 0, 3);
        for (int i = 1; i < d.length; i++) {
            assertEquals(1, Math.abs(d[i][0] - d[i - 1][0]) + Math.abs(d[i][1] - d[i - 1][1]) + Math.abs(d[i][2] - d[i - 1][2]));
        }
    }

    @Test
    void negativeCoordinatesFloorCorrectly() {
        assertArrayEquals(new int[][] { { -1, 0, 0 }, { -2, 0, 0 } }, SpatialShapes.line(-0.5, 0.5, 0.5, -1, 0, 0, 1));
    }

    @Test
    void stepStopsBeforeTheFirstBlockedSpot() {
        assertEquals(3, SpatialShapes.stepDistance(new boolean[] { true, true, true, false }, 10));
        assertEquals(0, SpatialShapes.stepDistance(new boolean[] { false, true }, 10));
        assertEquals(2, SpatialShapes.stepDistance(new boolean[] { true, true, true }, 2));
        assertEquals(0, SpatialShapes.stepDistance(new boolean[0], 10));
    }
}
