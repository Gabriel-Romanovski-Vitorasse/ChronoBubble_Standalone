package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuração. Servidor ({@code chrono_bubble-synced.toml}, sincronizada): regras de jogo, copiadas para os clientes
 * ao entrar. Cliente ({@code config/chrono_bubble-client.toml}): só visual deste computador.
 */
public final class Config {
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;

    // ---- mana e Time ----
    public static final ModConfigSpec.DoubleValue MAX_MANA;
    public static final ModConfigSpec.DoubleValue MANA_REGEN;
    public static final ModConfigSpec.IntValue MAX_TIME;
    public static final ModConfigSpec.IntValue TIME_REGEN_TICKS;
    // ---- Chrono Stasis ----
    public static final ModConfigSpec.DoubleValue STASIS_SECONDS;
    public static final ModConfigSpec.DoubleValue PUNCH_MANA;
    public static final ModConfigSpec.IntValue PUNCH_TIME;
    public static final ModConfigSpec.DoubleValue PUNCH_ARMED_SECONDS;
    public static final ModConfigSpec.DoubleValue THROW_MANA;
    public static final ModConfigSpec.IntValue THROW_TIME;
    public static final ModConfigSpec.IntValue THROW_COOLDOWN_TICKS;
    public static final ModConfigSpec.DoubleValue THROW_SPEED;
    // ---- Time Steal ----
    public static final ModConfigSpec.DoubleValue STEAL_PUNCH_MANA;
    public static final ModConfigSpec.DoubleValue STEAL_PUNCH_DAMAGE;
    public static final ModConfigSpec.IntValue STEAL_PUNCH_TIME;
    public static final ModConfigSpec.DoubleValue STEAL_THROW_MANA;
    public static final ModConfigSpec.DoubleValue STEAL_THROW_FRACTION;
    public static final ModConfigSpec.DoubleValue STEAL_THROW_CAP;
    public static final ModConfigSpec.DoubleValue STEAL_TIME_PER_HP;
    public static final ModConfigSpec.DoubleValue ROT_MANA;
    public static final ModConfigSpec.DoubleValue ROT_DAMAGE;
    public static final ModConfigSpec.IntValue ROT_TIME;
    public static final ModConfigSpec.DoubleValue ROT_SECONDS;
    public static final ModConfigSpec.DoubleValue ROT_REACH;
    public static final ModConfigSpec.IntValue ROT_COOLDOWN_TICKS;
    // ---- tempo avan\u00e7ado ----
    public static final ModConfigSpec.BooleanValue AGING_ENABLED;
    public static final ModConfigSpec.BooleanValue AGING_PLAYERS;
    public static final ModConfigSpec.DoubleValue AGING_TIME_PER_HP;
    public static final ModConfigSpec.DoubleValue AGING_BOSS_FRACTION;
    // ---- Time Hop ----
    public static final ModConfigSpec.DoubleValue HOP_DISTANCE;
    public static final ModConfigSpec.DoubleValue HOP_MANA;
    public static final ModConfigSpec.IntValue HOP_TIME;
    public static final ModConfigSpec.IntValue HOP_COOLDOWN_TICKS;
    // ---- zona ----
    public static final ModConfigSpec.DoubleValue ZONE_RADIUS;
    public static final ModConfigSpec.DoubleValue ZONE_MANA_PER_SECOND;
    public static final ModConfigSpec.IntValue ZONE_DISSOLVE_TICKS;
    // ---- Grigora ----
    public static final ModConfigSpec.DoubleValue GRIGORA_RADIUS;
    public static final ModConfigSpec.DoubleValue GRIGORA_MANA;
    public static final ModConfigSpec.IntValue GRIGORA_TIME;
    public static final ModConfigSpec.IntValue GRIGORA_COOLDOWN_TICKS;
    // ---- sustentado ----
    public static final ModConfigSpec.DoubleValue SUSTAIN_MANA_PER_SECOND;
    public static final ModConfigSpec.DoubleValue SUSTAIN_RANGE;
    // ---- visual ----
    public static final ModConfigSpec.BooleanValue BUBBLE_ENTRY;
    public static final ModConfigSpec.BooleanValue BUBBLE_RIPPLES;
    public static final ModConfigSpec.BooleanValue BUBBLE_SHATTER;
    public static final ModConfigSpec.BooleanValue SECOND_RING;
    public static final ModConfigSpec.DoubleValue SPHERE_SCALE;
    public static final ModConfigSpec.BooleanValue SHOW_HUD;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> COMBAT_SLOTS;
    public static final ModConfigSpec.ConfigValue<String> COMBAT_BAR_POSITION;
    public static final ModConfigSpec.BooleanValue REQUIRE_GRIMOIRE;
    public static final ModConfigSpec.DoubleValue ROBE_MANA_BONUS, ROBE_REGEN_BONUS, LEGS_TIME_DISCOUNT;
    public static final ModConfigSpec.IntValue STAR_TIME_REGEN;
    public static final ModConfigSpec.IntValue MAX_CHARGE, CHARGE_REGEN_TICKS, CHARGE_RAIN_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue CHARGE_FROM_LIGHTNING;
    public static final ModConfigSpec.IntValue SWALLOW_CAPACITY, SWALLOW_TRANSFER, RESURRECTION_MIN_TIME, RESURRECTION_PROTECTION_SECONDS;
    public static final ModConfigSpec.BooleanValue RESURRECTION_ENABLED;
    public static final ModConfigSpec.BooleanValue BOOTS_NO_FALL;
    public static final ModConfigSpec.BooleanValue GRIMOIRE_3D;
    public static final ModConfigSpec.ConfigValue<String> HUD_POSITION;
    public static final ModConfigSpec.DoubleValue GRIMOIRE_SIDE, GRIMOIRE_HEIGHT, GRIMOIRE_FRONT, GRIMOIRE_SCALE;

    static {
        ModConfigSpec.Builder s = new ModConfigSpec.Builder();
        s.comment("Grim\u00f3rio do Tempo: a magia vem desligada e desperta para sempre ao usar o grim\u00f3rio (dado pelo altar da Torre dos Grim\u00f3rios)").push("grimoire");
        REQUIRE_GRIMOIRE = s.comment("Exigir o grim\u00f3rio para usar a magia do tempo (false = todos j\u00e1 come\u00e7am com ela)").define("require_grimoire", true);
        s.pop();
        s.comment("Magia do rel\u00e2mpago: Carga (o recurso dela, no lugar do Time)").push("lightning");
        MAX_CHARGE = s.comment("Carga m\u00e1xima").defineInRange("max_charge", 1000, 1, 1000000);
        CHARGE_REGEN_TICKS = s.comment("Ticks para ganhar 1 de Carga (0 = sem regenera\u00e7\u00e3o)").defineInRange("charge_regen_ticks", 20, 0, 72000);
        CHARGE_RAIN_MULTIPLIER = s.comment("Na chuva, a Carga volta este tanto de vezes mais r\u00e1pido").defineInRange("rain_multiplier", 3, 1, 100);
        CHARGE_FROM_LIGHTNING = s.comment("Ser atingido por um raio enche a Carga e n\u00e3o machuca quem tem a magia do rel\u00e2mpago").define("struck_refill", true);
        s.pop();
        s.comment("Swallowtail: artefato que armazena Time (clique direito guarda, Shift + clique direito devolve)").push("swallowtail");
        SWALLOW_CAPACITY = s.comment("Capacidade de Time armazenado").defineInRange("capacity", 5000, 1, 10000000);
        SWALLOW_TRANSFER = s.comment("Time que passa por clique").defineInRange("transfer_per_use", 100, 1, 100000);
        s.pop();
        s.comment("Ressurrei\u00e7\u00e3o do Tempo: ao morrer com Swallowtails guardando Time suficiente, o jogador volta e TODO o Time delas \u00e9 gasto").push("resurrection");
        RESURRECTION_ENABLED = s.comment("Ligada").define("enabled", true);
        RESURRECTION_MIN_TIME = s.comment("Time m\u00ednimo guardado nas Swallowtails (somadas) para ressuscitar").defineInRange("min_time", 1500, 1, 10000000);
        RESURRECTION_PROTECTION_SECONDS = s.comment("Segundos de prote\u00e7\u00e3o depois de voltar (resist\u00eancia, regenera\u00e7\u00e3o e resist\u00eancia ao fogo)").defineInRange("protection_seconds", 5, 0, 120);
        s.pop();
        s.comment("Conjunto do Rei Mago: b\u00f4nus s\u00f3 para quem j\u00e1 despertou a magia do tempo").push("wizard_king");
        STAR_TIME_REGEN = s.comment("Estrela: Time ganho a cada vez que o Time regenera (1 = normal, 2 = o dobro)").defineInRange("star_time_regen", 2, 1, 100);
        ROBE_MANA_BONUS = s.comment("Manto: mana m\u00e1xima a mais").defineInRange("robe_mana_bonus", 250.0, 0.0, 100000.0);
        ROBE_REGEN_BONUS = s.comment("Manto: regenera\u00e7\u00e3o de mana a mais (0.5 = +50%)").defineInRange("robe_regen_bonus", 0.5, 0.0, 10.0);
        LEGS_TIME_DISCOUNT = s.comment("Vestes: desconto no Time gasto pelas magias (0.25 = 25% a menos)").defineInRange("legs_time_discount", 0.25, 0.0, 1.0);
        BOOTS_NO_FALL = s.comment("Botas: sem dano de queda").define("boots_no_fall", true);
        s.pop();
        s.comment("Mana e Time (sem o Block Clover, o mod tem os seus próprios)").push("resources");
        MAX_MANA = s.comment("Mana máxima").defineInRange("max_mana", 500.0, 1.0, 100000.0);
        MANA_REGEN = s.comment("Mana recuperada por segundo").defineInRange("mana_regen", 10.0, 0.0, 10000.0);
        MAX_TIME = s.comment("Time máximo").defineInRange("max_time", 1000, 1, 1000000);
        TIME_REGEN_TICKS = s.comment("Ticks para ganhar 1 de Time parado no tempo (0 = sem regeneração)").defineInRange("time_regen_ticks", 20, 0, 72000);
        s.pop();
        s.comment("Chrono Stasis: tecla de Chrono Stasis arma o soco; com Shift, arremessa a esfera").push("stasis");
        STASIS_SECONDS = s.comment("Duração do congelamento (s)").defineInRange("seconds", 5.0, 0.5, 600.0);
        PUNCH_MANA = s.comment("Mana gasta pelo soco").defineInRange("punch_mana", 15.0, 0.0, 100000.0);
        PUNCH_TIME = s.comment("Time gasto pelo soco").defineInRange("punch_time", 20, 0, 1000000);
        PUNCH_ARMED_SECONDS = s.comment("Quanto tempo o soco fica armado esperando o acerto (s)").defineInRange("punch_armed_seconds", 5.0, 0.5, 60.0);
        THROW_MANA = s.comment("Mana gasta pelo arremesso").defineInRange("throw_mana", 15.0, 0.0, 100000.0);
        THROW_TIME = s.comment("Time gasto pelo arremesso").defineInRange("throw_time", 20, 0, 1000000);
        THROW_COOLDOWN_TICKS = s.comment("Recarga do arremesso (ticks)").defineInRange("throw_cooldown_ticks", 60, 0, 6000);
        THROW_SPEED = s.comment("Velocidade da esfera").defineInRange("throw_speed", 1.6, 0.2, 5.0);
        s.pop();
        s.comment("Time Steal: tecla de Time Steal arma o soco; Shift arremessa a esfera; Alt apodrece o alvo na mira").push("steal");
        STEAL_PUNCH_MANA = s.comment("Mana gasta pelo soco").defineInRange("punch_mana", 10.0, 0.0, 100000.0);
        STEAL_PUNCH_DAMAGE = s.comment("Dano extra do soco").defineInRange("punch_damage", 4.0, 0.0, 1000.0);
        STEAL_PUNCH_TIME = s.comment("Time ganho pelo soco").defineInRange("punch_time", 15, 0, 1000000);
        STEAL_THROW_MANA = s.comment("Mana gasta pela esfera").defineInRange("throw_mana", 15.0, 0.0, 100000.0);
        STEAL_THROW_FRACTION = s.comment("Fra\u00e7\u00e3o da vida atual que a esfera drena").defineInRange("throw_fraction", 0.5, 0.0, 1.0);
        STEAL_THROW_CAP = s.comment("Vida m\u00e1xima drenada pela esfera").defineInRange("throw_cap", 10.0, 0.0, 1000.0);
        STEAL_TIME_PER_HP = s.comment("Time ganho por ponto de vida drenado pela esfera").defineInRange("time_per_hp", 2.0, 0.0, 1000.0);
        ROT_MANA = s.comment("Mana gasta pelo apodrecimento").defineInRange("rot_mana", 20.0, 0.0, 100000.0);
        ROT_DAMAGE = s.comment("Dano total do apodrecimento").defineInRange("rot_damage", 8.0, 0.0, 1000.0);
        ROT_TIME = s.comment("Time total ganho com o apodrecimento").defineInRange("rot_time", 20, 0, 1000000);
        ROT_SECONDS = s.comment("Dura\u00e7\u00e3o do apodrecimento (s)").defineInRange("rot_seconds", 3.0, 0.5, 60.0);
        ROT_REACH = s.comment("Alcance do apodrecimento (blocos)").defineInRange("rot_reach", 6.0, 1.0, 64.0);
        ROT_COOLDOWN_TICKS = s.comment("Recarga do apodrecimento (ticks)").defineInRange("rot_cooldown_ticks", 100, 0, 6000);
        s.pop();
        s.comment("Time Hop (tecla de Time Hop): salto curto no tempo para frente").push("hop");
        HOP_DISTANCE = s.comment("Dist\u00e2ncia m\u00e1xima do salto (blocos)").defineInRange("distance", 8.0, 1.0, 64.0);
        HOP_MANA = s.comment("Mana gasta").defineInRange("mana", 10.0, 0.0, 100000.0);
        HOP_TIME = s.comment("Time gasto").defineInRange("time", 15, 0, 1000000);
        HOP_COOLDOWN_TICKS = s.comment("Recarga (ticks)").defineInRange("cooldown_ticks", 40, 0, 6000);
        s.pop();
        s.comment("Zona do tempo (tecla de zona liga/desliga): esfera em volta do jogador que para os proj\u00e9teis e os desfaz").push("zone");
        ZONE_RADIUS = s.comment("Raio da zona (blocos)").defineInRange("radius", 4.0, 1.0, 32.0);
        ZONE_MANA_PER_SECOND = s.comment("Mana gasta por segundo com a zona ligada").defineInRange("mana_per_second", 3.0, 0.0, 10000.0);
        ZONE_DISSOLVE_TICKS = s.comment("Quanto tempo um proj\u00e9til fica parado antes de se desfazer (ticks)").defineInRange("dissolve_ticks", 40, 1, 6000);
        s.pop();
        s.comment("Chrono Stasis Grigora (tecla de Grigora): congela todos em volta; com Alt, sustentado").push("grigora");
        GRIGORA_RADIUS = s.comment("Raio (blocos)").defineInRange("radius", 6.0, 1.0, 32.0);
        GRIGORA_MANA = s.comment("Mana gasta").defineInRange("mana", 40.0, 0.0, 100000.0);
        GRIGORA_TIME = s.comment("Time gasto").defineInRange("time", 60, 0, 1000000);
        GRIGORA_COOLDOWN_TICKS = s.comment("Recarga (ticks)").defineInRange("cooldown_ticks", 200, 0, 72000);
        s.pop();
        s.comment("Sustentado (Alt + Chrono Stasis arremessado, Alt + Grigora): os alvos ficam congelados at\u00e9 desligar a combat bar, lan\u00e7ar de novo com Alt ou acabar a mana (que n\u00e3o regenera enquanto durar)").push("sustain");
        SUSTAIN_MANA_PER_SECOND = s.comment("Mana gasta por segundo por alvo segurado").defineInRange("mana_per_second", 5.0, 0.0, 10000.0);
        SUSTAIN_RANGE = s.comment("Dist\u00e2ncia m\u00e1xima at\u00e9 o alvo (blocos)").defineInRange("range", 24.0, 2.0, 128.0);
        s.pop();
        s.comment("Tempo avan\u00e7ado: quando o Chrono Stasis acaba sozinho, quem congelou paga Time pela vida do alvo; se o Time cobre a vida toda, o alvo vira p\u00f3. Chefes s\u00f3 levam dano").push("aging");
        AGING_ENABLED = s.define("enabled", true);
        AGING_PLAYERS = s.comment("Jogadores tamb\u00e9m envelhecem").define("players", true);
        AGING_TIME_PER_HP = s.comment("Time por ponto de vida do alvo").defineInRange("time_per_hp", 3.0, 0.1, 1000.0);
        AGING_BOSS_FRACTION = s.comment("Dano m\u00e1ximo em chefes, em fra\u00e7\u00e3o da vida m\u00e1xima").defineInRange("boss_fraction", 0.2, 0.0, 1.0);
        s.pop();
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
