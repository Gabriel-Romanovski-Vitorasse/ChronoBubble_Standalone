package com.gabriel.chronobubble;

/**
 * Os números que o servidor e o desenho do Relâmpago usam juntos: onde ficam os círculos da Nadaras e quando atiram, o
 * tamanho das esferas e quanto duram o raio do céu e a marca queimada. Puro (sem Minecraft).
 */
public final class LightningTimeline {
    /** Nadaras: quanto dura, quando começa a atirar e de quanto em quanto tempo cada círculo atira (ticks). */
    public static final int NADARAS_TICKS = 60, NADARAS_START = 10, NADARAS_EVERY = 16;
    /** Astrauza: altura do círculo (blocos), e quanto duram o raio e a marca no chão (ticks). */
    public static final int SKY_HEIGHT = 16, BEAM_TICKS = 10, BURN_TICKS = 200;
    /** O que dura (Salim, Nadaras, Eletrizado) é reenviado a cada {@code RESEND} e some em {@code KEEP} sem reenvio. */
    public static final int RESEND = 8, KEEP = 12;

    private LightningTimeline() {
    }

    static float clamp(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    /** Rápido no começo, assentando no fim (0 a 1). */
    public static float ease(float k) {
        float c = 1.0F - clamp(k);
        return 1.0F - c * c * c;
    }

    /** Centro do círculo {@code i} de {@code n}, em relação aos pés do mago; {@code t} é o tempo do mundo. */
    public static double[] circle(int i, int n, double t) {
        double a = i * Math.PI * 2 / n + t * 0.03D;
        return new double[] { Math.cos(a) * 2.6D, 1.6D + 0.6D * Math.sin(i * 1.7D), Math.sin(a) * 2.6D };
    }

    public static boolean fires(long age, int i) {
        return age >= NADARAS_START && (age + i * 4L) % NADARAS_EVERY == 0;
    }

    /** O quanto o círculo está aceso (0 a 1): sobe nos 8 ticks antes de atirar. */
    public static float glow(float age, int i) {
        return clamp((age + i * 4) % NADARAS_EVERY / 8.0F - 1.0F);
    }

    /** Raio (blocos) da esfera voando; {@code blast} é o raio da explosão dela. */
    public static double orb(boolean big, double blast) {
        return big ? 0.4D + blast * 0.12D : 0.3D;
    }

    /** Raio do Salim na mão, com {@code k} da carga feita. */
    public static double salim(float k, double maxBlast) {
        return 0.22D + (orb(true, maxBlast) - 0.22D) * clamp(k);
    }

    /** Raio do círculo no céu, com {@code k} do aviso passado. */
    public static float sky(float k) {
        return 1.2F + 3.6F * ease(k);
    }

    public static float beam(float after) {
        return clamp(1.0F - after / BEAM_TICKS);
    }

    /** A marca no chão: inteira quase o tempo todo, some nos últimos 60 ticks. */
    public static float burn(float after) {
        return clamp((BURN_TICKS - after) / 60.0F);
    }
}
