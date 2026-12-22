package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** As masmorras desta dimensão (chunk de início) em que o Cavaleiro do Vazio já caiu: ele não volta. */
final class KnightData extends SavedData {
    private static final Codec<KnightData> CODEC = BlockPos.CODEC.listOf().xmap(KnightData::new, d -> List.copyOf(d.defeated))
            .fieldOf("defeated").codec();
    private static final SavedDataType<KnightData> TYPE = new SavedDataType<>(ChronoBubble.id("void_knight"), () -> new KnightData(List.of()), CODEC);

    private final Set<BlockPos> defeated;

    private KnightData(List<BlockPos> defeated) {
        this.defeated = new HashSet<>(defeated);
    }

    static KnightData of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    boolean defeated(BlockPos dungeon) {
        return defeated.contains(dungeon);
    }

    void defeat(BlockPos dungeon) {
        if (defeated.add(dungeon.immutable())) setDirty();
    }
}
