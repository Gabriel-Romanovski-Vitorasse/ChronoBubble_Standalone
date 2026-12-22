package com.gabriel.chronobubble.dungeon;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Regras da Masmorra Arcana ({@code [dungeon]} no arquivo de config do mod). */
public final class DungeonConfig {
    public static ModConfigSpec.DoubleValue GUARDIAN_HEALTH;
    public static ModConfigSpec.DoubleValue GUARDIAN_RANGE;
    public static ModConfigSpec.IntValue GUARDIAN_RESPAWN_MINUTES;
    public static ModConfigSpec.DoubleValue SHELF_DAMAGE;
    public static ModConfigSpec.IntValue SHELF_RESET_MINUTES;

    private DungeonConfig() {
    }

    public static void define(ModConfigSpec.Builder s) {
        s.comment("Masmorra Arcana: guardiões dos selos e a biblioteca da Ordem").push("dungeon");
        GUARDIAN_HEALTH = s.comment("Vida dos guardiões, em vezes a do mob comum").defineInRange("guardian_health", 3.0, 0.1, 100.0);
        GUARDIAN_RANGE = s.comment("A que distância (blocos) um jogador acorda a Runa do Guardião").defineInRange("guardian_range", 6.0, 1.0, 16.0);
        GUARDIAN_RESPAWN_MINUTES = s.comment("Minutos até a runa de um guardião derrotado acender de novo").defineInRange("guardian_respawn_minutes", 20, 0, 10000);
        SHELF_DAMAGE = s.comment("Dano da mordida de uma Estante da Ordem sem a chave").defineInRange("shelf_damage", 2.0, 0.0, 1000.0);
        SHELF_RESET_MINUTES = s.comment("Minutos até uma estante revistada se encher de novo").defineInRange("shelf_reset_minutes", 20, 1, 10000);
        s.pop();
    }
}
