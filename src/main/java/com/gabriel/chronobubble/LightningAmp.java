package com.gabriel.chronobubble;

/**
 * Quanto cada golpe do Relâmpago cresce com o círculo do Mana Method, por estágio (0 a 3); tudo soma ao valor da config.
 * Pura (sem Minecraft).
 */
public final class LightningAmp {
    private static final int[] RANGE = { 0, 4, 8, 12 }, BOLT = { 0, 1, 3, 5 }, SKY = { 0, 2, 4, 7 }, BARRAGE = { 0, 1, 2, 4 }, SALIM = { 0, 3, 6, 10 },
            STORM_AREA = { 0, 1, 2, 4 };
    private static final double[] SKY_RADIUS = { 0, 0.5D, 1, 2 };

    private LightningAmp() {
    }

    public static double boltRange(int stage, double base) {
        return base + RANGE[stage];
    }

    public static double boltDamage(int stage, double base) {
        return base + BOLT[stage];
    }

    /** Saltos da Descarga: os do círculo valem em qualquer alvo; os da config, só no eletrizado (0 nela desliga todos). */
    public static int jumps(int stage, boolean charged, int base) {
        return base <= 0 ? 0 : (charged ? base : 0) + stage;
    }

    /** Raios da Tenjolia. */
    public static int homing(int stage) {
        return 1 + stage;
    }

    public static double skyDamage(int stage, double base) {
        return base + SKY[stage];
    }

    public static double skyRadius(int stage, double base) {
        return base + SKY_RADIUS[stage];
    }

    /** Passos sem custo depois do primeiro; o dash duplo (Shift) já tem um. */
    public static int freeDashes(int stage, boolean twin) {
        return stage + (twin ? 1 : 0);
    }

    /** Ricochetes do Keraunos. */
    public static int ricochets(int stage) {
        return stage;
    }

    /** Raio em que a Esfera Derrubadora puxa. */
    public static double pull(int stage, double base) {
        return base + stage;
    }

    public static int barrage(int stage, int base) {
        return base + BARRAGE[stage];
    }

    public static double salimDamage(int stage, double base) {
        return base + SALIM[stage];
    }

    public static double salimRadius(int stage, double base) {
        return base + stage;
    }

    public static int stormBolts(int stage, int base) {
        return base + 2 * stage;
    }

    public static double stormRadius(int stage, double base) {
        return base + STORM_AREA[stage];
    }

    /** Círculos da Nadaras. */
    public static int circles(int stage, int base) {
        return base + stage;
    }

    /** Dano do choque do Manto. */
    public static double punch(int stage, double base) {
        return base + stage;
    }

    public static double field(int stage, double base) {
        return base + stage;
    }
}
