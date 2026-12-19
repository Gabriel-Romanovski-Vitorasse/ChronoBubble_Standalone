package com.gabriel.chronobubble.client;

import java.util.HashMap;
import java.util.Map;

/** Lado do cliente da Magia Espacial: os Fragmentos de Espaço de cada mago (HUD e órbita) e os efeitos dos cortes. */
final class ClientSpatialFx {
    private static final Map<Integer, int[]> FRAGMENTS = new HashMap<>();

    private ClientSpatialFx() {
    }

    static void setFragments(int entity, int count, int max) {
        if (count <= 0) FRAGMENTS.remove(entity);
        else FRAGMENTS.put(entity, new int[] { count, max });
    }

    static int fragmentsOf(int entity) {
        int[] f = FRAGMENTS.get(entity);
        return f == null ? 0 : f[0];
    }

    /** O máximo que o servidor avisou (0 se ainda não avisou). */
    static int maxOf(int entity) {
        int[] f = FRAGMENTS.get(entity);
        return f == null ? 0 : f[1];
    }

    static void clear() {
        FRAGMENTS.clear();
    }
}
