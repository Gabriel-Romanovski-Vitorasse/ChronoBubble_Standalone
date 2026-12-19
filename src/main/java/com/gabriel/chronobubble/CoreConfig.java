package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Regras comuns: grimório, mana e Time, e o conjunto do Rei Mago. Montada por {@link Config}, no mesmo arquivo de config (as chaves não mudaram). */
public final class CoreConfig {
    public static ModConfigSpec.DoubleValue MAX_MANA;
    public static ModConfigSpec.DoubleValue MANA_REGEN;
    public static ModConfigSpec.IntValue MAX_TIME;
    public static ModConfigSpec.IntValue TIME_REGEN_TICKS;
    public static ModConfigSpec.BooleanValue REQUIRE_GRIMOIRE;
    public static ModConfigSpec.DoubleValue ROBE_MANA_BONUS;
    public static ModConfigSpec.DoubleValue ROBE_REGEN_BONUS;
    public static ModConfigSpec.DoubleValue LEGS_TIME_DISCOUNT;
    public static ModConfigSpec.IntValue STAR_TIME_REGEN;
    public static ModConfigSpec.BooleanValue BOOTS_NO_FALL;
    public static ModConfigSpec.DoubleValue ROBE_SHOCK_DAMAGE;

    private CoreConfig() {
    }

    static void grimoire(ModConfigSpec.Builder s) {
        s.comment("Grim\u00f3rio do Tempo: a magia vem desligada e desperta para sempre ao usar o grim\u00f3rio (dado pelo altar da Torre dos Grim\u00f3rios)").push("grimoire");
        REQUIRE_GRIMOIRE = s.comment("Exigir o grim\u00f3rio para usar a magia do tempo (false = todos j\u00e1 come\u00e7am com ela)").define("require_grimoire", true);
        s.pop();
    }

    static void bonuses(ModConfigSpec.Builder s) {
        s.comment("Conjunto do Rei Mago: b\u00f4nus s\u00f3 para quem j\u00e1 despertou a magia do tempo").push("wizard_king");
        STAR_TIME_REGEN = s.comment("Estrela: Time ganho a cada vez que o Time regenera (1 = normal, 2 = o dobro)").defineInRange("star_time_regen", 2, 1, 100);
        ROBE_MANA_BONUS = s.comment("Manto: mana m\u00e1xima a mais").defineInRange("robe_mana_bonus", 250.0, 0.0, 100000.0);
        ROBE_REGEN_BONUS = s.comment("Manto: regenera\u00e7\u00e3o de mana a mais (0.5 = +50%)").defineInRange("robe_regen_bonus", 0.5, 0.0, 10.0);
        LEGS_TIME_DISCOUNT = s.comment("Vestes: desconto no Time gasto pelas magias (0.25 = 25% a menos)").defineInRange("legs_time_discount", 0.25, 0.0, 1.0);
        BOOTS_NO_FALL = s.comment("Botas: sem dano de queda").define("boots_no_fall", true);
        ROBE_SHOCK_DAMAGE = s.comment("Manto (rel\u00e2mpago): choque em quem bate corpo a corpo").defineInRange("robe_shock_damage", 2.0, 0.0, 1000.0);
        s.pop();
        s.comment("Mana e Time (sem o Block Clover, o mod tem os seus próprios)").push("resources");
        MAX_MANA = s.comment("Mana máxima").defineInRange("max_mana", 500.0, 1.0, 100000.0);
        MANA_REGEN = s.comment("Mana recuperada por segundo").defineInRange("mana_regen", 10.0, 0.0, 10000.0);
        MAX_TIME = s.comment("Time máximo").defineInRange("max_time", 1000, 1, 1000000);
        TIME_REGEN_TICKS = s.comment("Ticks para ganhar 1 de Time parado no tempo (0 = sem regeneração)").defineInRange("time_regen_ticks", 20, 0, 72000);
        s.pop();
    }
}
