package com.gabriel.chronobubble;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/** A mana natural do lugar, pelo bioma: as listas ficam nas tags {@code mana_rich} e {@code mana_poor} (datapacks podem mudar). */
final class NaturalMana {
    private static final TagKey<Biome> RICH = TagKey.create(Registries.BIOME, ChronoBubble.id("mana_rich"));
    private static final TagKey<Biome> POOR = TagKey.create(Registries.BIOME, ChronoBubble.id("mana_poor"));

    private NaturalMana() {
    }

    static ManaMethodRules.Place at(ServerPlayer p) {
        var biome = p.level().getBiome(p.blockPosition());
        if (biome.is(RICH)) return ManaMethodRules.Place.RICH;
        return biome.is(POOR) ? ManaMethodRules.Place.POOR : ManaMethodRules.Place.COMMON;
    }
}
