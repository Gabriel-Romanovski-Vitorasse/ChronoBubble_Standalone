package com.gabriel.chronobubble;

/**
 * As contas do Mana Method: em quanto tempo cada estágio do círculo de runas se completa conforme a mana natural do
 * lugar, quanto ela paga da magia e quanto a magia cresce. Pura (sem Minecraft).
 */
public final class ManaMethodRules {
    /** A mana natural do lugar. */
    public enum Place { RICH, COMMON, POOR }

    /** Nenhuma magia ampliada apaga mais blocos do que isto. */
    public static final int MAX_ERASED = 512;

    private static final int[] PRISM_LENGTHS = { 16, 24, 32 };
    private static final int[] BONUS = { 0, 2, 4, 7 };

    private ManaMethodRules() {
    }

    /** Os ticks em que cada estágio se completa no lugar: rico, 25% mais rápido; pobre, 50% mais lento e só até o segundo. */
    public static int[] times(int[] base, Place place) {
        double k = place == Place.RICH ? 0.75D : place == Place.POOR ? 1.5D : 1.0D;
        int[] out = new int[place == Place.POOR ? Math.min(2, base.length) : base.length];
        for (int i = 0; i < out.length; i++) out[i] = (int) Math.round(base[i] * k);
        return out;
    }

    /** O estágio (0 a 3) depois de {@code elapsed} ticks escrevendo. */
    public static int stage(int elapsed, int[] times) {
        int s = 0;
        while (s < times.length && elapsed >= times[s]) s++;
        return s;
    }

    /** O que o mago paga da mana da magia: a natureza paga 1/3 por estágio. */
    public static double manaCost(double base, int stage) {
        return base * (3 - stage) / 3.0D;
    }

    /** O mesmo para os recursos inteiros (a Carga do Relâmpago). */
    public static int chargeCost(int base, int stage) {
        return (int) Math.round(manaCost(base, stage));
    }

    /** A recarga do Mana Method depois de usar o círculo no estágio; sem estágio (quebrou ou venceu), {@code broken}. */
    public static int recharge(int stage, int[] perStage, int broken) {
        return stage <= 0 ? broken : perStage[stage - 1];
    }

    /** Largura, altura e comprimento do poliedro. Se a config já for maior, vale a dela. */
    public static double[] prism(int stage, double width, double height, double length) {
        if (stage <= 0) return new double[] { width, height, length };
        return new double[] { Math.max(4, width), Math.max(4, height), Math.max(PRISM_LENGTHS[stage - 1], length) };
    }

    /** O lado do cubo grande: 6, 7 ou 8 (ou o da config, se maior). */
    public static int cube(int stage, int size) {
        return stage <= 0 ? size : Math.max(5 + stage, size);
    }

    public static int eraseLimit(int stage, int config) {
        return stage <= 0 ? config : MAX_ERASED;
    }

    /** Dano a mais do Sacrifício do Cubo. */
    public static float bonus(int stage) {
        return BONUS[stage];
    }

    /** A tensão antes do estalo cresce com o tamanho, para dar tempo de sair. */
    public static int windup(int stage, int base) {
        return base + 3 * stage;
    }

    /** Quantos inimigos perto do alvo a prisão também prende. */
    public static int extraPrisoners(int stage) {
        return stage;
    }

    // ---------------------------------------------------------------- as outras magias espaciais (somam ao valor da config)

    private static final double[] CUT_RANGE = { 0, 1.75D, 3.75D, 5.75D }, BARRIER = { 0, 0.5D, 1, 2 };
    private static final int[] CUT_DAMAGE = { 0, 1, 3, 5 }, STEP = { 0, 3, 6, 10 }, ORBS = { 0, 3, 6, 10 }, HOLD = { 0, 3, 6, 10 }, DISSIPATE = { 0, 2, 4, 8 };

    public static double cutRange(int stage, double base) {
        return base + CUT_RANGE[stage];
    }

    public static double cutDamage(int stage, double base) {
        return base + CUT_DAMAGE[stage];
    }

    /** Blocos que o corte apaga: acompanha o alcance (0 na config continua desligado). */
    public static int cutErase(int stage, int base) {
        return base <= 0 ? base : base + 2 * stage;
    }

    public static int step(int stage, int base) {
        return base + STEP[stage];
    }

    /** Cortes da Sequência, sem contar os dos Fragmentos. */
    public static int sequence(int stage, int base) {
        return base + stage;
    }

    public static int orbs(int stage, int base) {
        return base + ORBS[stage];
    }

    public static double barrier(int stage, double radius) {
        return radius + BARRIER[stage];
    }

    /** Dano que a barreira segura num golpe (0 na config continua desligado). */
    public static double hold(int stage, double base) {
        return base <= 0 ? base : base + HOLD[stage];
    }

    public static int dissipate(int stage, int size) {
        return size + DISSIPATE[stage];
    }

    /** Ticks até o portal abrir: 1/6 a menos por estágio. */
    public static int portal(int stage, int ticks) {
        return Math.max(1, Math.round(ticks * (6 - stage) / 6.0F));
    }

    /** Raio da área do Terço do Céu. */
    public static double third(int stage, double radius) {
        return radius + 2 * stage;
    }

    /** Ticks entre os socos do Terço do Céu: 10% a menos por estágio. */
    public static int punch(int stage, int ticks) {
        return Math.max(1, Math.round(ticks * (10 - stage) / 10.0F));
    }

    /** Raio da esfera do Apagar o Mundo. */
    public static double blast(int stage, double radius) {
        return radius + stage;
    }
}
