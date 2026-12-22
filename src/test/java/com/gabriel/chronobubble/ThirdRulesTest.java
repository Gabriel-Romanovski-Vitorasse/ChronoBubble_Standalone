package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThirdRulesTest {
    @Test
    void entityLivesUntilItsEnd() {
        assertTrue(ThirdRules.alive(99, 100));
        assertFalse(ThirdRules.alive(100, 100));
    }

    @Test
    void deleteNeedsTheEntityAndAFragment() {
        assertTrue(ThirdRules.canDelete(true, 1));
        assertFalse(ThirdRules.canDelete(true, 0));
        assertFalse(ThirdRules.canDelete(false, 9));
    }

    @Test
    void moreFragmentsHitHarder() {
        assertEquals(20.0, ThirdRules.deleteDamage(20, 4, 1), 1e-9);
        assertEquals(52.0, ThirdRules.deleteDamage(20, 4, 9), 1e-9);
        assertEquals(0.0, ThirdRules.deleteDamage(20, 4, 0), 1e-9);
    }

    @Test
    void sphereGrowsWithFragmentsUpToTheCap() {
        assertEquals(3.0, ThirdRules.deleteRadius(3, 0.5, 7.5, 1), 1e-9);
        assertEquals(7.0, ThirdRules.deleteRadius(3, 0.5, 7.5, 9), 1e-9);
        assertEquals(7.5, ThirdRules.deleteRadius(3, 2, 7.5, 9), 1e-9);
    }

    @Test
    void deleteNeedsTheEntityToOutlastTheOrb() {
        assertTrue(ThirdRules.outlasts(100, 200, 24));
        assertFalse(ThirdRules.outlasts(180, 200, 24));   // some antes do orbe chegar: nada é gasto
        assertFalse(ThirdRules.outlasts(176, 200, 24));
    }

    @Test
    void onlyARealEraseShowsTheBlast() {
        assertTrue(ThirdRules.showsBlast(Payloads.SpatialThird.ERASED));
        assertFalse(ThirdRules.showsBlast(Payloads.SpatialThird.END));
    }
}
