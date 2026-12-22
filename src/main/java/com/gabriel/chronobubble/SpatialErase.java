package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.BlockRestore;
import com.gabriel.chronobubble.common.PackedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Blocos apagados pela Magia Espacial: somem sem soltar item e voltam sozinhos depois de um tempo, um por um, com um
 * brilho de vidro (o espaço "se costurando"). Nunca apaga blocos com conteúdo, inquebráveis, líquidos, blocos das
 * estruturas do mod nem onde o jogador não poderia quebrar.
 */
final class SpatialErase {
    /** Os blocos apagados voltando. */
    static final BlockRestore RESTORE = new BlockRestore();
    /** Estruturas onde a magia espacial não apaga nada (Torre dos Grimórios, Masmorra Arcana). */
    static final TagKey<Structure> PROTECTED = TagKey.create(Registries.STRUCTURE, ChronoBubble.id("erase_protected"));

    private SpatialErase() {
    }

    /** O jogador pode apagar este bloco? */
    static boolean canErase(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!SpatialConfig.ERASE_BLOCKS.get() || !level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()) return false;
        if (state.getDestroySpeed(level, pos) < 0.0F) return false;
        if (!p.mayBuild() || !level.mayInteract(p, pos)) return false;                  // aventura e proteção de spawn
        if (level.structureManager().getStructureWithPieceAt(pos, PROTECTED).isValid()) return false;
        return !NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, p)).isCanceled();
    }

    /**
     * Apaga até {@code limit} blocos de {@code positions} (na ordem) que o jogador pode apagar, sem soltar item nem
     * mexer nos vizinhos (tochas e areia ficam no lugar, a água não entra), e agenda a volta.
     *
     * @return quantos apagou
     */
    static int erase(ServerPlayer p, ServerLevel level, List<BlockPos> positions, int limit) {
        PackedBlocks<BlockState> saved = new PackedBlocks<>();
        for (BlockPos pos : positions) {
            if (saved.size() >= limit) break;
            if (!canErase(p, level, pos)) continue;
            saved.add(pos.getX(), pos.getY(), pos.getZ(), level.getBlockState(pos));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        if (saved.size() == 0) return 0;
        long start = level.getGameTime() + SpatialConfig.ERASE_RETURN_SECONDS.get() * 20L;
        RESTORE.schedule(level.dimension(), saved, start, SpatialConfig.ERASE_RETURN_SPREAD.get(), SpatialErase::seams);
        return saved.size();
    }

    /** Um pacote só com todos os blocos que voltaram neste tick (o cliente desenha o brilho de cada um). */
    private static void seams(ServerLevel level, PackedBlocks<BlockState> back) {
        int from = 0;
        for (int size : com.gabriel.chronobubble.common.Batches.split(back.size(), 512)) {   // o pacote aceita até 512
            List<Long> list = new ArrayList<>(size);
            for (int i = from; i < from + size; i++) list.add(back.pos(i));
            Vec3 c = new Vec3(back.x(from) + 0.5D, back.y(from) + 0.5D, back.z(from) + 0.5D);
            PacketDistributor.sendToPlayersNear(level, null, c.x, c.y, c.z, 48.0D, new Payloads.SpatialSeams(list));
            from += size;
        }
    }

    static void tick(MinecraftServer server) {
        RESTORE.tick(server);
    }
}
