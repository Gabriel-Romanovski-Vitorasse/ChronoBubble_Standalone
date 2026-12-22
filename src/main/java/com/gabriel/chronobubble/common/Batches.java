package com.gabriel.chronobubble.common;

/** Divide {@code size} itens em lotes de no máximo {@code max} (pacotes com limite de tamanho). */
public final class Batches {
    private Batches() {
    }

    public static int[] split(int size, int max) {
        if (size <= 0) return new int[0];
        int n = (size + max - 1) / max;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = Math.min(max, size - i * max);
        return out;
    }
}
