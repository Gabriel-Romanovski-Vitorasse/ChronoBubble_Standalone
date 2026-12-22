package com.gabriel.chronobubble;

import com.gabriel.chronobubble.dungeon.CollapseRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CollapseRulesTest {
    private static final int TOTAL = 1200;

    @Test
    void everyFloorTileFallsAfterItsWarningAndBeforeTheEnd() {
        for (int total : new int[] { 400, TOTAL, 6000 }) {
            int tiles = 0;
            for (int x = -2; x < 31; x++) {
                for (int z = -2; z < 31; z++) {
                    int t = CollapseRules.fallsAt(x, z, total);
                    boolean floor = z >= 3 && Math.hypot(x - 14, z - 14) <= 13.0D;
                    assertEquals(floor, t >= 0, x + "," + z);
                    if (!floor) continue;
                    tiles++;
                    assertTrue(t >= CollapseRules.WARN && t <= total, x + "," + z + " em " + t);
                }
            }
            assertTrue(tiles > 450);
        }
    }

    @Test
    void theWayOutIsTheLastToFallAndFallsTowardsTheDoor() {
        int first = Integer.MAX_VALUE;
        for (int x = 13; x <= 15; x++) for (int z = 3; z <= 20; z++) first = Math.min(first, CollapseRules.fallsAt(x, z, TOTAL));
        for (int x = 0; x < 29; x++) {
            for (int z = 3; z < 29; z++) {
                if (x >= 13 && x <= 15 && z <= 20) continue;
                assertTrue(CollapseRules.fallsAt(x, z, TOTAL) < first, x + "," + z);
            }
        }
        for (int z = 4; z <= 20; z++) assertTrue(CollapseRules.fallsAt(14, z, TOTAL) < CollapseRules.fallsAt(14, z - 1, TOTAL));
    }

    @Test
    void theThroneFallsBeforeTheDoorSide() {
        for (int x = 8; x <= 20; x++) {
            if (x >= 13 && x <= 15) continue;
            assertTrue(CollapseRules.fallsAt(x, 25, TOTAL) < CollapseRules.fallsAt(x, 5, TOTAL));
        }
    }

    @Test
    void rocksHitOnlyInsideTheirShadow() {
        assertTrue(CollapseRules.rockHits(0.5D, 0.0D, 0.6D));
        assertFalse(CollapseRules.rockHits(1.6D, 0.0D, 0.0D));
        assertFalse(CollapseRules.rockHits(0.0D, 6.0D, 0.0D));
    }
}
