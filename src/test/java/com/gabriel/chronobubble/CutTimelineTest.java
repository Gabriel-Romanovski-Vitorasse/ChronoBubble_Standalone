package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CutTimelineTest {
    @Test
    void riftOpensAtTheSnapAndNarrowsWhileClosing() {
        assertEquals(0F, CutTimeline.width(0F), 1e-6F);
        assertEquals(0.5F, CutTimeline.width(CutTimeline.SNAP / 2F), 1e-6F);
        assertEquals(1F, CutTimeline.width(CutTimeline.SNAP), 1e-6F);
        assertEquals(1F, CutTimeline.width(CutTimeline.OPEN_END - 0.1F), 1e-6F);
        assertEquals(0.85F, CutTimeline.width(CutTimeline.OPEN_END + 1F), 1e-6F);
    }

    @Test
    void riftZipsClosedFromTheEndsToTheCenter() {
        assertEquals(1F, CutTimeline.extent(0F), 1e-6F);
        assertEquals(1F, CutTimeline.extent(CutTimeline.OPEN_END), 1e-6F);
        assertEquals(0.5F, CutTimeline.extent((CutTimeline.OPEN_END + CutTimeline.CLOSE_END) / 2F), 1e-6F);
        assertEquals(0F, CutTimeline.extent(CutTimeline.CLOSE_END), 1e-6F);
        assertEquals(0F, CutTimeline.extent(CutTimeline.TOTAL), 1e-6F);
    }

    @Test
    void flashAndShearOnlyRightAfterTheSnap() {
        assertEquals(1F, CutTimeline.flash(0F), 1e-6F);
        assertEquals(0F, CutTimeline.flash(CutTimeline.SNAP * 2F), 1e-6F);
        assertEquals(0F, CutTimeline.shear(0F), 1e-6F);
        assertTrue(CutTimeline.shear(CutTimeline.SHEAR_END / 2F) > 0.99F);
        assertEquals(0F, CutTimeline.shear(CutTimeline.SHEAR_END), 1e-6F);
        assertEquals(0F, CutTimeline.shear(CutTimeline.SHEAR_END + 5F), 1e-6F);
    }

    @Test
    void scarShowsWhileClosingThenFades() {
        assertEquals(0F, CutTimeline.scar(CutTimeline.OPEN_END - 1F), 1e-6F);
        assertEquals(1F, CutTimeline.scar(CutTimeline.OPEN_END + 1F), 1e-6F);
        assertEquals(1F, CutTimeline.scar(CutTimeline.CLOSE_END), 1e-6F);
        assertEquals(0F, CutTimeline.scar(CutTimeline.TOTAL), 1e-6F);
    }

    @Test
    void guideLineGrowsAndReachesTheEndBeforeTheSnap() {
        assertEquals(0F, CutTimeline.grow(0F), 1e-6F);
        assertEquals(1F, CutTimeline.grow(0.8F), 1e-6F);
        assertEquals(1F, CutTimeline.grow(1F), 1e-6F);
    }

    @Test
    void cutIsDueAfterTheWindup() {
        assertFalse(CutTimeline.due(104L, 100L, 5));
        assertTrue(CutTimeline.due(105L, 100L, 5));
        assertTrue(CutTimeline.due(100L, 100L, 0));
    }
}
