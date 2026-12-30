package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LightningTimelineTest {
    @Test
    void eachNadarasCircleFiresEverySixteenTicksAfterTheFirstTen() {
        for (int i = 0; i < 5; i++) {
            int shots = 0;
            for (int age = 0; age <= LightningTimeline.NADARAS_TICKS; age++) if (LightningTimeline.fires(age, i)) shots++;
            assertTrue(shots >= 3 && shots <= 4, "círculo " + i + ": " + shots);
        }
        assertFalse(LightningTimeline.fires(0, 0));
        assertTrue(LightningTimeline.fires(16, 0));
        assertTrue(LightningTimeline.fires(12, 1));
    }

    @Test
    void aCircleIsFullyLitOnlyWhenItIsAboutToFire() {
        assertEquals(0.0F, LightningTimeline.glow(18, 0), 1.0E-4F);
        assertEquals(1.0F, LightningTimeline.glow(31.999F, 0), 1.0E-2F);
        assertTrue(LightningTimeline.glow(28, 0) < LightningTimeline.glow(30, 0));
    }

    @Test
    void theCirclesStandAroundTheMage() {
        for (int i = 0; i < 5; i++) {
            double[] c = LightningTimeline.circle(i, 5, 123.5D);
            assertEquals(2.6D, Math.hypot(c[0], c[2]), 1.0E-6D);
            assertTrue(c[1] >= 1.0D && c[1] <= 2.2D);
        }
    }

    @Test
    void theSalimGrowsInTheHandUpToTheSizeItFliesWith() {
        assertTrue(LightningTimeline.salim(0.0F, 6.0D) < 0.3D);
        assertEquals(LightningTimeline.orb(true, 6.0D), LightningTimeline.salim(1.0F, 6.0D), 1.0E-6D);
        assertEquals(0.3D, LightningTimeline.orb(false, 5.0D), 1.0E-6D);
    }

    @Test
    void theBoltFadesAndTheBurnStaysAWhile() {
        assertEquals(1.0F, LightningTimeline.beam(0), 1.0E-4F);
        assertEquals(0.0F, LightningTimeline.beam(LightningTimeline.BEAM_TICKS), 1.0E-4F);
        assertEquals(1.0F, LightningTimeline.burn(60), 1.0E-4F);
        assertEquals(0.0F, LightningTimeline.burn(LightningTimeline.BURN_TICKS), 1.0E-4F);
    }

    @Test
    void theSkyCircleOpensWithTheWarning() {
        assertEquals(1.2F, LightningTimeline.sky(0), 1.0E-4F);
        assertEquals(4.8F, LightningTimeline.sky(1), 1.0E-4F);
    }
}
