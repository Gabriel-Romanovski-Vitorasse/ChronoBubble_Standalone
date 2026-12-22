package com.gabriel.chronobubble.dungeon;

/** Contas do Arquivista (puras, sem Minecraft). Páginas e pedras vão em máscaras de bits. */
public final class ArchivistRules {
    public static final int PAGES = 5, ALL_PAGES = (1 << PAGES) - 1;
    private static final String[] STONES = { "sentinel", "wraith", "mage" };

    private ArchivistRules() {
    }

    /** A dica do que falta: {@code placed} são as pedras nos pedestais, {@code held} as que estão com o jogador. */
    public static String tip(int placed, int held, boolean knightDown, boolean vaultOpen, boolean hasKey) {
        if (!knightDown) {
            for (int i = 0; i < STONES.length; i++) if (((placed | held) >> i & 1) == 0) return "tip_" + STONES[i];
            return DungeonRules.sealOpens(placed, STONES.length) ? "tip_knight" : "tip_seal";
        }
        return vaultOpen ? "tip_done" : hasKey ? "tip_key" : "tip_vault";
    }

    /** Que página a leitura revela: uma ainda não lida; com todas lidas, uma que não esteja com o jogador; senão, qualquer uma. */
    public static int nextPage(int known, int held, double roll) {
        int from = ALL_PAGES & ~known;
        if (from == 0) from = ALL_PAGES & ~held;
        if (from == 0) from = ALL_PAGES;
        int skip = Math.min((int) (roll * Integer.bitCount(from)), Integer.bitCount(from) - 1);
        for (int i = 0; i < PAGES; i++) if ((from >> i & 1) != 0 && skip-- == 0) return i;
        return 0;
    }

    /** Há pelo menos uma de cada página? Então o grimório pode ser refeito. */
    public static boolean complete(int[] copies) {
        for (int n : copies) if (n < 1) return false;
        return copies.length == PAGES;
    }

    /** A primeira página com duas ou mais cópias, ou -1: a única cópia nunca é vendida. */
    public static int repeated(int[] copies) {
        for (int i = 0; i < copies.length; i++) if (copies[i] >= 2) return i;
        return -1;
    }
}
