package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CubeTimelineTest {
    @Test
    void edgesAreDrawnBeforeTheSnap() {
        assertEquals(0F, CubeTimeline.edges(0F), 1e-6F);
        assertEquals(1F, CubeTimeline.edges(0.8F), 1e-6F);
        assertEquals(1F, CubeTimeline.edges(1F), 1e-6F);
    }

    @Test
    void flashCollapseAndShards() {
        assertEquals(1F, CubeTimeline.flash(0F), 1e-6F);
        assertEquals(0F, CubeTimeline.flash(CubeTimeline.SNAP * 2F), 1e-6F);
        assertEquals(0F, CubeTimeline.collapse(CubeTimeline.HOLD_END), 1e-6F);
        assertEquals(0.5F, CubeTimeline.collapse((CubeTimeline.HOLD_END + CubeTimeline.COLLAPSE_END) / 2F), 1e-6F);
        assertEquals(1F, CubeTimeline.collapse(CubeTimeline.COLLAPSE_END), 1e-6F);
        assertEquals(1F, CubeTimeline.shards(CubeTimeline.SNAP), 1e-6F);
        assertEquals(0F, CubeTimeline.shards(CubeTimeline.TOTAL), 1e-6F);
    }
}
