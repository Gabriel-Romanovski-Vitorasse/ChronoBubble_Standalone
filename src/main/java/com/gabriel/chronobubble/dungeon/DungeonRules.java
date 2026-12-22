package com.gabriel.chronobubble.dungeon;

/** Contas da Masmorra Arcana (puras, sem Minecraft). */
public final class DungeonRules {
    /** Conferências seguidas (uma a cada 5 ticks) sem achar o guardião até dá-lo como perdido. */
    static final int LOST_CHECKS = 20;

    private DungeonRules() {
    }

    /** Qual das {@code n} estantes guarda a chave: sorteada pela seed do mundo e pela masmorra, sempre a mesma. */
    public static int keyShelf(long worldSeed, long dungeon, int n) {
        long h = worldSeed * 0x9E3779B97F4A7C15L ^ dungeon * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        return (int) Math.floorMod(h ^ h >>> 32, (long) n);
    }

    /** O selo cede? {@code filled} tem um bit por tipo de pedra encaixada; precisa dos {@code kinds} tipos. */
    public static boolean sealOpens(int filled, int kinds) {
        int all = (1 << kinds) - 1;
        return (filled & all) == all;
    }

    /** O guardião sumiu sem morrer (Pacífico, comando)? A runa volta a poder invocá-lo. */
    public static boolean guardianLost(int missingChecks) {
        return missingChecks >= LOST_CHECKS;
    }
}
