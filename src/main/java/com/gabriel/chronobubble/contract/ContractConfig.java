package com.gabriel.chronobubble.contract;

import net.neoforged.neoforge.common.ModConfigSpec;

/** A luta do contrato ({@code [contract]} no arquivo de config do mod). */
public final class ContractConfig {
    public static ModConfigSpec.DoubleValue HEALTH, DAMAGE;
    public static ModConfigSpec.IntValue RETRY_MINUTES;

    private ContractConfig() {
    }

    public static void define(ModConfigSpec.Builder s) {
        s.comment("A luta contra O Sem-Nome, dentro do Grimório Negro (libera a Forma União)").push("contract");
        HEALTH = s.comment("Vida dele").defineInRange("health", 300.0, 20.0, 1024.0);
        DAMAGE = s.comment("Multiplicador do dano dos golpes dele").defineInRange("damage", 1.0, 0.0, 100.0);
        RETRY_MINUTES = s.comment("Minutos até poder tentar de novo depois de perder").defineInRange("retry_minutes", 10, 0, 1440);
        s.pop();
    }
}
