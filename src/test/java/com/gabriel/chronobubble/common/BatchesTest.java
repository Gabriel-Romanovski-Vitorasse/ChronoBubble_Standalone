package com.gabriel.chronobubble.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class BatchesTest {
    @Test
    void splitsIntoBatchesUnderTheCap() {
        assertArrayEquals(new int[] { 512, 512, 176 }, Batches.split(1200, 512));
        assertArrayEquals(new int[] { 30 }, Batches.split(30, 512));
        assertArrayEquals(new int[] { 512 }, Batches.split(512, 512));
        assertArrayEquals(new int[0], Batches.split(0, 512));
    }
}
