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
}
