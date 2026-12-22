package com.gabriel.chronobubble.dungeon;

/**
 * Contas do desabamento da arena (puras, para os testes). As casas são as da peça {@code boss_room} antes de girar: o
 * centro é (14, 14), o trono fica em z alto e a porta em z baixo.
 */
public final class CollapseRules {
    /** Ticks em que a casa fica rachada antes de sumir, e em que a sombra da pedra aparece antes dela. */
    public static final int WARN = 40, ROCK_WARN = 30;
    public static final int SIZE = 29;
    /** As primeiras casas depois da passagem: dali para a porta o chão fica, e é onde os escombros param. */
    public static final int DOORSTEP = 3;
    private static final int CENTER = 14, PATH_TOP = 20;

    private CollapseRules() {
    }

    /** O tick em que o chão da casa some, num desabamento de {@code total} ticks, ou -1 se ali não há chão que caia. */
    public static int fallsAt(int x, int z, int total) {
        if (z < DOORSTEP || Math.hypot(x - CENTER, z - CENTER) > 13.0D) return -1;
        if (Math.abs(x - CENTER) <= 1 && z <= PATH_TOP) {                       // o caminho até a porta é o último
            return (int) (total * (0.82D + 0.15D * (PATH_TOP - z) / (PATH_TOP - DOORSTEP)));
        }
        int uneven = Math.floorMod(x * 7349 ^ z * 9151, 97);                    // as beiradas caem tortas, sempre do mesmo jeito
        return (int) (total * (0.11D + 0.62D * (27 - z) / 24.0D + 0.06D * uneven / 97.0D));
    }

    /** A pedra que cai em (0, 0) acerta quem está a ({@code dx}, {@code dz}) dela, {@code dy} acima do chão? */
    public static boolean rockHits(double dx, double dz, double dy) {
        return Math.hypot(dx, dz) <= 1.3D && dy > -1.0D && dy < 3.0D;
    }
}
