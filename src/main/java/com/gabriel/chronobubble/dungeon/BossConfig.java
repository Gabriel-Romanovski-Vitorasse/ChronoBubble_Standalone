package com.gabriel.chronobubble.dungeon;

import net.neoforged.neoforge.common.ModConfigSpec;

/** O Cavaleiro do Vazio ({@code [boss]} no arquivo de config do mod). */
public final class BossConfig {
    public static ModConfigSpec.DoubleValue HEALTH;
    public static ModConfigSpec.DoubleValue HEALTH_PER_PLAYER;
    public static ModConfigSpec.DoubleValue DAMAGE;
    public static ModConfigSpec.DoubleValue MAGIC_CUT_SECONDS;
    public static ModConfigSpec.IntValue GATE_MINUTES;

    private BossConfig() {
    }

    public static void define(ModConfigSpec.Builder s) {
        s.comment("Cavaleiro do Vazio, o chefe da Masmorra Arcana").push("boss");
        HEALTH = s.comment("Vida dele contra um jogador").defineInRange("health", 400.0, 10.0, 1000.0);
        HEALTH_PER_PLAYER = s.comment("Vida a mais por jogador além do primeiro, em fração da vida").defineInRange("health_per_player", 0.5, 0.0, 10.0);
        DAMAGE = s.comment("Multiplica o dano de todos os golpes").defineInRange("damage", 1.0, 0.0, 100.0);
        MAGIC_CUT_SECONDS = s.comment("Segundos sem magia depois do Corte da Magia").defineInRange("magic_cut_seconds", 6.0, 0.0, 60.0);
        GATE_MINUTES = s.comment("Minutos até a passagem da arena abrir no meio da luta (0 = só no fim)").defineInRange("gate_minutes", 3, 0, 60);
        s.pop();
    }
}
