package com.gabriel.chronobubble;

/** Contas da Antimagia que não dependem do Minecraft (por isso dá para testar). */
public final class AntimagicRules {
    /** "Nunca golpeou": longe o bastante no passado para não contar como combo. */
    public static final long NEVER = -100L;

    private AntimagicRules() {
    }

    /**
     * O golpe fecha um combo? Só no Modo Negro, e quando a outra mão golpeou há no máximo {@code window} ticks.
     *
     * @param lastOtherHand tick do último golpe da outra mão ({@link #NEVER} se nunca)
     */
    public static boolean isCombo(boolean blackForm, long now, long lastOtherHand, int window) {
        return blackForm && now - lastOtherHand <= window;
    }

    /** Multiplicador de dano de um combo com bônus {@code bonus} (0,5 = +50%). */
    public static float comboMultiplier(float bonus) {
        return 1.0F + bonus;
    }

    /** Multiplicador contra seres demoníacos: o de chefe vale para chefes, o comum para os outros, 1 para o resto. */
    public static float demonMultiplier(boolean demonic, boolean boss, float demonMult, float bossMult) {
        if (!demonic) return 1.0F;
        return boss ? bossMult : demonMult;
    }

    /** Energia Negra depois de somar {@code delta}, presa entre 0 e {@code max}. */
    public static int clampEnergy(int energy, int delta, int max) {
        return Math.max(0, Math.min(max, energy + delta));
    }
}
