package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CollisionRulesTest {
    @Test
    void distanceToSegmentClampsToTheEnds() {
        double[] a = { 0, 0, 0 }, b = { 10, 0, 0 };
        assertEquals(3.0, CollisionRules.segmentDistance(a, b, new double[] { 5, 3, 0 }), 1e-9);
        assertEquals(5.0, CollisionRules.segmentDistance(a, b, new double[] { -4, 3, 0 }), 1e-9);
        assertEquals(1.0, CollisionRules.segmentDistance(a, a, new double[] { 0, 1, 0 }), 1e-9);
    }

    @Test
    void onlyHostileMagesCollide() {
        assertTrue(CollisionRules.collides(0.5, 0.6, false, false));
        assertFalse(CollisionRules.collides(0.5, 0.6, true, false));     // o mesmo mago
        assertFalse(CollisionRules.collides(0.5, 0.6, false, true));     // aliado
        assertFalse(CollisionRules.collides(0.7, 0.6, false, false));    // longe
    }

    @Test
    void fastOrbsCrossingWithinATickStillMeet() {
        double[] a0 = { 0, 0, 0 }, a1 = { 3, 0, 0 }, b0 = { 3, 0, 0 }, b1 = { 0, 0, 0 };
        assertEquals(0.0D, CollisionRules.closest(a0, a1, b0, b1), 1.0E-9);
        assertEquals(2.0D, CollisionRules.closest(a0, a1, new double[] { 0, 2, 0 }, new double[] { 3, 2, 0 }), 1.0E-9);
        // passam pelo mesmo ponto em momentos diferentes: não se encontram
        assertTrue(CollisionRules.closest(a0, a1, new double[] { 3, 0, 0 }, new double[] { 6, 0, 0 }) > 2.9D);
    }
}
