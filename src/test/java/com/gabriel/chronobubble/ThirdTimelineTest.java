package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThirdTimelineTest {
    @Test
    void cubesAssembleInTwentyTicks() {
        assertEquals(0.0F, ThirdTimeline.assemble(0), 1e-6);
        assertEquals(1.0F, ThirdTimeline.assemble(20), 1e-6);
        for (int t = 0; t < 25; t++) assertTrue(ThirdTimeline.assemble(t + 1) >= ThirdTimeline.assemble(t));
    }

    @Test
    void orbFliesDuringTheWindup() {
        assertEquals(0.0F, ThirdTimeline.orb(0, 24), 1e-6);
        assertEquals(1.0F, ThirdTimeline.orb(24, 24), 1e-6);
        assertEquals(1.0F, ThirdTimeline.orb(30, 24), 1e-6);
    }

    @Test
    void fadesInTheLastTwentyTicks() {
        assertEquals(1.0F, ThirdTimeline.fade(100), 1e-6);
        assertEquals(0.0F, ThirdTimeline.fade(0), 1e-6);
        assertEquals(0.5F, ThirdTimeline.fade(10), 1e-6);
    }
}
