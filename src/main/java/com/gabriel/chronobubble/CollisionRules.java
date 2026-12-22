package com.gabriel.chronobubble;

/** Contas da colisão entre feitiços espaciais (puras, sem Minecraft). */
public final class CollisionRules {
    private CollisionRules() {
    }

    /** Distância do ponto {@code p} ao segmento {@code ab}. */
    public static double segmentDistance(double[] a, double[] b, double[] p) {
        double[] ab = { b[0] - a[0], b[1] - a[1], b[2] - a[2] };
        double len2 = ab[0] * ab[0] + ab[1] * ab[1] + ab[2] * ab[2];
        double t = len2 < 1.0E-12D ? 0.0D : ((p[0] - a[0]) * ab[0] + (p[1] - a[1]) * ab[1] + (p[2] - a[2]) * ab[2]) / len2;
        t = Math.max(0.0D, Math.min(1.0D, t));
        double dx = a[0] + ab[0] * t - p[0], dy = a[1] + ab[1] * t - p[1], dz = a[2] + ab[2] * t - p[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Dois feitiços se anulam: de magos diferentes, que não se poupam, perto o bastante. */
    public static boolean collides(double dist, double reach, boolean sameOwner, boolean spared) {
        return !sameOwner && !spared && dist <= reach;
    }

    /** A menor distância entre dois pontos que se movem ao mesmo tempo, em linha reta: a0 a a1 e b0 a b1. */
    public static double closest(double[] a0, double[] a1, double[] b0, double[] b1) {
        return segmentDistance(new double[] { a0[0] - b0[0], a0[1] - b0[1], a0[2] - b0[2] },
                new double[] { a1[0] - b1[0], a1[1] - b1[1], a1[2] - b1[2] }, new double[3]);
    }
}
