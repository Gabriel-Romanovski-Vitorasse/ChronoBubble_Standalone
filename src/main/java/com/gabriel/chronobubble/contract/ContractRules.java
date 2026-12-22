package com.gabriel.chronobubble.contract;

import java.util.function.Predicate;

/** Contas puras da luta do contrato (sem mundo nem entidades, para os testes). */
public final class ContractRules {
    /** Raio do centro da ilha, que nunca some. */
    public static final double CORE = 4.0D;
    public static final int PETALS = 5;

    private ContractRules() {
    }

    // ---------------------------------------------------------------- vida

    /** Até onde a vida desce em cada parte: metade na primeira; na segunda ele se ajoelha com 1. */
    public static float floor(int part, float max) {
        return part == 1 ? max * 0.5F : 1.0F;
    }

    public static float capped(float health, int part, float max) {
        return Math.max(health, floor(part, max));
    }

    public static boolean partOver(float health, int part, float max) {
        return health <= floor(part, max) + 1.0E-3F;
    }

    /** O dano do corte que devolve {@code stored}, o que ele levou na guarda. */
    public static float returned(float stored) {
        return Math.clamp(stored * 0.6F, 6.0F, 14.0F);
    }

    // ---------------------------------------------------------------- golpes

    /** O próximo golpe, sorteado entre os que servem para a distância (nunca o mesmo duas vezes), ou null: só anda. */
    public static DemonAttack choose(int part, double dist, Predicate<DemonAttack> ready, DemonAttack last, double roll) {
        DemonAttack[] all = DemonAttack.values();
        double[] w = new double[all.length];
        double sum = 0.0D;
        for (int i = 0; i < all.length; i++) if (all[i] != last && ready.test(all[i])) sum += w[i] = weight(all[i], part, dist);
        if (sum <= 0.0D) return null;
        double at = roll * sum;
        DemonAttack pick = null;
        for (int i = 0; i < all.length; i++) {
            if (w[i] <= 0.0D) continue;
            pick = all[i];
            at -= w[i];
            if (at < 0.0D) break;
        }
        return pick;
    }

    private static double weight(DemonAttack a, int part, double dist) {
        return switch (a) {
            case CLAW -> dist <= 3.2D ? 3.0D : 0.0D;
            case SLAYER -> dist >= 2.5D ? 3.0D : 0.0D;
            case DWELLER -> dist <= 6.0D ? 2.0D : 0.0D;
            case DESTROYER -> dist <= 4.8D ? 3.0D : 0.0D;
            case SLASHER -> dist >= 4.5D ? 3.0D : 0.0D;
            case RAIN -> part == 2 ? 3.0D : 0.0D;
            case RETURN -> 0.0D;
        };
    }

    /** O golpe que emenda neste, sem pausa (só na segunda parte), ou null. */
    public static DemonAttack next(int part, DemonAttack a) {
        if (part < 2) return null;
        return a == DemonAttack.DESTROYER ? DemonAttack.SLASHER : a == DemonAttack.CLAW ? DemonAttack.SLAYER : null;
    }

    // ---------------------------------------------------------------- ilha

    /** O contorno da ilha: cinco pétalas, a primeira para o sul. */
    public static double edge(double x, double z) {
        return 10.5D + 3.5D * Math.abs(Math.cos(2.5D * (Math.atan2(z, x) - Math.PI / 2)));
    }

    public static boolean onIsland(double x, double z) {
        return Math.hypot(x, z) <= edge(x, z);
    }

    /** De que pétala é o ponto (0 a 4), ou -1 no centro. */
    public static int petal(double x, double z) {
        if (Math.hypot(x, z) <= CORE) return -1;
        double turn = (Math.atan2(z, x) - Math.PI / 2) / (Math.PI * 2 / PETALS);
        return Math.floorMod((int) Math.floor(turn + 0.5D), PETALS);
    }

    // ---------------------------------------------------------------- recarga

    public static int minutesLeft(long now, long until) {
        return until <= now ? 0 : (int) ((until - now + 1199L) / 1200L);
    }
}
