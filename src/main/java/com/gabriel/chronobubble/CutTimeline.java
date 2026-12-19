package com.gabriel.chronobubble;

/**
 * A linha do tempo do Corte Espacial, em ticks desde o estalo (o momento do dano). Antes do estalo vem a tensão
 * ({@code cut_windup} ticks: o fio-guia e as rachaduras); depois, o clarão, o espaço deslizando, a fenda aberta, o
 * fechamento em zíper (das pontas para o centro) e a cicatriz que some. Puro (sem Minecraft), para testar e para o
 * servidor e o cliente usarem os mesmos números.
 */
public final class CutTimeline {
    /** Ticks até a fenda abrir toda, até começar a fechar, até fechar e até a cicatriz sumir. */
    public static final int SNAP = 2, OPEN_END = 18, CLOSE_END = 32, TOTAL = 40;
    /** Ticks em que o espaço fica deslizado (os dois lados do corte desalinhados). */
    public static final int SHEAR_END = 14;

    private CutTimeline() {
    }

    private static float clamp(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    /** Largura da fenda (0 a 1): abre no estalo e afina um pouco quando começa a fechar. */
    public static float width(float t) {
        if (t >= OPEN_END) return 0.85F;
        return clamp(t / SNAP);
    }

    /** Quanto da fenda ainda existe (1 inteira, 0 fechada): fecha das pontas para o centro. */
    public static float extent(float t) {
        if (t <= OPEN_END) return 1.0F;
        return 1.0F - clamp((t - OPEN_END) / (CLOSE_END - OPEN_END));
    }

    /** O clarão do estalo (1 no estalo, some em 2 × SNAP). */
    public static float flash(float t) {
        return 1.0F - clamp(t / (SNAP * 2.0F));
    }

    /** Quanto o espaço está deslizado (sobe e volta a 0 em SHEAR_END). */
    public static float shear(float t) {
        if (t <= 0.0F || t >= SHEAR_END) return 0.0F;
        return (float) Math.sin(t / SHEAR_END * Math.PI);
    }

    /** A cicatriz: aparece quando a fenda começa a fechar e some até TOTAL. */
    public static float scar(float t) {
        if (t < OPEN_END) return 0.0F;
        if (t <= CLOSE_END) return 1.0F;
        return 1.0F - clamp((t - CLOSE_END) / (TOTAL - CLOSE_END));
    }

    /** Quanto do fio-guia já foi traçado na tensão ({@code k} de 0 a 1); chega ao fim antes do estalo. */
    public static float grow(float k) {
        return clamp(k * 1.25F);
    }

    /** O corte preparado em {@code castAt} já deve estalar? */
    public static boolean due(long now, long castAt, int windup) {
        return now - castAt >= windup;
    }
}
