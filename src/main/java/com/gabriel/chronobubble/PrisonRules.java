package com.gabriel.chronobubble;

/** Contas da prisão de vidro (puras, sem Minecraft). */
public final class PrisonRules {
    private PrisonRules() {
    }

    /**
     * A posição (pés) mais perto de {@code pos} em que o corpo ({@code halfWidth} para os lados, {@code height} para
     * cima) fica todo dentro da cela [min, max]. Se a cela for menor que o corpo, o centro da cela, no chão dela.
     */
    public static double[] clamp(double[] pos, double[] min, double[] max, double halfWidth, double height) {
        double cx = (min[0] + max[0]) / 2.0D, cz = (min[2] + max[2]) / 2.0D;
        if (max[0] - min[0] < halfWidth * 2 || max[2] - min[2] < halfWidth * 2 || max[1] - min[1] < height) {
            return new double[] { cx, min[1], cz };
        }
        return new double[] {
                Math.max(min[0] + halfWidth, Math.min(max[0] - halfWidth, pos[0])),
                Math.max(min[1], Math.min(max[1] - height, pos[1])),
                Math.max(min[2] + halfWidth, Math.min(max[2] - halfWidth, pos[2])) };
    }

    /** O que a parede da cela faz com um projétil que a cruza. */
    public enum Wall { IGNORE, BOUNCE, DISCARD }

    /**
     * Flechas e tridentes ({@code arrowLike}) batem e voltam (ninguém perde o tridente); parados ou cravados, ficam
     * como estão. Os outros projéteis (bola de neve, pérola, bola de fogo...) se desfazem na parede.
     */
    public static Wall wall(boolean arrowLike, double speed) {
        if (speed < 0.05D) return Wall.IGNORE;
        return arrowLike ? Wall.BOUNCE : Wall.DISCARD;
    }

    /**
     * O ponto está a até {@code t} da parede da cela, por dentro ou por fora? Numa cela estreita (a de um bicho muito
     * baixo) a faixa de dentro encolhe, para sempre sobrar um meio.
     */
    public static boolean inWall(double[] p, double[] min, double[] max, double t) {
        boolean inner = true;
        for (int i = 0; i < 3; i++) {
            if (p[i] < min[i] - t || p[i] > max[i] + t) return false;
            double in = Math.min(t, (max[i] - min[i]) / 4.0D);
            if (p[i] < min[i] + in || p[i] > max[i] - in) inner = false;
        }
        return !inner;
    }
}
