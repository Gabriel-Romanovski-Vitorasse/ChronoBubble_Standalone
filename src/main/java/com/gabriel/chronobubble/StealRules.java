package com.gabriel.chronobubble;

/** Contas do Time Steal e do apodrecimento, sem depender do Minecraft (por isso dá para testar). */
public final class StealRules {
    /** Intervalo entre os pulsos do apodrecimento, em ticks. */
    public static final int PULSE_TICKS = 10;

    private StealRules() {
    }

    /** Quantos pulsos cabem em {@code ticks} (pelo menos 1). */
    public static int pulsesFor(int ticks) {
        return Math.max(1, Math.round(ticks / (float) PULSE_TICKS));
    }

    /** Parte inteira de {@code left} para este pulso; o último pulso leva o resto, então a soma é sempre exata. */
    public static int share(int left, int pulsesLeft) {
        return pulsesLeft <= 1 ? left : left / pulsesLeft;
    }

    /** Vida drenada pela esfera do Time Steal: uma fração da vida atual, com um máximo. */
    public static float drain(float health, float fraction, float cap) {
        if (health <= 0.0F) return 0.0F;
        return Math.min(health * fraction, cap);
    }

    /** Time ganho por um tanto de vida roubada. */
    public static int timeFor(float hp, float timePerHp) {
        return Math.max(0, Math.round(hp * timePerHp));
    }
}
