package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Regras da magia da Transmutação. Montada por {@link Config}, no mesmo arquivo de config (as chaves não mudaram). */
public final class TransmutationConfig {
    public static ModConfigSpec.DoubleValue HEX_RANGE;
    public static ModConfigSpec.DoubleValue HEX_MANA;
    public static ModConfigSpec.IntValue HEX_COOLDOWN;
    public static ModConfigSpec.IntValue HEX_PLAYER_SECONDS;
    public static ModConfigSpec.IntValue HEX_MOB_SECONDS;
    public static ModConfigSpec.BooleanValue HEX_PLAYERS;
    public static ModConfigSpec.DoubleValue DISGUISE_MANA;
    public static ModConfigSpec.DoubleValue SIZE_MANA;
    public static ModConfigSpec.DoubleValue SHRINK_MANA;
    public static ModConfigSpec.IntValue DISGUISE_SECONDS;
    public static ModConfigSpec.IntValue DISGUISE_COOLDOWN;
    public static ModConfigSpec.IntValue SIZE_SECONDS;
    public static ModConfigSpec.IntValue SIZE_COOLDOWN;
    public static ModConfigSpec.IntValue SHRINK_SECONDS;
    public static ModConfigSpec.DoubleValue ALCHEMY_MANA;
    public static ModConfigSpec.DoubleValue BRIDGE_MANA;
    public static ModConfigSpec.DoubleValue WALL_MANA;
    public static ModConfigSpec.DoubleValue GOLEM_MANA;
    public static ModConfigSpec.IntValue ALCHEMY_RADIUS;
    public static ModConfigSpec.IntValue ALCHEMY_SECONDS;
    public static ModConfigSpec.IntValue ALCHEMY_COOLDOWN;
    public static ModConfigSpec.IntValue BRIDGE_LENGTH;
    public static ModConfigSpec.IntValue GOLEM_SECONDS;
    public static ModConfigSpec.IntValue GOLEM_COOLDOWN;

    private TransmutationConfig() {
    }

    static void define(ModConfigSpec.Builder s) {
        s.comment("Magia da transmuta\u00e7\u00e3o: Feiti\u00e7o do Sapo (slot 1) transforma o alvo na mira em sapo por um tempo").push("transmutation");
        HEX_RANGE = s.comment("Alcance do feiti\u00e7o (blocos)").defineInRange("frog_range", 20.0, 2.0, 128.0);
        HEX_MANA = s.comment("Mana gasta").defineInRange("frog_mana", 30.0, 0.0, 100000.0);
        HEX_COOLDOWN = s.comment("Recarga (ticks)").defineInRange("frog_cooldown_ticks", 200, 0, 72000);
        HEX_PLAYER_SECONDS = s.comment("Segundos que um jogador fica sapo").defineInRange("frog_player_seconds", 10, 1, 3600);
        HEX_MOB_SECONDS = s.comment("Segundos que um mob fica sapo").defineInRange("frog_mob_seconds", 30, 1, 36000);
        HEX_PLAYERS = s.comment("O feiti\u00e7o pega em jogadores (respeitando o PvP e os times do servidor)").define("frog_players", true);
        DISGUISE_MANA = s.comment("Disfarce (slot 2): mana gasta").defineInRange("disguise_mana", 35.0, 0.0, 100000.0);
        DISGUISE_SECONDS = s.comment("Disfarce: dura\u00e7\u00e3o (s)").defineInRange("disguise_seconds", 30, 1, 3600);
        DISGUISE_COOLDOWN = s.comment("Disfarce: recarga (ticks)").defineInRange("disguise_cooldown_ticks", 400, 0, 72000);
        SIZE_MANA = s.comment("Tamanho (slot 3): mana gasta para gigante ou min\u00fasculo").defineInRange("size_mana", 25.0, 0.0, 100000.0);
        SIZE_SECONDS = s.comment("Tamanho: dura\u00e7\u00e3o de gigante e min\u00fasculo (s)").defineInRange("size_seconds", 30, 1, 3600);
        SIZE_COOLDOWN = s.comment("Tamanho: recarga (ticks)").defineInRange("size_cooldown_ticks", 200, 0, 72000);
        SHRINK_MANA = s.comment("Tamanho (Alt): mana gasta para encolher o alvo").defineInRange("shrink_mana", 30.0, 0.0, 100000.0);
        SHRINK_SECONDS = s.comment("Tamanho (Alt): quanto tempo o alvo fica encolhido (s)").defineInRange("shrink_seconds", 15, 1, 3600);
        ALCHEMY_MANA = s.comment("Alquimia (slot 4): mana gasta para transmutar os blocos na mira").defineInRange("alchemy_mana", 30.0, 0.0, 100000.0);
        ALCHEMY_RADIUS = s.comment("Alquimia: raio da \u00e1rea transmutada (blocos)").defineInRange("alchemy_radius", 2, 0, 6);
        ALCHEMY_SECONDS = s.comment("Alquimia: quanto tempo os blocos ficam mudados, a ponte e a muralha duram (s)").defineInRange("alchemy_seconds", 20, 1, 3600);
        ALCHEMY_COOLDOWN = s.comment("Alquimia: recarga (ticks)").defineInRange("alchemy_cooldown_ticks", 100, 0, 72000);
        BRIDGE_MANA = s.comment("Alquimia (Shift): mana gasta na ponte de folhas").defineInRange("bridge_mana", 20.0, 0.0, 100000.0);
        BRIDGE_LENGTH = s.comment("Alquimia (Shift): comprimento da ponte (blocos)").defineInRange("bridge_length", 16, 2, 64);
        WALL_MANA = s.comment("Alquimia (Alt): mana gasta na muralha de pedra").defineInRange("wall_mana", 25.0, 0.0, 100000.0);
        GOLEM_MANA = s.comment("Golem de Mat\u00e9ria (slot 5): mana gasta").defineInRange("golem_mana", 50.0, 0.0, 100000.0);
        GOLEM_SECONDS = s.comment("Golem de Mat\u00e9ria: quanto tempo o aliado dura (s)").defineInRange("golem_seconds", 60, 1, 3600);
        GOLEM_COOLDOWN = s.comment("Golem de Mat\u00e9ria: recarga (ticks)").defineInRange("golem_cooldown_ticks", 600, 0, 72000);
        s.pop();
    }
}
