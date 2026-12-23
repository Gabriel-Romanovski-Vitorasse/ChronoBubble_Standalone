package com.gabriel.chronobubble;

/** Contas do Terço do Céu (puras, sem Minecraft). */
public final class ThirdRules {
    /** Raio do lugar marcado pelo punho (blocos). */
    public static final double FIST_RADIUS = 1.5D;

    private ThirdRules() {
    }

    /** A entidade ainda está de pé? */
    public static boolean alive(long now, long until) {
        return now < until;
    }

    /** O Apagar o Mundo precisa da entidade de pé e de ao menos um fragmento. */
    public static boolean canDelete(boolean hasThird, int fragments) {
        return hasThird && fragments > 0;
    }

    /** A entidade ainda vai estar de pé quando o orbe chegar? (Senão o Apagar o Mundo não sai e nada é gasto.) */
    public static boolean outlasts(long now, long until, int windup) {
        return until - now > windup;
    }

    /** O cliente só mostra a esfera roxa quando o servidor diz que apagou de verdade. */
    public static boolean showsBlast(int endKind) {
        return endKind == Payloads.SpatialThird.ERASED;
    }

    /** Dano do Apagar o Mundo: {@code base} com 1 fragmento, mais {@code perFragment} por fragmento a mais. */
    public static double deleteDamage(double base, double perFragment, int fragments) {
        return fragments <= 0 ? 0.0D : base + perFragment * (fragments - 1);
    }

    /** Raio da esfera de blocos apagados, até {@code max}. */
    public static double deleteRadius(double base, double perFragment, double max, int fragments) {
        return Math.min(max, base + perFragment * Math.max(0, fragments - 1));
    }

    /** Neste tick de vida uma placa marca onde vai cortar? */
    public static boolean marks(long age, int interval) {
        return age > 0 && age % interval == 0;
    }

    /** O alvo ainda está no círculo marcado? ({@code dist}: na horizontal; {@code dy}: diferença de altura.) */
    public static boolean struck(double dist, double dy, double halfWidth, double radius) {
        return dist <= radius + halfWidth && Math.abs(dy) <= 3.0D;
    }
}
