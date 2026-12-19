package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AntimagicRulesTest {
    @Test
    void comboOnlyInBlackFormAndInsideTheWindow() {
        assertTrue(AntimagicRules.isCombo(true, 100, 90, 10));
        assertFalse(AntimagicRules.isCombo(true, 100, 89, 10));
        assertFalse(AntimagicRules.isCombo(false, 100, 95, 10));
    }

    @Test
    void firstHitIsNeverACombo() {
        assertFalse(AntimagicRules.isCombo(true, 0, AntimagicRules.NEVER, 20));
        assertFalse(AntimagicRules.isCombo(true, 50, AntimagicRules.NEVER, 20));
    }

    @Test
    void comboMultiplierAddsTheBonus() {
        assertEquals(1.5F, AntimagicRules.comboMultiplier(0.5F), 1e-6F);
        assertEquals(1.0F, AntimagicRules.comboMultiplier(0.0F), 1e-6F);
    }

    @Test
    void demonMultiplierPicksBossOrCommon() {
        assertEquals(1.0F, AntimagicRules.demonMultiplier(false, false, 2.0F, 1.5F));
        assertEquals(1.0F, AntimagicRules.demonMultiplier(false, true, 2.0F, 1.5F));
        assertEquals(2.0F, AntimagicRules.demonMultiplier(true, false, 2.0F, 1.5F));
        assertEquals(1.5F, AntimagicRules.demonMultiplier(true, true, 2.0F, 1.5F));
    }

    @Test
    void energyStaysBetweenZeroAndMax() {
        assertEquals(130, AntimagicRules.clampEnergy(100, 30, 500));
        assertEquals(500, AntimagicRules.clampEnergy(490, 30, 500));
        assertEquals(0, AntimagicRules.clampEnergy(10, -30, 500));
        assertEquals(500, AntimagicRules.clampEnergy(500, 0, 500));
    }
}
