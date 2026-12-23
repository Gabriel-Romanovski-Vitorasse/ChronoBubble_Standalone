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

    /** O punho cai nos últimos {@link #FALL} ticks do aviso e está de volta {@link #RETURN} ticks depois do golpe. */
    public static final int FALL = 3, RETURN = 16;
    private static final int REST = 7;

    private static float clamp(float k) {
        return Math.max(0.0F, Math.min(1.0F, k));
    }

    private static float smooth(float k) {
        k = clamp(k);
        return k * k * (3.0F - 2.0F * k);
    }

    /** O punho subindo, durante o aviso (0 a 1). */
    public static float raise(float age, int warn) {
        return smooth(age / Math.max(1.0F, warn - FALL - 1.0F));
    }

    /** O punho caindo: 1 no instante do golpe. */
    public static float fall(float age, int warn) {
        float k = clamp((age - (warn - FALL)) / FALL);
        return k * k;
    }

    /** O punho voltando ao lugar, depois de um instante no chão. */
    public static float back(float age, int warn) {
        return smooth((age - warn - REST) / (RETURN - REST));
    }

    /** Quanto falta para uma parte do gigante chegar ao lugar; {@code at} (0 a 0,6) é a vez dela na montagem. */
    public static float away(float age, float at) {
        return 1.0F - smooth((age / ASSEMBLE - at) / 0.4F);
    }
}
