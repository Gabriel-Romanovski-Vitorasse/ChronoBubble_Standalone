package com.gabriel.chronobubble.common;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Blocos que voltam ao lugar com o tempo (a Chrono Anastasis e os blocos apagados pela Magia Espacial). Cada magia tem
 * a sua instância. Um bloco só volta onde ficou vazio ou algo que se substitui: nunca apaga o que alguém pôs no lugar.
 */
public final class BlockRestore {
    /** Um bloco guardado: onde estava e como era. */
    public record Saved(BlockPos pos, BlockState state) {
    }

    /** O que fazer quando um bloco volta (partículas, tirar o item que tinha caído...). */
    public interface OnRestore {
        void restored(ServerLevel level, Saved block);
    }

    private static final class Batch {
        final ResourceKey<Level> dim;
        final List<Saved> blocks;
        final long start;
        final int perTick;
        final OnRestore fx;
        int next;

        Batch(ResourceKey<Level> dim, List<Saved> blocks, long start, int perTick, OnRestore fx) {
            this.dim = dim;
            this.blocks = blocks;
            this.start = start;
            this.perTick = perTick;
            this.fx = fx;
        }
    }

    private final List<Batch> batches = new ArrayList<>();

    /**
     * Devolve {@code blocks}, na ordem da lista, a partir do tick {@code startTick} (tempo do mundo), espalhados por
     * {@code spreadTicks} ticks.
     */
    public void schedule(ResourceKey<Level> dim, List<Saved> blocks, long startTick, int spreadTicks, OnRestore fx) {
        if (blocks.isEmpty()) return;
        batches.add(new Batch(dim, new ArrayList<>(blocks), startTick, RestorePacing.perTick(blocks.size(), spreadTicks), fx));
    }

    public void tick(MinecraftServer server) {
        for (Iterator<Batch> it = batches.iterator(); it.hasNext(); ) {
            Batch b = it.next();
            ServerLevel level = server.getLevel(b.dim);
            if (level == null) {
                it.remove();
                continue;
            }
            if (level.getGameTime() < b.start) continue;
            for (int i = 0; i < b.perTick && b.next < b.blocks.size(); i++) {
                Saved s = b.blocks.get(b.next++);
                if (put(level, s) && b.fx != null) b.fx.restored(level, s);
            }
            if (b.next >= b.blocks.size()) it.remove();
        }
    }

    /** Devolve tudo na hora, sem efeitos (o servidor está fechando: não pode ficar buraco). */
    public void restoreAll(MinecraftServer server) {
        for (Batch b : batches) {
            ServerLevel level = server.getLevel(b.dim);
            if (level == null) continue;
            while (b.next < b.blocks.size()) put(level, b.blocks.get(b.next++));
        }
        batches.clear();
    }

    public int pending() {
        int n = 0;
        for (Batch b : batches) n += b.blocks.size() - b.next;
        return n;
    }

    public void clear() {
        batches.clear();
    }

    private static boolean put(ServerLevel level, Saved s) {
        if (!level.isLoaded(s.pos())) return false;
        BlockState now = level.getBlockState(s.pos());
        if (!RestorePacing.canRestore(now.isAir(), now.canBeReplaced())) return false;
        level.setBlock(s.pos(), s.state(), Block.UPDATE_ALL);
        return true;
    }
}
