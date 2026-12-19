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

    /** O que fazer com um bloco na hora de voltar. */
    public enum Decision {
        /** Volta agora. */
        RESTORE,
        /** Tenta de novo depois (chunk descarregado, ou alguém está dentro do lugar). */
        WAIT,
        /** Desiste: alguém pôs outro bloco no lugar. */
        SKIP
    }

    /**
     * @param loaded      o chunk está carregado
     * @param air         o lugar está vazio
     * @param replaceable o lugar tem algo que se substitui (água, grama alta)
     * @param occupied    um ser vivo está dentro do bloco (voltar agora o prenderia na parede)
     */
    public static Decision decide(boolean loaded, boolean air, boolean replaceable, boolean occupied) {
        if (!loaded) return Decision.WAIT;
        if (!canRestore(air, replaceable)) return Decision.SKIP;
        return occupied ? Decision.WAIT : Decision.RESTORE;
    }
}
