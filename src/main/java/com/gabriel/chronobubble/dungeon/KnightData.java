package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * As masmorras desta dimensão (chunk de início) em que o Cavaleiro do Vazio já caiu, porque ele não volta, e os
 * participantes que ainda não receberam o Fragmento (um por vitória).
 */
final class KnightData extends SavedData {
    private static final Codec<KnightData> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.listOf().fieldOf("defeated").forGetter(d -> List.copyOf(d.defeated)),
            UUIDUtil.CODEC.listOf().optionalFieldOf("owed", List.of()).forGetter(d -> List.copyOf(d.owed))).apply(i, KnightData::new));
    private static final SavedDataType<KnightData> TYPE = new SavedDataType<>(ChronoBubble.id("void_knight"),
            () -> new KnightData(List.of(), List.of()), CODEC);

    private final Set<BlockPos> defeated;
    private final List<UUID> owed;

    private KnightData(List<BlockPos> defeated, List<UUID> owed) {
        this.defeated = new HashSet<>(defeated);
        this.owed = new ArrayList<>(owed);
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

    void owe(UUID player) {
        owed.add(player);
        setDirty();
    }

    /** Devia um Fragmento a ele? Se sim, deixa de dever. */
    boolean pay(UUID player) {
        if (!owed.remove(player)) return false;
        setDirty();
        return true;
    }
}
