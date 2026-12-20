package com.gabriel.chronobubble.common;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Uma lista compacta de blocos (posição e estado), para guardar muitos blocos apagados sem um objeto por bloco: as
 * posições num {@code long[]} (mesmo layout do {@code BlockPos.asLong}) e os estados numa paleta (cada estado
 * distinto guardado uma vez; cada bloco guarda só o índice, em {@code byte} até 256 estados e {@code short} depois).
 * Os estados do jogo são únicos, então a paleta compara por {@code ==}. Pura (sem Minecraft).
 */
public final class PackedBlocks<S> {
    private static final int X_BITS = 26, Z_BITS = 26, Y_BITS = 12;
    private static final long X_MASK = (1L << X_BITS) - 1, Y_MASK = (1L << Y_BITS) - 1, Z_MASK = (1L << Z_BITS) - 1;

    private long[] positions = new long[16];
    private byte[] small = new byte[16];
    private short[] large;
    private final List<S> palette = new ArrayList<>();
    private int size;

    public static long pack(int x, int y, int z) {
        return ((x & X_MASK) << (Y_BITS + Z_BITS)) | ((z & Z_MASK) << Y_BITS) | (y & Y_MASK);
    }

    public static int unpackX(long p) {
        return (int) (p << (64 - X_BITS - Y_BITS - Z_BITS) >> (64 - X_BITS));
    }

    public static int unpackY(long p) {
        return (int) (p << (64 - Y_BITS) >> (64 - Y_BITS));
    }

    public static int unpackZ(long p) {
        return (int) (p << (64 - Z_BITS - Y_BITS) >> (64 - Z_BITS));
    }

    public void add(int x, int y, int z, S state) {
        if (size == positions.length) {
            positions = Arrays.copyOf(positions, size * 2);
            if (large == null) small = Arrays.copyOf(small, size * 2);
            else large = Arrays.copyOf(large, size * 2);
        }
        int index = paletteIndex(state);
        positions[size] = pack(x, y, z);
        if (large == null && index > 255) {
            large = new short[positions.length];
            for (int i = 0; i < size; i++) large[i] = (short) (small[i] & 0xFF);
            small = null;
        }
        if (large == null) small[size] = (byte) index;
        else large[size] = (short) index;
        size++;
    }

    private int paletteIndex(S state) {
        for (int i = 0; i < palette.size(); i++) if (palette.get(i) == state) return i;
        palette.add(state);
        return palette.size() - 1;
    }

    public int size() {
        return size;
    }

    public int paletteSize() {
        return palette.size();
    }

    public long pos(int i) {
        return positions[i];
    }

    public int x(int i) {
        return unpackX(positions[i]);
    }

    public int y(int i) {
        return unpackY(positions[i]);
    }

    public int z(int i) {
        return unpackZ(positions[i]);
    }

    public S state(int i) {
        return palette.get(large == null ? small[i] & 0xFF : large[i] & 0xFFFF);
    }
}
