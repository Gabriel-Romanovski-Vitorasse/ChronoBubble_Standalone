package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A arena de uma masmorra enquanto há alguém por perto: põe o Cavaleiro no trono, começa a luta, fecha a passagem, conta
 * quem participa e termina (vitória, ou todos fora: ele volta ao trono). Só as vitórias são salvas ({@link KnightData});
 * depois de um reinício a luta não existe mais, e a primeira visita reabre a passagem se ela tiver ficado fechada.
 */
final class KnightArena {
    /** Medidas da peça {@code boss_room} (tools/structures/make_dungeon.py), antes de girar. */
    private static final Vec3 CENTER = new Vec3(14.5D, 1.0D, 14.5D), THRONE = new Vec3(14.5D, 4.0D, 23.9D),
            FOOT = new Vec3(14.5D, 1.0D, 19.5D), INSIDE = new Vec3(14.5D, 1.0D, 4.6D);
    static final int DOOR_HEIGHT = 4;
    private static final int GATE_Z = 1;
    private static final double RADIUS = 12.0D, WAKES_AT = 10.0D;
    /** Ticks sem ninguém: a luta acaba (10 s), ou o Cavaleiro que dorme deixa de existir até a próxima visita. */
    private static final int EMPTY = 200;

    private static final Map<GlobalPos, KnightArena> ARENAS = new HashMap<>();

    private final ServerLevel level;
    private final GlobalPos id;
    private final PoolElementStructurePiece piece;
    private final BlockPos seals;
    private final BoundingBox box;
    private final BlockPos origin;
    private final Rotation rotation;
    private final Vec3 center;

    private VoidKnight knight;
    /** Ticks desde que começou a acordar (-1: dormindo) e desde que a passagem fechou (-1: aberta). */
    private int waking = -1, closed = -1;
    private boolean fighting, over;
    private int empty;
    /** Quem lutou (para o prêmio) e quem ainda pode estar lá dentro com a passagem fechada. */
    private final Set<UUID> fighters = new HashSet<>(), inside = new HashSet<>();

    private KnightArena(ServerLevel level, GlobalPos id, PoolElementStructurePiece piece, BlockPos seals) {
        this.level = level;
        this.id = id;
        this.piece = piece;
        this.seals = seals;
        this.box = piece.getBoundingBox();
        this.origin = piece.getPosition();
        this.rotation = piece.getRotation();
        this.center = at(CENTER);
    }

    static void register(IEventBus bus) {
        bus.addListener((LevelTickEvent.Post e) -> {
            if (!(e.getLevel() instanceof ServerLevel level) || ARENAS.isEmpty()) return;
            for (KnightArena a : List.copyOf(ARENAS.values())) if (a.level == level) a.tick();
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> payOwed(e.getEntity()));
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> payOwed(e.getEntity()));
        bus.addListener((ServerStoppedEvent e) -> {
            ARENAS.clear();
            Archive.clear();
        });
    }

    /** Alguém está na arena ou na sala dos selos dela ({@code seals}: o meio da sala), com a Parede Selada já aberta. */
    static KnightArena visit(ServerLevel level, BlockPos dungeon, PoolElementStructurePiece piece, BlockPos seals) {
        GlobalPos id = GlobalPos.of(level.dimension(), dungeon.immutable());
        KnightArena a = ARENAS.get(id);
        if (a == null) {
            a = new KnightArena(level, id, piece, seals);
            a.open(false);                                                      // sobra de um reinício no meio da luta
            if (KnightData.of(level).defeated(id.pos())) return a;
            ARENAS.put(id, a);
        }
        if (!a.fighting && a.waking < 0) {
            a.empty = 0;
            a.open(false);
        }
        return a;
    }

    /** A luta está fechada e {@code p} não faz parte dela? */
    boolean shutOut(ServerPlayer p) {
        return closed >= 0 && !inside.contains(p.getUUID());
    }

    boolean holds(Entity e) {
        return box.isInside(e.blockPosition());
    }

    private Vec3 at(Vec3 local) {
        return StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO).add(origin.getX(), origin.getY(), origin.getZ());
    }

    private List<BlockPos> gate() {
        List<BlockPos> out = new ArrayList<>();
        for (int x = 13; x <= 15; x++) {
            for (int y = 1; y <= DOOR_HEIGHT; y++) {
                out.add(StructureTemplate.transform(new BlockPos(x, y, GATE_Z), Mirror.NONE, rotation, BlockPos.ZERO).offset(origin));
            }
        }
        return out;
    }

    private void open(boolean loud) {
        closed = -1;
        if (!level.isLoaded(gate().getFirst())) return;                          // a próxima visita abre
        List<BlockPos> wall = gate().stream().filter(p -> level.getBlockState(p).is(DungeonContent.SEALED_WALL.get())).toList();
        if (wall.isEmpty()) return;
        DungeonGuard.dissolve(level, wall);
        if (loud) level.playSound(null, wall.getFirst(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2F, 0.7F);
    }

    private void close() {
        Vec3 in = at(INSIDE);
        for (ServerPlayer p : present()) {
            fighters.add(p.getUUID());
            inside.add(p.getUUID());
            if (gate().stream().anyMatch(b -> p.position().distanceToSqr(Vec3.atBottomCenterOf(b)) < 4.0D)) p.teleportTo(in.x, in.y, in.z);
        }
        for (BlockPos p : gate()) level.setBlock(p, DungeonContent.SEALED_WALL.get().defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, gate().getFirst(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 0.6F);
        closed = 0;
    }

    /** Jogadores que contam (vivos, fora do criativo) na caixa da arena. */
    private List<ServerPlayer> present() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator() && holds(p)) out.add(p);
        }
        return out;
    }

    private void tick() {
        if (over) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            forget();
            return;
        }
        if (knight == null || knight.isRemoved()) {
            if (fighting || waking >= 0) reset();                               // sumiu no meio da luta (chunk, comando)
            else if (level.isPositionEntityTicking(BlockPos.containing(at(THRONE)))) sit();
            if (knight == null || knight.isRemoved()) {
                if (++empty > EMPTY) forget();
                return;
            }
        }
        List<ServerPlayer> here = present();
        if (fighting) {
            fight(here);
        } else if (waking >= 0) {
            knight.standUp(++waking, at(THRONE), at(FOOT));
            if (waking < VoidKnight.WAKE_TICKS) return;
            waking = -1;
            if (here.isEmpty()) {
                reset();
                return;
            }
            close();
            fighting = true;
            empty = 0;
            knight.fight(inside.size());
        } else if (here.stream().anyMatch(p -> p.position().subtract(center).horizontalDistance() <= WAKES_AT)) {
            waking = 0;
            knight.wake();
        } else if (++empty > EMPTY) {
            forget();
        }
    }

    private void fight(List<ServerPlayer> here) {
        if (closed >= 0) {
            inside.removeIf(id -> level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p && !p.isAlive());   // caiu: não volta
            if (BossRules.gateYields(++closed, BossConfig.GATE_MINUTES.get())) {
                open(true);
                for (ServerPlayer p : here) Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "boss_gate");
            }
        } else {
            for (ServerPlayer p : here) fighters.add(p.getUUID());              // com a passagem aberta, quem entra participa
        }
        boolean anyone = here.stream().anyMatch(p -> closed < 0 || inside.contains(p.getUUID()));
        empty = anyone ? 0 : empty + 1;
        if (empty > EMPTY) reset();
    }

    private void sit() {
        knight = DungeonContent.VOID_KNIGHT.get().create(level, EntitySpawnReason.STRUCTURE);
        if (knight == null) return;
        Vec3 throne = at(THRONE), look = at(CENTER).subtract(throne);
        knight.sleep(this, throne, (float) Math.toDegrees(Math.atan2(-look.x, look.z)), center, RADIUS);
        if (!level.addFreshEntity(knight)) knight = null;
    }

    /** Todos morreram ou fugiram: a passagem abre e ele volta a dormir, com a vida cheia. */
    private void reset() {
        if (knight != null && !knight.isRemoved()) knight.discard();
        knight = null;
        fighting = false;
        waking = -1;
        empty = 0;
        fighters.clear();
        inside.clear();
        open(true);
    }

    private void forget() {
        reset();
        ARENAS.remove(id, this);
    }

    /** O Cavaleiro caiu: guarda a vitória, abre a passagem e dá um Fragmento a cada participante. */
    void victory() {
        if (over) return;
        over = true;
        KnightData.of(level).defeat(id.pos());
        ARENAS.remove(id, this);
        open(true);
        KnightCollapse.start(level, id, piece, seals);
        for (UUID u : fighters) {
            if (level.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p && p.isAlive()) give(p);
            else KnightData.of(level).owe(u);                                   // morto ou fora do servidor: recebe quando voltar
        }
    }

    private static void give(ServerPlayer p) {
        ItemStack page = new ItemStack(DungeonContent.ILLEGIBLE_FRAGMENT.get());
        if (!p.addItem(page)) Block.popResource(p.level(), p.blockPosition(), page);
    }

    private static void payOwed(Player player) {
        if (!(player instanceof ServerPlayer p) || !p.isAlive()) return;
        for (ServerLevel l : p.level().getServer().getAllLevels()) while (KnightData.of(l).pay(p.getUUID())) give(p);
    }
}
