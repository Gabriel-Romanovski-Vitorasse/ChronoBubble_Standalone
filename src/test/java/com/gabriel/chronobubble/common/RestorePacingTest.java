package com.gabriel.chronobubble.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RestorePacingTest {
    @Test
    void spreadsBlocksOverTheTicks() {
        assertEquals(1, RestorePacing.perTick(0, 40));
        assertEquals(1, RestorePacing.perTick(40, 40));
        assertEquals(3, RestorePacing.perTick(81, 40));
        assertEquals(5, RestorePacing.perTick(5, 0));
    }

    @Test
    void neverOverwritesAPlacedBlock() {
        assertTrue(RestorePacing.canRestore(true, false));
        assertTrue(RestorePacing.canRestore(false, true));
        assertFalse(RestorePacing.canRestore(false, false));
    }

    @Test
    void unloadedChunkWaitsInsteadOfLosingTheBlock() {
        assertEquals(RestorePacing.Decision.WAIT, RestorePacing.decide(false, true, false, false));
    }

    @Test
    void entityInsideTheBlockWaits() {
        assertEquals(RestorePacing.Decision.WAIT, RestorePacing.decide(true, true, false, true));
    }

    @Test
    void occupiedSpotIsSkippedAndFreeSpotRestored() {
        assertEquals(RestorePacing.Decision.SKIP, RestorePacing.decide(true, false, false, false));
        assertEquals(RestorePacing.Decision.RESTORE, RestorePacing.decide(true, true, false, false));
        assertEquals(RestorePacing.Decision.RESTORE, RestorePacing.decide(true, false, true, false));
    }
}
