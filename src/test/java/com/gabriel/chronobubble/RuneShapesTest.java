package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RuneShapesTest {
    @Test
    void dozeRunasDentroDaCaixaENenhumaVazia() {
        assertEquals(12, RuneShapes.COUNT);
        for (int k = 0; k < RuneShapes.COUNT; k++) {
            double[][][] rune = RuneShapes.get(k);
            assertTrue(rune.length > 0);
            for (double[][] line : rune) {
                assertTrue(line.length > 0);
                for (double[] p : line) assertTrue(Math.abs(p[0]) <= 1.0D && Math.abs(p[1]) <= 1.0D, "runa " + k);
            }
        }
    }

    @Test
    void qualquerNumeroEscolheUmaRuna() {
        assertSame(RuneShapes.get(0), RuneShapes.get(12));
        assertSame(RuneShapes.get(11), RuneShapes.get(-1));
    }
}
