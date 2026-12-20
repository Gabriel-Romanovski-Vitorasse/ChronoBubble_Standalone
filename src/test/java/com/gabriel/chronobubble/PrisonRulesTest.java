package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class PrisonRulesTest {
    @Test
    void prisonerIsPulledBackInside() {
        double[] min = { 0, 64, 0 }, max = { 3, 67, 3 };
        assertArrayEquals(new double[] { 2.7, 64, 1.5 }, PrisonRules.clamp(new double[] { 9, 64, 1.5 }, min, max, 0.3, 1.8), 1e-9);
        assertArrayEquals(new double[] { 1.5, 65.2, 1.5 }, PrisonRules.clamp(new double[] { 1.5, 70, 1.5 }, min, max, 0.3, 1.8), 1e-9);
        assertArrayEquals(new double[] { 1.5, 64, 1.5 }, PrisonRules.clamp(new double[] { 1.5, 64, 1.5 }, min, max, 0.3, 1.8), 1e-9);
        assertArrayEquals(new double[] { 1.5, 64, 1.5 }, PrisonRules.clamp(new double[] { 9, 64, 9 }, min, max, 2.0, 1.8), 1e-9);
    }

    @org.junit.jupiter.api.Test
    void prisonWallBouncesArrowsAndTridentsAndStopsTheRest() {
        org.junit.jupiter.api.Assertions.assertEquals(PrisonRules.Wall.BOUNCE, PrisonRules.wall(true, 2.0));
        org.junit.jupiter.api.Assertions.assertEquals(PrisonRules.Wall.IGNORE, PrisonRules.wall(true, 0.01));   // flecha parada/cravada
        org.junit.jupiter.api.Assertions.assertEquals(PrisonRules.Wall.IGNORE, PrisonRules.wall(false, 0.0));
        org.junit.jupiter.api.Assertions.assertEquals(PrisonRules.Wall.DISCARD, PrisonRules.wall(false, 1.0));  // bola de neve, pérola, fogo
    }
}
