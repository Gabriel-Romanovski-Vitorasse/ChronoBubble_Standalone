package com.gabriel.chronobubble;

/** Conversões dos formatos antigos do {@link TimeData}, sem depender do Minecraft (por isso dá para testar). */
public final class SaveMigration {
    /** Valor de {@code black_energy} quando o save é de antes do campo existir. */
    public static final int MISSING = -1;

    private SaveMigration() {
    }

    /** A magia salva; saves antigos só tinham {@code awakened} (que era sempre o tempo). */
    public static String magic(String magic, boolean awakened) {
        return magic.isEmpty() && awakened ? Magic.TIME : magic;
    }

    /**
     * Carga e Energia Negra: antes do campo próprio, a Energia Negra da Antimagia ficava em {@code charge}.
     *
     * @return {@code {charge, blackEnergy}}
     */
    public static int[] chargeAndEnergy(String magic, int charge, int blackEnergy) {
        if (blackEnergy >= 0) return new int[] { charge, blackEnergy };
        boolean anti = Magic.ANTIMAGIC.equals(magic);
        return anti ? new int[] { 0, charge } : new int[] { charge, 0 };
    }
}
