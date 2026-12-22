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
 * As masmorras desta dimensão (chunk de início) em que o Cavaleiro do Vazio já caiu, porque ele não volta, as arenas que
 * estão desabando ou já desabaram, e os participantes que ainda não receberam o Fragmento (um por vitória).
 */
final class KnightData extends SavedData {
    private static final Codec<KnightData> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.listOf().fieldOf("defeated").forGetter(d -> List.copyOf(d.defeated)),
            UUIDUtil.CODEC.listOf().optionalFieldOf("owed", List.of()).forGetter(d -> List.copyOf(d.owed)),
            BlockPos.CODEC.listOf().optionalFieldOf("collapsing", List.of()).forGetter(d -> List.copyOf(d.collapsing)),
            BlockPos.CODEC.listOf().optionalFieldOf("collapsed", List.of()).forGetter(d -> List.copyOf(d.collapsed))).apply(i, KnightData::new));
    private static final SavedDataType<KnightData> TYPE = new SavedDataType<>(ChronoBubble.id("void_knight"),
            () -> new KnightData(List.of(), List.of(), List.of(), List.of()), CODEC);

    private final Set<BlockPos> defeated, collapsing, collapsed;
    private final List<UUID> owed;

    private KnightData(List<BlockPos> defeated, List<UUID> owed, List<BlockPos> collapsing, List<BlockPos> collapsed) {
        this.defeated = new HashSet<>(defeated);
        this.owed = new ArrayList<>(owed);
        this.collapsing = new HashSet<>(collapsing);
        this.collapsed = new HashSet<>(collapsed);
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

    boolean collapsing(BlockPos dungeon) {
        return collapsing.contains(dungeon);
    }

    boolean collapsed(BlockPos dungeon) {
        return collapsed.contains(dungeon);
    }

    /** Há alguma arena caída, ou caindo, nesta dimensão? */
    boolean anyCollapse() {
        return !collapsing.isEmpty() || !collapsed.isEmpty();
    }

    /** A arena começou a desabar ({@code done}: terminou). */
    void collapse(BlockPos dungeon, boolean done) {
        collapsing.remove(dungeon);
        (done ? collapsed : collapsing).add(dungeon.immutable());
        setDirty();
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
