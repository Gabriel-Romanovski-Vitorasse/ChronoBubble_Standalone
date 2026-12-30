package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import java.util.function.IntToDoubleFunction;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LightningAmpTest {
    @Test
    void dischargeGrowsFromTheConfig() {
        same(s -> LightningAmp.boltRange(s, 24), 24, 28, 32, 36);
        same(s -> LightningAmp.boltDamage(s, 6), 6, 7, 9, 11);
        same(s -> LightningAmp.homing(s), 1, 2, 3, 4);
        same(s -> LightningAmp.skyDamage(s, 10), 10, 12, 14, 17);
        same(s -> LightningAmp.skyRadius(s, 2.5), 2.5, 3, 3.5, 4.5);
    }

    @Test
    void circleJumpsAlsoWorkOnTargetsWithoutTheMark() {
        same(s -> LightningAmp.jumps(s, true, 2), 2, 3, 4, 5);
        same(s -> LightningAmp.jumps(s, false, 2), 0, 1, 2, 3);
        same(s -> LightningAmp.jumps(s, true, 0), 0, 0, 0, 0);              // desligado na config continua desligado
    }

    @Test
    void stepsAndRicochets() {
        same(s -> LightningAmp.freeDashes(s, false), 0, 1, 2, 3);
        same(s -> LightningAmp.freeDashes(s, true), 1, 2, 3, 4);            // o dash duplo já tinha um
        same(LightningAmp::ricochets, 0, 1, 2, 3);
    }

    @Test
    void orbsAndSalim() {
        same(s -> LightningAmp.pull(s, 5), 5, 6, 7, 8);
        same(s -> LightningAmp.barrage(s, 5), 5, 6, 7, 9);
        same(s -> LightningAmp.salimDamage(s, 18), 18, 21, 24, 28);
        same(s -> LightningAmp.salimRadius(s, 6), 6, 7, 8, 9);
    }

    @Test
    void stormAndToggles() {
        same(s -> LightningAmp.stormBolts(s, 6), 6, 8, 10, 12);
        same(s -> LightningAmp.stormRadius(s, 8), 8, 9, 10, 12);
        same(s -> LightningAmp.circles(s, 5), 5, 6, 7, 8);
        same(s -> LightningAmp.punch(s, 3), 3, 4, 5, 6);
        same(s -> LightningAmp.field(s, 5), 5, 6, 7, 8);
    }

    @Test
    void naturePaysTheChargeToo() {
        same(s -> ManaMethodRules.chargeCost(30, s), 30, 20, 10, 0);
        same(s -> ManaMethodRules.chargeCost(10, s), 10, 7, 3, 0);
        assertEquals(0, ManaMethodRules.chargeCost(0, 1));
    }

    private static void same(IntToDoubleFunction f, double... want) {
        assertArrayEquals(want, IntStream.range(0, 4).mapToDouble(f).toArray(), 1e-9);
    }
}
