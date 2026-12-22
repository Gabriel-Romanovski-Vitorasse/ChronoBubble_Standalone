package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkRulesTest {
    @Test
    void marksAreLimitedAndFullListIsRefused() {
        assertTrue(MarkRules.canAdd(0, 3));
        assertTrue(MarkRules.canAdd(2, 3));
        assertFalse(MarkRules.canAdd(3, 3));
    }

    @Test
    void selectionIsValidatedAndFollowsDeletes() {
        assertEquals(1, MarkRules.select(1, 3));
        assertEquals(-1, MarkRules.select(3, 3));
        assertEquals(-1, MarkRules.select(-2, 3));
        assertEquals(-1, MarkRules.afterDelete(1, 1));     // apagou o escolhido
        assertEquals(1, MarkRules.afterDelete(2, 0));      // apagou um antes: o escolhido desce
        assertEquals(0, MarkRules.afterDelete(0, 2));      // apagou um depois: nada muda
        assertEquals(-1, MarkRules.afterDelete(-1, 0));
    }

    @Test
    void portalStopsOpeningWhenTheCasterMovesGetsHurtOrSwitchesMagic() {
        assertTrue(MarkRules.keepsOpening(0.4, false, true, 1.5));
        assertFalse(MarkRules.keepsOpening(1.6, false, true, 1.5));
        assertFalse(MarkRules.keepsOpening(0.0, true, true, 1.5));
        assertFalse(MarkRules.keepsOpening(0.0, false, false, 1.5));
    }

    @Test
    void safeSpotNeedsTwoFreeBlocksStacked() {
        assertEquals(0, MarkRules.safeOffset(new boolean[] { true, true, false, false, false }, 3));
        assertEquals(2, MarkRules.safeOffset(new boolean[] { false, false, true, true, false }, 3));
        assertEquals(-1, MarkRules.safeOffset(new boolean[] { false, true, false, true, false }, 3));
        assertEquals(3, MarkRules.safeOffset(new boolean[] { false, false, false, true, true }, 3));
        assertEquals(-1, MarkRules.safeOffset(new boolean[] { true }, 3));
    }

    @Test
    void absorptionRunningOutIsNotDamage() {
        assertFalse(MarkRules.hurt(20.0F, 20.0F, 4.0F, 0.0F, false));
        assertTrue(MarkRules.hurt(20.0F, 20.0F, 4.0F, 1.0F, true));
        assertTrue(MarkRules.hurt(20.0F, 18.0F, 0.0F, 0.0F, false));
        assertFalse(MarkRules.hurt(18.0F, 20.0F, 0.0F, 0.0F, true));
    }
}
