package com.gabriel.chronobubble;

import java.util.List;

/** Nomes das magias da combat bar (os da config) e a ordem dos slots. Sem depender do Minecraft (dá para testar). */
public final class CombatSlots {
    public static final int SLOTS = 5;
    private static final String[] NAMES = { "stasis", "steal", "hop", "zone", "grigora" };

    private CombatSlots() {
    }

    /** Id da magia ({@link Payloads#STASIS}...) para um nome da config, ou -1. */
    public static int spellOf(String name) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
        return -1;
    }

    public static String nameOf(int spell) {
        return spell >= 0 && spell < NAMES.length ? NAMES[spell] : "";
    }

    /** As magias dos 5 slots a partir da lista da config; nome inválido ou faltando vira slot vazio (-1). */
    public static int[] resolve(List<? extends String> names) {
        int[] slots = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) slots[i] = names != null && i < names.size() ? spellOf(names.get(i)) : -1;
        return slots;
    }
}
