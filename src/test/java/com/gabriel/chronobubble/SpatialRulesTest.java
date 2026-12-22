package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpatialRulesTest {
    @Test
    void blendArmorMixesRawAndArmoredDamage() {
        assertEquals(10F, SpatialRules.blendArmor(10F, 4F, 1F), 1e-6F);
        assertEquals(4F, SpatialRules.blendArmor(10F, 4F, 0F), 1e-6F);
        assertEquals(7F, SpatialRules.blendArmor(10F, 4F, 0.5F), 1e-6F);
        assertEquals(10F, SpatialRules.blendArmor(10F, 4F, 3F), 1e-6F);
        assertEquals(4F, SpatialRules.blendArmor(10F, 4F, -1F), 1e-6F);
    }

    @Test
    void sequenceGetsExtraCutsFromFragments() {
        assertEquals(3, SpatialRules.sequenceCuts(0, 3, 3));
        assertEquals(5, SpatialRules.sequenceCuts(2, 3, 3));
        assertEquals(6, SpatialRules.sequenceCuts(9, 3, 3));
        assertEquals(3, SpatialRules.sequenceCuts(-1, 3, 3));
    }

    @Test
    void fragmentsStopAtMax() {
        assertEquals(9, SpatialRules.fragmentsAfterHit(9, 9));
        assertEquals(1, SpatialRules.fragmentsAfterHit(0, 9));
    }

    @Test
    void fragmentsDecayOnlyOutOfCombatOnTheInterval() {
        assertFalse(SpatialRules.decays(100, 50, 160, 200));
        assertTrue(SpatialRules.decays(50 + 160 + 200, 50, 160, 200));
        assertFalse(SpatialRules.decays(50 + 160 + 199, 50, 160, 200));
        assertFalse(SpatialRules.decays(50 + 160, 50, 160, 200));
    }

    @Test
    void bigCubeNeedsFragments() {
        assertTrue(SpatialRules.canAffordFragments(3, 3));
        assertFalse(SpatialRules.canAffordFragments(2, 3));
        assertTrue(SpatialRules.canAffordFragments(0, 0));
    }

    @org.junit.jupiter.api.Test
    void wizardKingBonuses() {
        org.junit.jupiter.api.Assertions.assertEquals(12, SpatialRules.kingCooldown(16, true));
        org.junit.jupiter.api.Assertions.assertEquals(16, SpatialRules.kingCooldown(16, false));
        org.junit.jupiter.api.Assertions.assertEquals(15, SpatialRules.kingStep(10, true));
        org.junit.jupiter.api.Assertions.assertEquals(10, SpatialRules.kingStep(10, false));
        org.junit.jupiter.api.Assertions.assertEquals(1.5, SpatialRules.kingBarrier(3, true), 1e-9);
        org.junit.jupiter.api.Assertions.assertEquals(3.0, SpatialRules.kingBarrier(3, false), 1e-9);
        org.junit.jupiter.api.Assertions.assertEquals(900, SpatialRules.kingThird(600, true));
        org.junit.jupiter.api.Assertions.assertEquals(600, SpatialRules.kingThird(600, false));
    }
}
