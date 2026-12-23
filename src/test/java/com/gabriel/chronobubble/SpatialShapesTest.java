package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SpatialShapesTest {
    @Test
    void straightLineVisitsEachBlockOnce() {
        assertArrayEquals(new int[][] { { 0, 0, 0 }, { 1, 0, 0 }, { 2, 0, 0 }, { 3, 0, 0 } },
                SpatialShapes.line(0.5, 0.5, 0.5, 1, 0, 0, 3));
        assertEquals(1, SpatialShapes.line(0.5, 0.5, 0.5, 0, 0, 1, 0.2).length);
    }

    @Test
    void diagonalLineIsContiguous() {
        int[][] d = SpatialShapes.line(0.5, 0.5, 0.5, 1, 1, 0, 3);
        for (int i = 1; i < d.length; i++) {
            assertEquals(1, Math.abs(d[i][0] - d[i - 1][0]) + Math.abs(d[i][1] - d[i - 1][1]) + Math.abs(d[i][2] - d[i - 1][2]));
        }
    }

    @Test
    void negativeCoordinatesFloorCorrectly() {
        assertArrayEquals(new int[][] { { -1, 0, 0 }, { -2, 0, 0 } }, SpatialShapes.line(-0.5, 0.5, 0.5, -1, 0, 0, 1));
    }

    @Test
    void stepStopsBeforeTheFirstBlockedSpot() {
        assertEquals(3, SpatialShapes.stepDistance(new boolean[] { true, true, true, false }, 10));
        assertEquals(0, SpatialShapes.stepDistance(new boolean[] { false, true }, 10));
        assertEquals(2, SpatialShapes.stepDistance(new boolean[] { true, true, true }, 2));
        assertEquals(0, SpatialShapes.stepDistance(new boolean[0], 10));
    }

    @Test
    void bodyCellsCoverTheWholeBox() {
        assertArrayEquals(new int[] { 64, 66 }, SpatialShapes.bodyCells(64.9375, 1.8));   // em cima de um caminho: a cabeça chega no 66
        assertArrayEquals(new int[] { 65, 66 }, SpatialShapes.bodyCells(65.0, 1.8));
        assertArrayEquals(new int[] { -3, -2 }, SpatialShapes.bodyCells(-3.0, 1.8));
    }

    @Test
    void cubeHasSizeCubedBlocksAroundTheCenter() {
        assertEquals(27, SpatialShapes.cube(0, 64, 0, 3).length);
        assertEquals(125, SpatialShapes.cube(0, 64, 0, 5).length);
        assertEquals(27, SpatialShapes.cube(0, 64, 0, 4).length);
        assertArrayEquals(new int[] { -1, 63, -1 }, SpatialShapes.cube(0, 64, 0, 3)[0]);
        assertArrayEquals(new int[] { 1, 65, 1 }, SpatialShapes.cube(0, 64, 0, 3)[26]);
        assertEquals(1, SpatialShapes.cube(5, 5, 5, 0).length);
    }

    @Test
    void prismAlongXHas135BlocksInFrontOfTheOrigin() {
        int[][] b = SpatialShapes.prism(0.5, 64.5, 0.5, 1, 0, 0, 3, 3, 15);
        assertEquals(135, b.length);
        assertEquals(0, b[0][0]);
        for (int[] c : b) {
            assertTrue(c[0] >= 0 && c[0] <= 14);
            assertTrue(c[1] >= 63 && c[1] <= 65);
            assertTrue(c[2] >= -1 && c[2] <= 1);
        }
    }

    @Test
    void diagonalPrismHasNoDuplicatesAndIsSortedByDistance() {
        int[][] b = SpatialShapes.prism(0.5, 64.5, 0.5, 1, 0.4, 1, 3, 3, 15);
        assertEquals(b.length, java.util.Arrays.stream(b).map(java.util.Arrays::toString).distinct().count());
        assertTrue(b.length > 110 && b.length < 160, "blocos: " + b.length);
        double len = Math.sqrt(1 + 0.16 + 1), prev = -1;
        for (int[] c : b) {
            double along = ((c[0] + 0.5 - 0.5) + (c[1] + 0.5 - 64.5) * 0.4 + (c[2] + 0.5 - 0.5)) / len;
            assertTrue(along >= prev - 1e-9);
            prev = along;
        }
    }

    @Test
    void verticalPrismStillHasTheFullSection() {
        assertEquals(135, SpatialShapes.prism(0.5, 64.5, 0.5, 0, -1, 0, 3, 3, 15).length);
    }

    @Test
    void castersColumnIsNeverErased() {
        // olhando reto para baixo: a coluna sob o mago (caixa 0.2..0.8) fica; o resto do poço sai
        int[][] all = SpatialShapes.prism(0.5, 64.62, 0.5, 0, -1, 0, 3, 3, 15);          // origem = olho + direção
        int[][] kept = SpatialShapes.outsideColumn(all, 0.2, 0.2, 0.8, 0.8, 65.8);
        assertEquals(all.length - 15, kept.length);
        for (int[] b : kept) assertTrue(!(b[0] == 0 && b[2] == 0), "bloco na coluna do mago: " + java.util.Arrays.toString(b));
        // na horizontal nada muda (o poliedro começa à frente do mago)
        int[][] flat = SpatialShapes.prism(1.5, 65.62, 0.5, 1, 0, 0, 3, 3, 15);
        assertEquals(flat.length, SpatialShapes.outsideColumn(flat, 0.2, 0.2, 0.8, 0.8, 65.8).length);
        // um mago entre dois blocos (x de 0.7 a 1.3) protege as duas colunas
        assertEquals(all.length - 30, SpatialShapes.outsideColumn(all, 0.7, 0.2, 1.3, 0.8, 65.8).length);
    }

    @Test
    void sphereKeepsBlocksWithinTheRadius() {
        assertEquals(1, SpatialShapes.sphere(0, 0, 0, 0.5).length);
        assertEquals(7, SpatialShapes.sphere(0, 0, 0, 1).length);
        java.util.Set<String> cells = new java.util.HashSet<>();
        for (int[] c : SpatialShapes.sphere(0, 0, 0, 3)) {
            assertTrue(c[0] * c[0] + c[1] * c[1] + c[2] * c[2] <= 9);
            cells.add(c[0] + "," + c[1] + "," + c[2]);
        }
        for (String c : cells) {
            String[] v = c.split(",");
            assertTrue(cells.contains((-Integer.parseInt(v[0])) + "," + v[1] + "," + v[2]));
        }
    }

    @Test
    void blocoAceitaTamanhoParEChegaA512() {
        for (int size : new int[] { 5, 6, 7, 8 }) {
            int[][] b = SpatialShapes.block(10, 64, -3, size);
            java.util.Set<String> unique = new java.util.HashSet<>();
            for (int[] p : b) {
                unique.add(p[0] + "," + p[1] + "," + p[2]);
                org.junit.jupiter.api.Assertions.assertTrue(p[0] >= 10 - size / 2 && p[0] < 10 - size / 2 + size);
                org.junit.jupiter.api.Assertions.assertTrue(p[1] >= 64 - size / 2 && p[1] < 64 - size / 2 + size);
            }
            org.junit.jupiter.api.Assertions.assertEquals(size * size * size, b.length);
            org.junit.jupiter.api.Assertions.assertEquals(b.length, unique.size());
        }
    }

    @Test
    void poliedroDoCirculoTemOVolumeCerto() {
        for (int length : new int[] { 16, 24, 32 }) {
            org.junit.jupiter.api.Assertions.assertEquals(16 * length, SpatialShapes.prism(0, 64, 0, 0, 0, 1, 4, 4, length).length);
        }
    }
}
