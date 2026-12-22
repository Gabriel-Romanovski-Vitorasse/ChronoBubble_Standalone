package com.gabriel.chronobubble.dungeon;

import net.neoforged.neoforge.common.ModConfigSpec;

/** O desabamento da arena ({@code [collapse]} no arquivo de config do mod). */
public final class CollapseConfig {
    public static ModConfigSpec.BooleanValue ENABLED;
    public static ModConfigSpec.IntValue SECONDS;
    public static ModConfigSpec.DoubleValue DAMAGE;

    private CollapseConfig() {
    }

    public static void define(ModConfigSpec.Builder s) {
        s.comment("O desabamento da arena depois que o Cavaleiro do Vazio cai").push("collapse");
        ENABLED = s.comment("A arena desaba? (um desabamento que já começou termina mesmo assim)").define("enabled", true);
        SECONDS = s.comment("Segundos entre o começo do desabamento e o fim").defineInRange("seconds", 60, 20, 300);
        DAMAGE = s.comment("Dano das pedras, de cair no buraco e de ficar até o fim").defineInRange("damage", 6.0, 0.0, 1000.0);
        s.pop();
    }
}
