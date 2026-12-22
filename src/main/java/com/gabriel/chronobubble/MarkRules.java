package com.gabriel.chronobubble;

/** Contas dos pontos marcados e do portal da Magia Espacial (puras, sem Minecraft). */
public final class MarkRules {
    private MarkRules() {
    }

    /** Cabe mais um ponto? (Cheio: o menu pede para apagar um, nada é substituído sozinho.) */
    public static boolean canAdd(int count, int max) {
        return count < max;
    }

    /** O índice escolhido, se existir; senão -1. */
    public static int select(int index, int count) {
        return index >= 0 && index < count ? index : -1;
    }

    /** O escolhido depois de apagar o ponto {@code deleted}. */
    public static int afterDelete(int selected, int deleted) {
        if (selected < 0 || selected == deleted) return -1;
        return deleted < selected ? selected - 1 : selected;
    }

    /** O portal continua abrindo? Para se o mago andou mais que {@code maxMove}, levou dano ou trocou de magia. */
    public static boolean keepsOpening(double moved, boolean hurt, boolean sameMagic, double maxMove) {
        return sameMagic && !hurt && moved <= maxMove;
    }

    /**
     * Quantos blocos acima do ponto fica o primeiro lugar com dois blocos livres empilhados ({@code free[i]} = o bloco
     * i acima está livre), até {@code max}; -1 se não há.
     */
    public static int safeOffset(boolean[] free, int max) {
        for (int i = 0; i <= max && i + 1 < free.length; i++) if (free[i] && free[i + 1]) return i;
        return -1;
    }

    /** Levou dano desde a última olhada? Coração amarelo que só venceu ({@code hit} falso) não conta. */
    public static boolean hurt(float healthBefore, float health, float extraBefore, float extra, boolean hit) {
        return health < healthBefore || hit && extra < extraBefore;
    }
}
