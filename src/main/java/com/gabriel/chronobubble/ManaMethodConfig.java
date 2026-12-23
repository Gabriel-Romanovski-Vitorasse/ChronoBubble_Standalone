package com.gabriel.chronobubble;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Valores do Mana Method (seção {@code [mana_method]} da config sincronizada). */
public final class ManaMethodConfig {
    public static ModConfigSpec.BooleanValue ENABLED;
    public static ModConfigSpec.IntValue STAGE_1, STAGE_2, STAGE_3, READY_TICKS, RECHARGE_1, RECHARGE_2, RECHARGE_3, RECHARGE_BROKEN;
    public static ModConfigSpec.DoubleValue SLOWNESS;

    private ManaMethodConfig() {
    }

    static void define(ModConfigSpec.Builder s) {
        s.comment("Mana Method: segurar a tecla escreve um círculo de runas com a mana natural e a próxima magia sai ampliada").push("mana_method");
        ENABLED = s.comment("Ligar o Mana Method").define("enabled", true);
        STAGE_1 = s.comment("Ticks escrevendo até o estágio 1 (lugares ricos em mana: 25% menos; pobres: 50% mais)").defineInRange("stage_1_ticks", 20, 1, 1200);
        STAGE_2 = s.comment("Ticks até o estágio 2").defineInRange("stage_2_ticks", 40, 1, 1200);
        STAGE_3 = s.comment("Ticks até o estágio 3 (não existe em lugares pobres em mana)").defineInRange("stage_3_ticks", 70, 1, 1200);
        SLOWNESS = s.comment("Quanto o mago fica mais lento enquanto escreve (0.4 = 40%)").defineInRange("slowness", 0.4, 0.0, 1.0);
        READY_TICKS = s.comment("Ticks que o círculo pronto espera pela magia").defineInRange("ready_ticks", 120, 10, 6000);
        RECHARGE_1 = s.comment("Recarga depois de usar o estágio 1, em ticks").defineInRange("recharge_1", 160, 0, 72000);
        RECHARGE_2 = s.comment("Recarga depois de usar o estágio 2, em ticks").defineInRange("recharge_2", 280, 0, 72000);
        RECHARGE_3 = s.comment("Recarga depois de usar o estágio 3, em ticks").defineInRange("recharge_3", 400, 0, 72000);
        RECHARGE_BROKEN = s.comment("Recarga se o círculo quebrar ou vencer, em ticks").defineInRange("recharge_broken", 100, 0, 72000);
        s.pop();
    }

    static int[] stages() {
        return new int[] { STAGE_1.get(), STAGE_2.get(), STAGE_3.get() };
    }

    static int[] recharges() {
        return new int[] { RECHARGE_1.get(), RECHARGE_2.get(), RECHARGE_3.get() };
    }
}
