package com.gabriel.chronobubble;

import com.gabriel.chronobubble.dungeon.DungeonRules;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DungeonRulesTest {
    @Test
    void keyShelfIsStableAndUsesEveryShelf() {
        Set<Integer> seen = new HashSet<>();
        for (long dungeon = 0; dungeon < 200; dungeon++) {
            int k = DungeonRules.keyShelf(42L, dungeon * 16, 4);
            assertTrue(k >= 0 && k < 4);
            assertEquals(k, DungeonRules.keyShelf(42L, dungeon * 16, 4));
            seen.add(k);
        }
        assertEquals(Set.of(0, 1, 2, 3), seen);
        assertEquals(0, DungeonRules.keyShelf(42L, 7L, 1));
    }

    @Test
    void sealOpensOnlyWithTheThreeDifferentStones() {
        assertTrue(DungeonRules.sealOpens(0b111, 3));
        assertFalse(DungeonRules.sealOpens(0b011, 3));
        assertFalse(DungeonRules.sealOpens(0, 3));
    }

    @Test
    void guardianIsLostOnlyAfterBeingMissingForAWhile() {
        assertFalse(DungeonRules.guardianLost(19));
        assertTrue(DungeonRules.guardianLost(20));
    }
}
