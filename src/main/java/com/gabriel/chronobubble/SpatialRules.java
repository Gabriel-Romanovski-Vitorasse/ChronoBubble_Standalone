package com.gabriel.chronobubble;

/** Contas da Magia Espacial que não dependem do Minecraft (por isso dá para testar). */
public final class SpatialRules {
    private SpatialRules() {
    }

    /**
     * Dano do corte: parte ({@code pierce}, de 0 a 1) passa direto pela armadura, o resto é o dano já reduzido por ela.
     *
     * @param raw        dano sem armadura
     * @param afterArmor o mesmo dano depois da armadura
     */
    public static float blendArmor(float raw, float afterArmor, float pierce) {
        float p = Math.max(0.0F, Math.min(1.0F, pierce));
        return p * raw + (1.0F - p) * afterArmor;
    }

    /** Cortes da Sequência: {@code base} mais um por Fragmento de Espaço gasto, até {@code maxExtra} a mais. */
    public static int sequenceCuts(int fragments, int base, int maxExtra) {
        return base + Math.min(Math.max(0, fragments), maxExtra);
    }

    /** Fragmentos depois de um corte que acertou (no máximo {@code max}). */
    public static int fragmentsAfterHit(int count, int max) {
        return Math.min(max, count + 1);
    }

    /**
     * Um fragmento some neste tick? Só fora de luta (passados {@code graceTicks} do último acerto) e a cada
     * {@code intervalTicks} depois disso.
     */
    public static boolean decays(long now, long lastHit, int graceTicks, int intervalTicks) {
        long idle = now - lastHit - graceTicks;
        return idle > 0 && intervalTicks > 0 && idle % intervalTicks == 0;
    }

    /** Dá para gastar {@code cost} fragmentos tendo {@code have}? (custo 0 sempre dá.) */
    public static boolean canAffordFragments(int have, int cost) {
        return cost <= 0 || have >= cost;
    }

    // ---------------------------------------------------------------- Rei Mago (Espaço)

    /** Vestes: o Corte Espacial recarrega 25% mais rápido. */
    public static int kingCooldown(int base, boolean legs) {
        return legs ? (int) Math.round(base * 0.75D) : base;
    }

    /** Botas: o Corte e Passo vai 50% mais longe. */
    public static int kingStep(int base, boolean boots) {
        return boots ? (int) Math.round(base * 1.5D) : base;
    }

    /** Manto: a barreira gasta metade da mana. */
    public static double kingBarrier(double perSecond, boolean robe) {
        return robe ? perSecond * 0.5D : perSecond;
    }

    /** Conjunto completo: o Terço do Céu dura 50% mais. */
    public static int kingThird(int ticks, boolean full) {
        return full ? (int) Math.round(ticks * 1.5D) : ticks;
    }
}
