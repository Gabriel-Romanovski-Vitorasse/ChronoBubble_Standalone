package com.gabriel.chronobubble.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class PackedBlocksTest {
    @Test
    void packRoundTripsNegativeAndHighCoordinates() {
        long p = PackedBlocks.pack(-30_000_000, -64, 29_999_999);
        assertEquals(-30_000_000, PackedBlocks.unpackX(p));
        assertEquals(-64, PackedBlocks.unpackY(p));
        assertEquals(29_999_999, PackedBlocks.unpackZ(p));
        assertEquals(2047, PackedBlocks.unpackY(PackedBlocks.pack(0, 2047, 0)));
        assertEquals(-2048, PackedBlocks.unpackY(PackedBlocks.pack(0, -2048, 0)));
    }

    @Test
    void packMatchesMinecraftLayout() {
        // BlockPos.asLong: x nos 26 bits de cima, z nos 26 do meio, y nos 12 de baixo
        assertEquals((1L << 38) | (3L << 12) | 2L, PackedBlocks.pack(1, 2, 3));
    }

    @Test
    void statesShareOnePaletteEntry() {
        PackedBlocks<String> b = new PackedBlocks<>();
        String stone = "stone", dirt = "dirt";
        for (int i = 0; i < 135; i++) b.add(i, 64, 0, i % 3 == 0 ? dirt : stone);
        assertEquals(135, b.size());
        assertEquals(2, b.paletteSize());
        assertSame(dirt, b.state(0));
        assertSame(stone, b.state(1));
        assertEquals(134, b.x(134));
        assertEquals(64, b.y(134));
        assertEquals(PackedBlocks.pack(134, 64, 0), b.pos(134));
    }

    @Test
    void paletteGrowsPast256States() {
        PackedBlocks<Integer> b = new PackedBlocks<>();
        Integer[] states = new Integer[300];
        for (int i = 0; i < 300; i++) {
            states[i] = Integer.valueOf(i + 1000);
            b.add(i, 0, 0, states[i]);
        }
        assertSame(states[0], b.state(0));
        assertSame(states[299], b.state(299));
        assertEquals(300, b.paletteSize());
    }
}
