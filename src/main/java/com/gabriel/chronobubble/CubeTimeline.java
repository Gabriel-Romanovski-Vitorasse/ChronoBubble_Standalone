package com.gabriel.chronobubble;

/**
 * A linha do tempo das caixas do Sacrifício do Cubo (o poliedro e o cubo grande), em ticks desde o estalo: clarão,
 * as linhas que fatiam a caixa, os cubinhos sugados para o buraco (no poliedro, da ponta para a mão) e o ponto de luz.
 * Antes do estalo, a tensão: as arestas se traçando. Pura (sem Minecraft).
 */
public final class CubeTimeline {
    public static final int SNAP = 2, TOTAL = 28;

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

    /** Quando os cubinhos começam a se soltar e quando o buraco já engoliu todos. */
    public static final int SLICED = 7, HOLE_END = 20;

    /** Quanto das linhas que fatiam a caixa já se traçou. */
    public static float slices(float t) {
        return clamp((t - SNAP) / 3.0F);
    }

    /** O caminho de um cubinho até o buraco (0 no lugar, 1 engolido); {@code delay} de 0 a 1 é a vez dele. */
    public static float pull(float t, float delay) {
        float k = clamp((t - SLICED - delay * 5.0F) / 8.0F);
        return k * k;
    }

    /** O tamanho do buraco: abre depois do estalo e fecha no fim. */
    public static float hole(float t) {
        return clamp((t - SNAP) / 8.0F) * (1.0F - clamp((t - HOLE_END) / 3.0F));
    }

    /** O ponto de luz quando o buraco fecha. */
    public static float spark(float t) {
        return t <= HOLE_END ? 0.0F : clamp((t - HOLE_END) / 2.0F) * (1.0F - clamp((t - HOLE_END - 2) / (TOTAL - HOLE_END - 2)));
    }
}
