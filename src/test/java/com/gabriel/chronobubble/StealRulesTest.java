package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StealRulesTest {
    @Test
    void threeSecondsArePulsesOfHalfASecond() {
        assertEquals(6, StealRules.pulsesFor(60));
        assertEquals(1, StealRules.pulsesFor(3));
    }

    @Test
    void sharesAddUpToTheTotal() {
        for (int total : new int[] { 0, 1, 7, 20, 23, 100 }) {
            int left = total, pulses = StealRules.pulsesFor(60), sum = 0;
            while (pulses > 0) {
                int s = StealRules.share(left, pulses);
                sum += s;
                left -= s;
                pulses--;
            }
            assertEquals(total, sum, "total " + total);
        }
    }

    @Test
    void drainIsHalfTheHealthWithACap() {
        assertEquals(5.0F, StealRules.drain(10.0F, 0.5F, 10.0F), 1e-4F);
        assertEquals(10.0F, StealRules.drain(40.0F, 0.5F, 10.0F), 1e-4F);
        assertEquals(0.0F, StealRules.drain(0.0F, 0.5F, 10.0F), 1e-4F);
        assertEquals(20, StealRules.timeFor(10.0F, 2.0F));
    }
}
