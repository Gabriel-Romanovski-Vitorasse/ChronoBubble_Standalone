package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CubeTimelineTest {
    @Test
    void edgesAreDrawnBeforeTheSnap() {
        assertEquals(0F, CubeTimeline.edges(0F), 1e-6F);
        assertEquals(1F, CubeTimeline.edges(0.8F), 1e-6F);
        assertEquals(1F, CubeTimeline.edges(1F), 1e-6F);
    }

    @Test
    void flashFadesAfterTheSnap() {
        assertEquals(1F, CubeTimeline.flash(0F), 1e-6F);
        assertEquals(0F, CubeTimeline.flash(CubeTimeline.SNAP * 2F), 1e-6F);
    }

    @Test
    void everyCubeletIsSwallowedBeforeTheHoleCloses() {
        for (float delay = 0; delay <= 1.0F; delay += 0.25F) {
            assertEquals(0F, CubeTimeline.pull(CubeTimeline.SLICED, delay), 1e-6F);
            assertEquals(1F, CubeTimeline.pull(CubeTimeline.HOLE_END, delay), 1e-6F);
        }
        assertTrue(CubeTimeline.pull(12, 0F) > CubeTimeline.pull(12, 1F));
        assertEquals(0F, CubeTimeline.hole(CubeTimeline.SNAP), 1e-6F);
        assertEquals(1F, CubeTimeline.hole(CubeTimeline.HOLE_END), 1e-6F);
        assertEquals(0F, CubeTimeline.hole(CubeTimeline.TOTAL), 1e-6F);
        assertEquals(0F, CubeTimeline.spark(CubeTimeline.HOLE_END), 1e-6F);
        assertEquals(0F, CubeTimeline.spark(CubeTimeline.TOTAL), 1e-6F);
        assertTrue(CubeTimeline.spark(CubeTimeline.HOLE_END + 3) > 0.5F);
    }
}
