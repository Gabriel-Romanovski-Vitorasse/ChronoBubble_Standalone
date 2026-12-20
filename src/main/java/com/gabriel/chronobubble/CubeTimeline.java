package com.gabriel.chronobubble;

/**
 * A linha do tempo das caixas do Sacrifício do Cubo (o poliedro e o cubo grande), em ticks desde o estalo: clarão,
 * a caixa de vidro com o vazio dentro, o fechamento (o poliedro da ponta para a mão, o cubo para o centro) e os cacos.
 * Antes do estalo, a tensão: as arestas se traçando. Pura (sem Minecraft).
 */
public final class CubeTimeline {
    public static final int SNAP = 2, HOLD_END = 10, COLLAPSE_END = 18, TOTAL = 26;

    private CubeTimeline() {
    }

    private static float clamp(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    /** Quanto das arestas já foi traçado na tensão ({@code k} de 0 a 1); completo em k = 0,8. */
    public static float edges(float k) {
        return clamp(k / 0.8F);
    }

    /** O clarão do estalo (1 no estalo, some em 2 × SNAP). */
    public static float flash(float t) {
        return 1.0F - clamp(t / (SNAP * 2.0F));
    }

    /** Quanto a caixa já se fechou (0 até HOLD_END, 1 em COLLAPSE_END). */
    public static float collapse(float t) {
        return clamp((t - HOLD_END) / (COLLAPSE_END - HOLD_END));
    }

    /** Força dos cacos (1 no estalo, some em TOTAL). */
    public static float shards(float t) {
        return 1.0F - clamp((t - SNAP) / (TOTAL - SNAP));
    }
}
