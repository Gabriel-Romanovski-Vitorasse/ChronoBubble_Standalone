package com.gabriel.chronobubble;

/** A linha do tempo do Terço do Céu (pura): a montagem, o orbe do Apagar o Mundo e o sumiço no fim. */
public final class ThirdTimeline {
    public static final int ASSEMBLE = 20, FADE = 20;

    private ThirdTimeline() {
    }

    /** Quanto dos cubos da coroa já se montou (0 a 1), suavizado. */
    public static float assemble(float age) {
        float k = Math.max(0.0F, Math.min(1.0F, age / ASSEMBLE));
        return k * k * (3.0F - 2.0F * k);
    }

    /** Onde está o orbe entre a varinha (0) e a entidade (1). */
    public static float orb(float age, int windup) {
        float k = Math.max(0.0F, Math.min(1.0F, age / Math.max(1, windup)));
        return k * k;
    }

    /** Opacidade: 1 até os últimos {@link #FADE} ticks, caindo a 0. */
    public static float fade(float left) {
        return Math.max(0.0F, Math.min(1.0F, left / FADE));
    }
}
