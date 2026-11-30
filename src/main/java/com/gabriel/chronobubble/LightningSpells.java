package com.gabriel.chronobubble;

/** As cinco magias do relâmpago, na ordem dos slots da combat bar (mesmos números de magia do tempo: 0 a 4). */
public final class LightningSpells {
    public static final int DISCHARGE = 0, FLASH_STEP = 1, MANTLE = 2, STATIC_FIELD = 3, STORM = 4;
    private static final String[] NAMES = { "discharge", "flash_step", "mantle", "static_field", "storm" };

    private LightningSpells() {
    }

    public static String nameOf(int spell) {
        return spell >= 0 && spell < NAMES.length ? NAMES[spell] : "discharge";
    }
}
