package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuração. Servidor ({@code chrono_bubble-synced.toml}, sincronizada): regras de jogo, copiadas para os clientes
 * ao entrar. Cliente ({@code config/chrono_bubble-client.toml}): só visual deste computador.
 */
public final class Config {
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;
    
    // ---- visual ----
    public static final ModConfigSpec.BooleanValue BUBBLE_ENTRY;
    public static final ModConfigSpec.BooleanValue BUBBLE_RIPPLES;
    public static final ModConfigSpec.BooleanValue BUBBLE_SHATTER;
    public static final ModConfigSpec.BooleanValue SECOND_RING;
    public static final ModConfigSpec.DoubleValue SPHERE_SCALE;
    public static final ModConfigSpec.BooleanValue SHOW_HUD;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> COMBAT_SLOTS;
    public static final ModConfigSpec.ConfigValue<String> COMBAT_BAR_POSITION;
    
    public static final ModConfigSpec.BooleanValue GRIMOIRE_3D;
    public static final ModConfigSpec.ConfigValue<String> HUD_POSITION;
    public static final ModConfigSpec.DoubleValue GRIMOIRE_SIDE, GRIMOIRE_HEIGHT, GRIMOIRE_FRONT, GRIMOIRE_SCALE;

    static {
        ModConfigSpec.Builder s = new ModConfigSpec.Builder();
        CoreConfig.grimoire(s);
        LightningConfig.define(s);
        TransmutationConfig.define(s);
        LightConfig.define(s);
        StarConfig.define(s);
        TimeConfig.artifacts(s);
        CoreConfig.bonuses(s);
        TimeConfig.spells(s);
        AntimagicConfig.define(s);
        TimeConfig.extras(s);
        SpatialConfig.define(s);
        ManaMethodConfig.define(s);
        com.gabriel.chronobubble.dungeon.DungeonConfig.define(s);
        com.gabriel.chronobubble.dungeon.BossConfig.define(s);
        com.gabriel.chronobubble.dungeon.CollapseConfig.define(s);
        com.gabriel.chronobubble.contract.ContractConfig.define(s);
        com.gabriel.chronobubble.dungeon.ArchivistConfig.define(s);
        SERVER_SPEC = s.build();

        ModConfigSpec.Builder c = new ModConfigSpec.Builder();
        c.comment("Visual e HUD (só neste computador)").push("visual");
        BUBBLE_ENTRY = c.comment("A bolha nasce com um clarão e os anéis entram girando").define("bubble_entry", true);
        BUBBLE_RIPPLES = c.comment("Golpes num alvo congelado fazem uma onda na bolha").define("bubble_ripples", true);
        BUBBLE_SHATTER = c.comment("No fim, a bolha se parte em cacos (false = só encolhe)").define("bubble_shatter", true);
        SECOND_RING = c.comment("Segundo anel de numerais, inclinado para o outro lado").define("second_ring", false);
        SPHERE_SCALE = c.comment("Tamanho da bolha em relação ao corpo").defineInRange("sphere_scale", 1.0, 0.3, 3.0);
        GRIMOIRE_3D = c.comment("Mostrar o grim\u00f3rio em 3D (cilindro de p\u00e1ginas) flutuando ao lado de quem o segura ou est\u00e1 em modo de combate").define("grimoire_3d", true);
        GRIMOIRE_SIDE = c.comment("Grim\u00f3rio 3D: deslocamento lateral em blocos (negativo = lado direito do jogador)").defineInRange("grimoire_side", -0.85, -3.0, 3.0);
        GRIMOIRE_HEIGHT = c.comment("Grim\u00f3rio 3D: altura em rela\u00e7\u00e3o aos p\u00e9s, em blocos").defineInRange("grimoire_height", 1.15, 0.0, 4.0);
        GRIMOIRE_FRONT = c.comment("Grim\u00f3rio 3D: deslocamento para frente (negativo = atr\u00e1s), em blocos").defineInRange("grimoire_front", 0.15, -3.0, 3.0);
        GRIMOIRE_SCALE = c.comment("Grim\u00f3rio 3D: tamanho (1 = normal)").defineInRange("grimoire_scale", 1.0, 0.2, 4.0);
        HUD_POSITION = c.comment("Onde ficam as barras de mana e Time: top_right (canto superior direito, abaixo dos efeitos) ou top_left")
                .define("hud_position", "top_right", o -> "top_right".equals(o) || "top_left".equals(o));
        SHOW_HUD = c.comment("Mostrar as barras de mana e Time").define("show_hud", true);
        COMBAT_SLOTS = c.comment("Magias da combat bar, na ordem das teclas 1 a 5. Valores: stasis, steal, hop, zone, grigora")
                .defineList("combat_slots", java.util.List.of("stasis", "steal", "hop", "zone", "grigora"),
                        () -> "stasis", o -> o instanceof String name && CombatSlots.spellOf(name) >= 0);
        COMBAT_BAR_POSITION = c.comment("Onde fica a combat bar (coluna de 5 slots): right (borda direita da tela) ou left (borda esquerda)")
                .define("combat_bar_position", "right", o -> "right".equals(o) || "left".equals(o));
        c.pop();
        CLIENT_SPEC = c.build();

    }

    private Config() {
    }

    public static float f(ModConfigSpec.DoubleValue v) {
        return v.get().floatValue();
    }
}
