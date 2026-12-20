package com.gabriel.chronobubble;

/** Contas dos Orbes do Arcanjo (puras, sem Minecraft): como dividir os orbes e como eles viram em direção ao alvo. */
public final class OrbRules {
    private OrbRules() {
    }

    /** O alvo de cada orbe, em rodízio (0, 1, 2, 0, ...); sem alvos, todos -1. */
    public static int[] assign(int orbs, int targets) {
        int[] out = new int[Math.max(0, orbs)];
        for (int i = 0; i < out.length; i++) out[i] = targets <= 0 ? -1 : i % targets;
        return out;
    }

    /**
     * Gira {@code vel} em direção a {@code toTarget} no máximo {@code maxTurn} radianos, mantendo o tamanho de vel.
     * Alvo em cima do orbe ou vel parado: vel não muda. Alvo bem atrás: gira para um lado qualquer, no limite.
     */
    public static double[] steer(double[] vel, double[] toTarget, double maxTurn) {
        double speed = len(vel), tl = len(toTarget);
        if (speed < 1.0E-12D || tl < 1.0E-12D) return vel.clone();
        double[] v = { vel[0] / speed, vel[1] / speed, vel[2] / speed };
        double[] t = { toTarget[0] / tl, toTarget[1] / tl, toTarget[2] / tl };
        double cos = Math.max(-1.0D, Math.min(1.0D, dot(v, t)));
        double angle = Math.acos(cos);
        if (angle <= maxTurn) return new double[] { t[0] * speed, t[1] * speed, t[2] * speed };
        // perpendicular a v, no plano de v e t
        double[] perp = { t[0] - v[0] * cos, t[1] - v[1] * cos, t[2] - v[2] * cos };
        double pl = len(perp);
        if (pl < 1.0E-9D) {                                                 // alvo exatamente atrás
            perp = Math.abs(v[1]) < 0.9D ? new double[] { -v[2], 0, v[0] } : new double[] { 1, 0, 0 };
            pl = len(perp);
        }
        double c = Math.cos(maxTurn), s = Math.sin(maxTurn);
        return new double[] { (v[0] * c + perp[0] / pl * s) * speed, (v[1] * c + perp[1] / pl * s) * speed, (v[2] * c + perp[2] / pl * s) * speed };
    }

    private static double len(double[] a) {
        return Math.sqrt(dot(a, a));
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
