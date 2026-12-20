package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DominionRulesTest {
    @Test
    void barrierDrainNeverGoesNegative() {
        assertEquals(9.85F, DominionRules.drain(10F, 0.15F), 1e-5F);
        assertEquals(0F, DominionRules.drain(0.1F, 0.15F), 1e-6F);
        assertTrue(DominionRules.empty(0F, 0.15F));
        assertFalse(DominionRules.empty(0.2F, 0.15F));
    }

    @Test
    void onlyProjectilesComingAtTheCasterAreStopped() {
        double[] c = { 0, 64, 0 };
        assertTrue(DominionRules.approaching(new double[] { 2, 64, 0 }, new double[] { -1, 0, 0 }, c, 3));
        assertFalse(DominionRules.approaching(new double[] { 2, 64, 0 }, new double[] { 1, 0, 0 }, c, 3));   // indo embora
        assertFalse(DominionRules.approaching(new double[] { 5, 64, 0 }, new double[] { -1, 0, 0 }, c, 3));  // longe
        assertFalse(DominionRules.approaching(new double[] { 2, 64, 0 }, new double[] { 0, 0, 0 }, c, 3));   // parado
    }
}
