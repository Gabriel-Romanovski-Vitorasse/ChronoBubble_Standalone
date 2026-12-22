package com.gabriel.chronobubble.dungeon;

import java.util.function.Predicate;

/** Contas puras da luta do Cavaleiro do Vazio (sem mundo nem entidades, para os testes). */
public final class BossRules {
    /** Fração da vida em que cada fase acaba (a última só acaba com ele). */
    private static final float[] FLOOR = { 0.65F, 0.30F };

    private BossRules() {
    }

    public static float floor(int phase, float max) {
        return phase <= FLOOR.length ? max * FLOOR[phase - 1] : Float.NEGATIVE_INFINITY;
    }

    /** A vida depois de um golpe: não passa do fim da fase. */
    public static float capped(float health, int phase, float max) {
        return Math.max(health, floor(phase, max));
    }

    public static boolean phaseOver(float health, int phase, float max) {
        return health <= floor(phase, max) + 1.0E-3F;
    }

    public static double health(double base, double perExtra, int fighters) {
        return base * (1.0D + perExtra * Math.max(0, fighters - 1));
    }

    /** O ponto (dx, dz), visto dele, está no leque de {@code half} graus para cada lado da direção (x, z)? */
    public static boolean inFan(double dx, double dz, double x, double z, double range, double half) {
        double d = Math.hypot(dx, dz);
        if (d > range) return false;
        if (d < 0.8D) return true;
        double cos = (dx * x + dz * z) / (d * Math.hypot(x, z));
        return cos >= Math.cos(Math.toRadians(half));
    }

    public static boolean inLine(double dx, double dz, double x, double z, double length, double halfWidth) {
        double n = Math.hypot(x, z), along = (dx * x + dz * z) / n, side = Math.abs(dx * z - dz * x) / n;
        return along >= 0.0D && along <= length && side <= halfWidth;
    }

    /** A onda, no tick {@code t} de {@code ticks}, passou por {@code dist}? (cada distância uma vez só) */
    public static boolean waveHits(double dist, int t, int ticks, double reach) {
        double now = reach * t / ticks, before = t <= 1 ? -1.0D : reach * (t - 1) / ticks;
        return dist > before && dist <= now;
    }

    public static boolean gateYields(long closedTicks, int minutes) {
        return minutes > 0 && closedTicks >= minutes * 1200L;
    }

    /** O próximo golpe, sorteado entre os que servem para a distância (nunca o mesmo duas vezes), ou null: só anda. */
    public static KnightAttack choose(int phase, double dist, Predicate<KnightAttack> ready, KnightAttack last, double roll) {
        KnightAttack[] all = KnightAttack.values();
        double[] w = new double[all.length];
        double sum = 0.0D;
        for (int i = 0; i < all.length; i++) {
            if (all[i].phase > phase || all[i] == last || !ready.test(all[i])) continue;
            sum += w[i] = weight(all[i], dist);
        }
        if (sum <= 0.0D) return null;
        double at = roll * sum;
        KnightAttack pick = null;
        for (int i = 0; i < all.length; i++) {
            if (w[i] <= 0.0D) continue;
            pick = all[i];
            at -= w[i];
            if (at < 0.0D) break;
        }
        return pick;
    }

    private static double weight(KnightAttack a, double dist) {
        return switch (a) {
            case SLASH -> dist <= 4.8D ? 4.0D : 0.0D;
            case LUNGE -> dist >= 3.5D && dist <= 11.0D ? 3.0D : 0.0D;
            case SLAM -> dist <= 6.5D ? 2.0D : 0.0D;
            case STEP -> dist >= 3.0D && dist <= 28.0D ? 3.0D : 0.0D;
            case BLADES -> dist >= 4.0D && dist <= 28.0D ? 3.0D : 0.0D;
            case RIFT -> dist <= 16.0D ? 1.5D : 0.0D;
            case MAGIC_CUT -> dist <= 28.0D ? 5.0D : 0.0D;
            case RAIN -> dist <= 28.0D ? 2.5D : 0.0D;
        };
    }

    /** O jogo limita a vida de uma criatura: o que passar do limite vira resistência (por quanto dividir cada perda de vida). */
    public static double toughness(double wanted, double limit) {
        return Math.max(1.0D, wanted / limit);
    }

    /** A vida depois de um golpe que a levaria de {@code from} para {@code to}, com a resistência. */
    public static float soften(float from, float to, double toughness) {
        return (float) (from - (from - to) / toughness);
    }

    /** Há quantos ticks algo começou, para quem passa a ver agora; diferenças pequenas são só o atraso da rede. */
    public static int elapsed(int now, int since) {
        return now - since <= 5 ? 0 : now - since;
    }
}
