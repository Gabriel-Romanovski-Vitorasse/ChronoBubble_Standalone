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
 * <p>
 * Os blocos de cada lote ficam num {@link PackedBlocks} (posições num {@code long[]}, estados numa paleta), e a
 * dimensão e o efeito de volta ficam uma vez por lote: um golpe que apaga 135 blocos guarda dois arrays, não 135
 * objetos.
 */
public final class BlockRestore {
    /** O que fazer quando blocos voltam: chamado uma vez por lote e tick, com os que voltaram naquele tick. */
    public interface OnRestore {
        void restored(ServerLevel level, PackedBlocks<BlockState> restored);
    }

    private static final class Batch {
        final ResourceKey<Level> dim;
        final PackedBlocks<BlockState> blocks;
        final long start;
        final int perTick;
        final OnRestore fx;
        int next;

        Batch(ResourceKey<Level> dim, PackedBlocks<BlockState> blocks, long start, int perTick, OnRestore fx) {
            this.dim = dim;
            this.blocks = blocks;
            this.start = start;
            this.perTick = perTick;
            this.fx = fx;
        }
    }

    /** Um bloco que precisou esperar (chunk descarregado ou alguém dentro). */
    private record Waiting(ResourceKey<Level> dim, long pos, BlockState state, OnRestore fx) {
    }

    /** De quantos em quantos ticks os blocos que esperam tentam de novo. */
    private static final int RETRY_TICKS = 20;

    private final List<Batch> batches = new ArrayList<>();
    private final List<Waiting> waiting = new ArrayList<>();

    /**
     * Devolve {@code blocks}, na ordem, a partir do tick {@code startTick} (tempo do mundo), espalhados por
     * {@code spreadTicks} ticks. A lista passa a ser do {@code BlockRestore} (não mexa nela depois).
     */
    public void schedule(ResourceKey<Level> dim, PackedBlocks<BlockState> blocks, long startTick, int spreadTicks, OnRestore fx) {
        if (blocks.size() == 0) return;
        batches.add(new Batch(dim, blocks, startTick, RestorePacing.perTick(blocks.size(), spreadTicks), fx));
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
            PackedBlocks<BlockState> back = new PackedBlocks<>();
            for (int i = 0; i < b.perTick && b.next < b.blocks.size(); i++) {
                int k = b.next++;
                long pos = b.blocks.pos(k);
                BlockState state = b.blocks.state(k);
                RestorePacing.Decision d = attempt(level, pos, state);
                if (d == RestorePacing.Decision.RESTORE) back.add(b.blocks.x(k), b.blocks.y(k), b.blocks.z(k), state);
                else if (d == RestorePacing.Decision.WAIT) waiting.add(new Waiting(b.dim, pos, state, b.fx));
            }
            if (b.fx != null && back.size() > 0) b.fx.restored(level, back);
            if (b.next >= b.blocks.size()) it.remove();
        }
        if (!waiting.isEmpty() && server.getTickCount() % RETRY_TICKS == 0) {
            waiting.removeIf(w -> {
                ServerLevel level = server.getLevel(w.dim());
                if (level == null) return true;
                RestorePacing.Decision d = attempt(level, w.pos(), w.state());
                if (d == RestorePacing.Decision.RESTORE && w.fx() != null) {
                    PackedBlocks<BlockState> one = new PackedBlocks<>();
                    one.add(PackedBlocks.unpackX(w.pos()), PackedBlocks.unpackY(w.pos()), PackedBlocks.unpackZ(w.pos()), w.state());
                    w.fx().restored(level, one);
                }
                return d != RestorePacing.Decision.WAIT;
            });
        }
    }

    /** Devolve tudo na hora, sem efeitos, carregando o chunk se precisar (o servidor está fechando: não pode ficar buraco). */
    public void restoreAll(MinecraftServer server) {
        for (Batch b : batches) {
            ServerLevel level = server.getLevel(b.dim);
            if (level == null) continue;
            while (b.next < b.blocks.size()) {
                int k = b.next++;
                force(level, b.blocks.pos(k), b.blocks.state(k));
            }
        }
        for (Waiting w : waiting) {
            ServerLevel level = server.getLevel(w.dim());
            if (level != null) force(level, w.pos(), w.state());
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

    private static RestorePacing.Decision attempt(ServerLevel level, long packed, BlockState state) {
        BlockPos pos = BlockPos.of(packed);
        boolean loaded = level.isLoaded(pos);
        BlockState now = loaded ? level.getBlockState(pos) : null;
        boolean occupied = loaded && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), LivingEntity::isAlive).isEmpty();
        RestorePacing.Decision d = RestorePacing.decide(loaded, loaded && now.isAir(), loaded && now.canBeReplaced(), occupied);
        if (d == RestorePacing.Decision.RESTORE) level.setBlock(pos, state, Block.UPDATE_ALL);
        return d;
    }

    private static void force(ServerLevel level, long packed, BlockState state) {
        BlockPos pos = BlockPos.of(packed);
        level.getChunk(pos);                                              // carrega o chunk se estiver descarregado
        BlockState now = level.getBlockState(pos);
        if (RestorePacing.canRestore(now.isAir(), now.canBeReplaced())) level.setBlock(pos, state, Block.UPDATE_ALL);
    }
}
