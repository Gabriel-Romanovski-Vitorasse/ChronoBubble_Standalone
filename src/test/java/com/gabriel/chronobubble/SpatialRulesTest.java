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

    @Test
    void hittingMoreEnemiesGivesMoreFragments() {
        assertEquals(0, SpatialRules.fragmentsFor(0));
        assertEquals(1, SpatialRules.fragmentsFor(1));
        assertEquals(2, SpatialRules.fragmentsFor(2));
        assertEquals(2, SpatialRules.fragmentsFor(3));
        assertEquals(3, SpatialRules.fragmentsFor(4));
        assertEquals(3, SpatialRules.fragmentsFor(20));
    }

    @Test
    void theBarrierHoldsUpToItsLimit() {
        assertEquals(0.0F, SpatialRules.throughBarrier(4.0F, 10.0F), 1e-6F);
        assertEquals(0.0F, SpatialRules.throughBarrier(10.0F, 10.0F), 1e-6F);
        assertEquals(3.5F, SpatialRules.throughBarrier(13.5F, 10.0F), 1e-6F);
    }

    @Test
    void aCrackBelongsToOneMageAndRunsOut() {
        CrackBook<String> book = new CrackBook<>();
        book.crack("a", "zumbi", 100);
        assertTrue(book.has("a", "zumbi", 99));
        assertFalse(book.has("a", "zumbi", 100));
        assertFalse(book.has("b", "zumbi", 50));
        book.crack("a", "zumbi", 180);                       // outro corte renova
        assertTrue(book.has("a", "zumbi", 150));
        assertTrue(book.take("a", "zumbi", 150));            // o Foco gasta
        assertFalse(book.take("a", "zumbi", 150));
        book.crack("a", "vaca", 100);
        book.crack("b", "vaca", 100);
        book.forgetOwner("a");
        assertFalse(book.has("a", "vaca", 1));
        assertTrue(book.has("b", "vaca", 1));
        book.heal("vaca");
        assertFalse(book.has("b", "vaca", 1));
        book.crack("a", "vaca", 10);
        book.expire(10);
        assertEquals(0, book.size());
        book.crack("a", "vaca", 100);
        book.crack("b", "vaca", 100);
        book.keepOwners("b"::equals);                        // "a" morreu ou trocou de magia
        assertFalse(book.has("a", "vaca", 1));
        assertTrue(book.has("b", "vaca", 1));
    }

    @Test
    void theSequenceStopsInFrontOfTheTarget() {
        double[] reach = { 1.0, 2.0, 3.0 };
        assertEquals(3, SpatialRules.stepsBefore(reach, Double.POSITIVE_INFINITY, 0.3));   // ninguém na frente
        assertEquals(3, SpatialRules.stepsBefore(reach, 4.8, 0.3));                         // longe: passo inteiro
        assertEquals(2, SpatialRules.stepsBefore(reach, 4.7, 0.3));
        assertEquals(1, SpatialRules.stepsBefore(reach, 2.9, 0.3));
        assertEquals(0, SpatialRules.stepsBefore(reach, 1.0, 0.3));                         // já está na frente dele: não anda
        assertEquals(0, SpatialRules.stepsBefore(reach, -0.2, 0.3));
    }
}
