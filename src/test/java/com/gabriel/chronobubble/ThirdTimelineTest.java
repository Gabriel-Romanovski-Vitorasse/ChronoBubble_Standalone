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

    @Test
    void theFistLandsExactlyWhenTheWarningEnds() {
        for (int warn : new int[] { 6, 10, 20, 40 }) {
            assertEquals(0.0F, ThirdTimeline.raise(0, warn), 1e-6);
            assertEquals(1.0F, ThirdTimeline.raise(warn - 3, warn), 1e-6);       // já está no alto quando começa a cair
            assertEquals(0.0F, ThirdTimeline.fall(warn - 3, warn), 1e-6);
            assertTrue(ThirdTimeline.fall(warn - 1, warn) < 1.0F);
            assertEquals(1.0F, ThirdTimeline.fall(warn, warn), 1e-6);
            assertEquals(0.0F, ThirdTimeline.back(warn + 7, warn), 1e-6);        // um instante no chão
            assertEquals(1.0F, ThirdTimeline.back(warn + ThirdTimeline.RETURN, warn), 1e-6);
        }
    }

    @Test
    void everyPartOfTheGiantIsInPlaceAtTheEnd() {
        for (float at : new float[] { 0.0F, 0.25F, 0.45F, 0.6F }) {
            assertEquals(1.0F, ThirdTimeline.away(0, at), 1e-6);                 // longe no começo
            assertEquals(0.0F, ThirdTimeline.away(ThirdTimeline.ASSEMBLE, at), 1e-6);
        }
        assertTrue(ThirdTimeline.away(9, 0.0F) < ThirdTimeline.away(9, 0.6F));   // a ponta chega antes do olho
    }
}
