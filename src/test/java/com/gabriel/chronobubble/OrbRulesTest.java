package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class OrbRulesTest {
    @Test
    void orbsAreSharedRoundRobin() {
        assertArrayEquals(new int[] { 0, 1, 2, 0, 1 }, OrbRules.assign(5, 3));
        assertArrayEquals(new int[] { -1, -1 }, OrbRules.assign(2, 0));
    }

    @Test
    void steeringTurnsAtMostTheLimitAndKeepsSpeed() {
        double[] v = OrbRules.steer(new double[] { 1, 0, 0 }, new double[] { 0, 0, 5 }, Math.toRadians(30));
        assertEquals(1.0, Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]), 1e-9);
        assertEquals(Math.cos(Math.toRadians(30)), v[0], 1e-9);
        assertArrayEquals(new double[] { 0, 0, 2 }, OrbRules.steer(new double[] { 2, 0, 0 }, new double[] { 0, 0, 1 }, Math.PI), 1e-9);
        assertArrayEquals(new double[] { 1, 0, 0 }, OrbRules.steer(new double[] { 1, 0, 0 }, new double[] { 0, 0, 0 }, 1.0), 1e-9);
    }

    @Test
    void steeringStraightBackStillTurns() {
        double[] v = OrbRules.steer(new double[] { 1, 0, 0 }, new double[] { -1, 0, 0 }, Math.toRadians(20));
        assertEquals(Math.cos(Math.toRadians(20)), v[0], 1e-9);
        assertEquals(1.0, Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]), 1e-9);
    }
}
