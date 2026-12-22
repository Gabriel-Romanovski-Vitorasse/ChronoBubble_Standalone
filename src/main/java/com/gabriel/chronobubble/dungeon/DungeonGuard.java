package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.AlchemyMagic;
import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/**
 * Proteção da Masmorra Arcana: o cofre, a sala dos selos e a arena não quebram nem recebem blocos, e quem entra no
 * cofre ou na arena ainda fechados (passo, teleporte, pérola) é devolvido para a sala da frente.
 */
public final class DungeonGuard {
    static final TagKey<Structure> DUNGEONS = TagKey.create(Registries.STRUCTURE, ChronoBubble.id("arcane_dungeons"));
    private static final String VAULT = "vault", LIBRARY = "order_library", SEALS = "seal_room", ARENA = "boss_room";

    private DungeonGuard() {
    }

    static void register(IEventBus bus) {
        bus.addListener((BreakBlockEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level && !e.getPlayer().isCreative() && isProtected(level, e.getPos())
                    && !AlchemyMagic.isTemporary(level, e.getPos())) deny(e, e.getPlayer());
        });
        bus.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level && !(e.getEntity() instanceof ServerPlayer p && p.isCreative())
                    && isProtected(level, e.getPos())) deny(e, e.getEntity());
        });
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !p.isCreative() && pours(p, e.getItemStack())) {
                deny(e, p);
                p.containerMenu.sendAllDataToRemote();                          // o cliente já tinha esvaziado o balde
            }
        });
        bus.addListener((ExplosionEvent.Detonate e) -> {
            if (e.getLevel() instanceof ServerLevel level) e.getAffectedBlocks().removeIf(pos -> isProtected(level, pos));
        });
        bus.addListener((PistonEvent.Pre e) -> {
            if (e.getLevel() instanceof ServerLevel level && movesProtected(level, e)) e.setCanceled(true);
        });
        bus.addListener((PlayerTickEvent.Post e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 5 != 0 || !p.isAlive() || p.isSpectator()) return;
            if (p.isCreative()) greet(p);
            else eject(p);
        });
    }

    /** Quem está no criativo não é devolvido nem acorda a arena, mas também encontra o Arquivista. */
    private static void greet(ServerPlayer p) {
        ServerLevel level = p.level();
        StructureStart start = library(level, p.blockPosition());
        if (start != null && named(start, LIBRARY) instanceof PoolElementStructurePiece library) Archive.visit(level, library);
    }

    /** O balde cheio derramaria numa sala protegida? */
    private static boolean pours(ServerPlayer p, ItemStack stack) {
        if (!(stack.getItem() instanceof BucketItem bucket) || bucket.content == Fluids.EMPTY) return false;
        return p.pick(p.blockInteractionRange(), 1.0F, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && (isProtected(p.level(), hit.getBlockPos()) || isProtected(p.level(), hit.getBlockPos().relative(hit.getDirection())));
    }

    /** O pistão empurraria, puxaria ou quebraria algum bloco das salas protegidas (ou poria um lá dentro)? */
    private static boolean movesProtected(ServerLevel level, PistonEvent.Pre e) {
        var moves = e.getStructureHelper();
        if (moves == null || !moves.resolve()) return false;
        for (BlockPos pos : moves.getToPush()) {
            if (isProtected(level, pos) || isProtected(level, pos.relative(moves.getPushDirection()))) return true;
        }
        for (BlockPos pos : moves.getToDestroy()) if (isProtected(level, pos)) return true;
        return false;
    }

    private static void deny(net.neoforged.bus.api.ICancellableEvent e, net.minecraft.world.entity.Entity who) {
        e.setCanceled(true);
        if (who instanceof ServerPlayer p) Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "dungeon_protected");
    }

    /** A masmorra em que {@code pos} está (dimensão e chunk de início), ou null fora de uma gerada com o mundo. */
    static GlobalPos dungeonAt(ServerLevel level, BlockPos pos) {
        StructureStart start = start(level, pos);
        return start.isValid() ? GlobalPos.of(level.dimension(), start.getChunkPos().getWorldPosition()) : null;
    }

    private static StructureStart start(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? level.structureManager().getStructureWithPieceAt(pos, DUNGEONS) : StructureStart.INVALID_START;
    }

    /** Nome da peça ({@code vault}, {@code seal_room}...). */
    static String name(StructurePiece piece) {
        if (!(piece instanceof PoolElementStructurePiece p) || !(p.getElement() instanceof SinglePoolElement e)) return "";
        String path = e.getTemplateLocation().getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private static StructurePiece pieceAt(StructureStart start, BlockPos pos) {
        for (StructurePiece piece : start.getPieces()) if (piece.getBoundingBox().isInside(pos)) return piece;
        return null;
    }

    private static StructurePiece named(StructureStart start, String name) {
        for (StructurePiece piece : start.getPieces()) if (name(piece).equals(name)) return piece;
        return null;
    }

    static boolean isProtected(ServerLevel level, BlockPos pos) {
        StructureStart start = start(level, pos);
        // masmorras de antes da biblioteca da Ordem não têm chave nem selos: lá, quebrar é o único jeito de entrar
        if (!start.isValid() || named(start, LIBRARY) == null) return false;
        StructurePiece piece = pieceAt(start, pos);
        return piece != null && List.of(VAULT, SEALS, ARENA).contains(name(piece));
    }

    private static void eject(ServerPlayer p) {
        BlockPos to = sentBack(p.level(), p.blockPosition());
        if (to == null) to = arena(p);
        if (to == null) return;
        p.stopRiding();
        p.teleportTo(to.getX() + 0.5D, to.getY(), to.getZ() + 0.5D);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "dungeon_protected");
    }

    /** Na biblioteca, chama o Arquivista; na arena ou na sala dos selos com a parede já aberta, acorda a arena. Devolve para onde vai quem não é da luta. */
    private static BlockPos arena(ServerPlayer p) {
        ServerLevel level = p.level();
        BlockPos pos = p.blockPosition();
        StructureStart start = start(level, pos);
        if (!start.isValid()) {
            pos = overPit(level, pos);
            if (pos == null) return null;
            start = start(level, pos);
        }
        StructurePiece room = pieceAt(start, pos);
        String name = room == null ? "" : name(room);
        if (name.equals(LIBRARY) && room instanceof PoolElementStructurePiece library) Archive.visit(level, library);
        if (!name.equals(ARENA) && !name.equals(SEALS)) return null;
        StructurePiece seals = named(start, SEALS);
        if (seals == null || named(start, LIBRARY) == null || !(named(start, ARENA) instanceof PoolElementStructurePiece piece)
                || closed(level, seals, DungeonContent.SEALED_WALL.get())) return null;
        BlockPos id = start.getChunkPos().getWorldPosition(), front = middle(seals);
        if (KnightCollapse.visit(level, id, piece, front)) return name.equals(ARENA) ? front : null;       // já desabou
        KnightArena arena = KnightArena.visit(level, id, piece, front);
        return name.equals(ARENA) && arena.shutOut(p) ? front : null;
    }

    /** Quem está no fundo do buraco de uma arena caída conta como dentro dela: o lugar do chão em cima dele, ou null. */
    private static BlockPos overPit(ServerLevel level, BlockPos pos) {
        KnightData data = KnightData.of(level);
        if (!data.anyCollapse()) return null;
        for (int i = 1; i <= KnightCollapse.PIT + 1; i++) {
            BlockPos up = pos.above(i);
            StructureStart start = start(level, up);
            if (!start.isValid()) continue;
            StructurePiece room = pieceAt(start, up);
            BlockPos id = start.getChunkPos().getWorldPosition();
            return room != null && name(room).equals(ARENA) && (data.collapsed(id) || data.collapsing(id))
                    && KnightCollapse.hole(level, pos, room.getBoundingBox().minY()) ? up : null;
        }
        return null;
    }

    /** A masmorra em cuja Biblioteca da Ordem {@code pos} está, ou null. */
    static StructureStart library(ServerLevel level, BlockPos pos) {
        StructureStart start = start(level, pos);
        StructurePiece room = start.isValid() ? pieceAt(start, pos) : null;
        return room != null && name(room).equals(LIBRARY) ? start : null;
    }

    /** Que pedras já estão nos pedestais (um bit por {@link GuardianKind}). Com a sala longe demais, nenhuma. */
    static int sealsPlaced(ServerLevel level, StructureStart start) {
        StructurePiece seals = named(start, SEALS);
        if (!loaded(level, seals)) return 0;
        int filled = 0;
        BoundingBox b = seals.getBoundingBox();
        for (BlockPos at : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            var s = level.getBlockState(at);
            if (s.is(DungeonContent.SEAL_PEDESTAL.get()) && s.getValue(SealPedestalBlock.FILLED)) filled |= 1 << s.getValue(SealPedestalBlock.SEAL).ordinal();
        }
        return filled;
    }

    static boolean vaultOpen(ServerLevel level, StructureStart start) {
        StructurePiece vault = named(start, VAULT);
        return loaded(level, vault) && !closed(level, vault, DungeonContent.ARCANE_DOOR.get());
    }

    private static boolean loaded(ServerLevel level, StructurePiece piece) {
        if (piece == null) return false;
        BoundingBox b = piece.getBoundingBox();
        return level.hasChunksAt(b.minX(), b.minZ(), b.maxX(), b.maxZ());
    }

    /** Marca a masmorra de {@code pos} como conhecida: a busca do mapa não a devolve. */
    static void claim(ServerLevel level, BlockPos pos) {
        StructureStart start = start(level, pos);
        if (start.isValid() && start.canBeReferenced()) level.structureManager().addReference(start);
    }

    private static BlockPos middle(StructurePiece room) {
        return room.getBoundingBox().getCenter().atY(room.getBoundingBox().minY() + 1);
    }

    /**
     * Quem está em {@code pos} precisa voltar? Dentro do cofre ainda fechado, vai para o meio da biblioteca; dentro da
     * arena ainda fechada, para o meio da sala dos selos. Fora disso, null.
     */
    static BlockPos sentBack(ServerLevel level, BlockPos pos) {
        StructureStart start = start(level, pos);
        if (!start.isValid()) return null;
        StructurePiece room = pieceAt(start, pos);
        String name = room == null ? "" : name(room);
        boolean vault = name.equals(VAULT);
        if (!vault && !name.equals(ARENA)) return null;
        StructurePiece front = named(start, vault ? LIBRARY : SEALS);
        StructurePiece gate = vault ? room : front;                          // a parede selada fica na sala dos selos
        if (front == null || !closed(level, gate, vault ? DungeonContent.ARCANE_DOOR.get() : DungeonContent.SEALED_WALL.get())) return null;
        return middle(front);
    }

    /** Ainda há algum bloco da porta na peça? (nas paredes, até a altura da passagem) */
    private static boolean closed(ServerLevel level, StructurePiece piece, Block door) {
        BoundingBox b = piece.getBoundingBox();
        for (BlockPos at : BlockPos.betweenClosed(b.minX(), b.minY() + 1, b.minZ(), b.maxX(), b.minY() + 1, b.maxZ())) {
            boolean edge = at.getX() == b.minX() || at.getX() == b.maxX() || at.getZ() == b.minZ() || at.getZ() == b.maxZ();
            if (edge && level.getBlockState(at).is(door)) return true;
        }
        return false;
    }

    /** Desfaz os blocos de uma porta selada, com som e um pouco de poeira de alma. */
    static void dissolve(ServerLevel level, List<BlockPos> blocks) {
        for (BlockPos at : blocks) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.getX() + 0.5D, at.getY() + 0.5D, at.getZ() + 0.5D, 4, 0.3D, 0.3D, 0.3D, 0.02D);
        }
    }
}
