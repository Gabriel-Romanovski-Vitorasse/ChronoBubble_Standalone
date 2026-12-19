package com.gabriel.chronobubble.common;

/** Contas da volta dos blocos ({@link BlockRestore}), sem depender do Minecraft (por isso dá para testar). */
public final class RestorePacing {
    private RestorePacing() {
    }

    /** Quantos blocos voltam por tick para {@code total} blocos voltarem em {@code spreadTicks} ticks (pelo menos 1). */
    public static int perTick(int total, int spreadTicks) {
        if (spreadTicks <= 0) return Math.max(1, total);
        return Math.max(1, (int) Math.ceil(total / (double) spreadTicks));
    }

    /** O bloco pode voltar? Só onde está vazio ou algo que se substitui (ar, água, grama alta): nunca apaga o que puseram. */
    public static boolean canRestore(boolean air, boolean replaceable) {
        return air || replaceable;
    }
}
