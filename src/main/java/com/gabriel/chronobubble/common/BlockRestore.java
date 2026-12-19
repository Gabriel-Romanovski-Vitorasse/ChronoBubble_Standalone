package com.gabriel.chronobubble.common;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Blocos que voltam ao lugar com o tempo (a Chrono Anastasis e os blocos apagados pela Magia Espacial). Cada magia tem
 * a sua instância. Um bloco só volta onde ficou vazio ou algo que se substitui: nunca apaga o que alguém pôs no lugar.
 * Se o chunk estiver descarregado ou alguém estiver dentro do lugar, o bloco espera e tenta de novo (não se perde).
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

    /** Um bloco que precisou esperar (chunk descarregado ou alguém dentro). */
    private record Waiting(ResourceKey<Level> dim, Saved block, OnRestore fx) {
    }

    /** De quantos em quantos ticks os blocos que esperam tentam de novo. */
    private static final int RETRY_TICKS = 20;

    private final List<Batch> batches = new ArrayList<>();
    private final List<Waiting> waiting = new ArrayList<>();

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
                if (attempt(level, s, b.fx) == RestorePacing.Decision.WAIT) waiting.add(new Waiting(b.dim, s, b.fx));
            }
            if (b.next >= b.blocks.size()) it.remove();
        }
        if (!waiting.isEmpty() && server.getTickCount() % RETRY_TICKS == 0) {
            waiting.removeIf(w -> {
                ServerLevel level = server.getLevel(w.dim());
                return level == null || attempt(level, w.block(), w.fx()) != RestorePacing.Decision.WAIT;
            });
        }
    }

    /** Devolve tudo na hora, sem efeitos, carregando o chunk se precisar (o servidor está fechando: não pode ficar buraco). */
    public void restoreAll(MinecraftServer server) {
        for (Batch b : batches) {
            ServerLevel level = server.getLevel(b.dim);
            if (level == null) continue;
            while (b.next < b.blocks.size()) force(level, b.blocks.get(b.next++));
        }
        for (Waiting w : waiting) {
            ServerLevel level = server.getLevel(w.dim());
            if (level != null) force(level, w.block());
        }
        batches.clear();
        waiting.clear();
    }

    public int pending() {
        int n = waiting.size();
        for (Batch b : batches) n += b.blocks.size() - b.next;
        return n;
    }

    public void clear() {
        batches.clear();
        waiting.clear();
    }

    private static RestorePacing.Decision attempt(ServerLevel level, Saved s, OnRestore fx) {
        boolean loaded = level.isLoaded(s.pos());
        BlockState now = loaded ? level.getBlockState(s.pos()) : null;
        boolean occupied = loaded && !level.getEntitiesOfClass(LivingEntity.class, new AABB(s.pos()), LivingEntity::isAlive).isEmpty();
        RestorePacing.Decision d = RestorePacing.decide(loaded, loaded && now.isAir(), loaded && now.canBeReplaced(), occupied);
        if (d == RestorePacing.Decision.RESTORE) {
            level.setBlock(s.pos(), s.state(), Block.UPDATE_ALL);
            if (fx != null) fx.restored(level, s);
        }
        return d;
    }

    private static void force(ServerLevel level, Saved s) {
        level.getChunk(s.pos());                                          // carrega o chunk se estiver descarregado
        BlockState now = level.getBlockState(s.pos());
        if (RestorePacing.canRestore(now.isAir(), now.canBeReplaced())) level.setBlock(s.pos(), s.state(), Block.UPDATE_ALL);
    }
}
