package com.gabriel.chronobubble.dungeon;

import net.neoforged.neoforge.common.ModConfigSpec;

/** O Arquivista ({@code [archivist]} no arquivo de config do mod). Preços em Cristais do Vazio. */
public final class ArchivistConfig {
    public static ModConfigSpec.IntValue POTION_PRICE, BOOK_PRICE, MAP_PRICE, READING_PRICE, REPEATED_VALUE;
    public static ModConfigSpec.DoubleValue POTION_MANA;
    public static ModConfigSpec.IntValue MAP_RADIUS;

    private ArchivistConfig() {
    }

    public static void define(ModConfigSpec.Builder s) {
        s.comment("O Arquivista da Masmorra Arcana (preços em Cristais do Vazio)").push("archivist");
        POTION_PRICE = s.comment("Poção de Mana").defineInRange("potion_price", 2, 0, 64);
        BOOK_PRICE = s.comment("Livro encantado de nível 30").defineInRange("book_price", 4, 0, 64);
        MAP_PRICE = s.comment("Mapa para outra Masmorra Arcana").defineInRange("map_price", 8, 0, 64);
        READING_PRICE = s.comment("Leitura de um Fragmento Ilegível").defineInRange("reading_price", 1, 0, 64);
        REPEATED_VALUE = s.comment("Cristais que ele paga por uma página repetida").defineInRange("repeated_value", 3, 1, 64);
        POTION_MANA = s.comment("Mana que a Poção de Mana recupera").defineInRange("potion_mana", 100.0, 0.0, 100000.0);
        MAP_RADIUS = s.comment("Até onde procurar a masmorra do mapa, em regiões da estrutura").defineInRange("map_radius", 50, 1, 100);
        s.pop();
    }
}
