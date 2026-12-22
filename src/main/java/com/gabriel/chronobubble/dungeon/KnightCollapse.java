package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.AlchemyMagic;
import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * O desabamento da arena depois da vitória: o chão cai do trono para a porta, pedras despencam, e no fim os escombros
 * fecham a passagem para sempre. Quem cai, quem fica até o fim e os itens do chão vão para a sala dos selos. Que a arena
 * está caindo fica salvo ({@link KnightData}): se o servidor parar ou a área descarregar no meio, a próxima visita termina.
 */
final class KnightCollapse {
    static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ChronoBubble.id("collapse"));
    /** Rocha e terra naturais: só isto é cavado embaixo da arena (nunca outra sala nem construção de jogador). */
    private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, ChronoBubble.id("collapse_ground"));
    /** Do fim da luta até tremer: a queda do Cavaleiro e mais 5 s. */
    private static final int DELAY = VoidKnight.DEATH_TICKS + 100;
    static final int PIT = 5;
    private static final int TOP = 13, ROCK_EVERY = 12;
    /** Sem avisar vizinhos: a sala inteira cai, e nada deve se soltar ou escorrer por conta de cada bloco. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final Map<GlobalPos, KnightCollapse> RUNNING = new HashMap<>();

    private record Rock(int x, int y, int z, int at) {
    }

    private final ServerLevel level;
    private final GlobalPos id;
    private final BoundingBox box;
    private final BlockPos origin, safe;
    private final Rotation rotation;
    private final int total;
    private final List<Rock> rocks = new ArrayList<>();
    private ServerBossEvent bar;
    private int time = -DELAY;
    /** Sair à força fere? (não, quando é só o acerto de um desabamento interrompido) */
    private boolean hurts = true;

    private KnightCollapse(ServerLevel level, GlobalPos id, PoolElementStructurePiece arena, BlockPos safe) {
        this.level = level;
        this.id = id;
        this.box = arena.getBoundingBox();
        this.origin = arena.getPosition();
        this.rotation = arena.getRotation();
        this.safe = safe;
        this.total = CollapseConfig.SECONDS.get() * 20;
    }

    static void register(IEventBus bus) {
        bus.addListener((LevelTickEvent.Post e) -> {
            if (!(e.getLevel() instanceof ServerLevel level) || RUNNING.isEmpty()) return;
            for (KnightCollapse c : List.copyOf(RUNNING.values())) if (c.level == level) c.tick();
        });
        bus.addListener((ServerStoppedEvent e) -> RUNNING.clear());
    }

    /** O Cavaleiro caiu. */
    static void start(ServerLevel level, GlobalPos id, PoolElementStructurePiece arena, BlockPos safe) {
        if (!CollapseConfig.ENABLED.get()) return;
        KnightData.of(level).collapse(id.pos(), false);
        RUNNING.put(id, new KnightCollapse(level, id, arena, safe));
    }

    /** Alguém está na arena ou na sala dos selos: termina um desabamento interrompido. A arena já caiu? */
    static boolean visit(ServerLevel level, BlockPos dungeon, PoolElementStructurePiece arena, BlockPos safe) {
        KnightData data = KnightData.of(level);
        GlobalPos id = GlobalPos.of(level.dimension(), dungeon.immutable());
        if (data.collapsing(id.pos()) && !RUNNING.containsKey(id)) {
            KnightCollapse c = new KnightCollapse(level, id, arena, safe);
            if (c.ready()) c.finish(false);                                     // parou por causa do servidor: ninguém se fere
        }
        return data.collapsed(id.pos());
    }

    private BlockPos at(int x, int y, int z) {
        return StructureTemplate.transform(new BlockPos(x, y, z), Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
    }

    /** A arena e a sala para onde tudo vai estão carregadas, com as entidades? */
    private boolean ready() {
        if (!level.hasChunksAt(box.minX(), box.minZ(), box.maxX(), box.maxZ()) || !level.isPositionEntityTicking(safe)) return false;
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) if (!level.areEntitiesLoaded(ChunkPos.pack(x, z))) return false;
        }
        return true;
    }

    private void tick() {
        if (!ready()) {                                                         // todos foram embora: termina na próxima visita
            stop();
            return;
        }
        time++;
        if (time < 0) return;
        if (time >= total) {
            finish(true);
            return;
        }
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (counts(p) && box.isInside(p.blockPosition())) here.add(p);
        if (time == 0) {
            for (ServerPlayer p : here) Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "collapse_start");
            sound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 0.5F);
        }
        if (time % 30 == 0) sound(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 0.5F);
        countdown();
        floor(time);
        rocks(here);
        rescue(false);
    }

    private void countdown() {
        if (bar == null) bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        if (time % 20 == 0) bar.setName(Component.translatable("msg.chrono_bubble.collapse_bar", (total - time) / 20));
        if (time % 5 != 0) return;
        bar.setProgress(1.0F - (float) time / total);
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && box.isInside(p.blockPosition())) bar.addPlayer(p);
            else bar.removePlayer(p);
        }
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (p.level() != level || p.isRemoved() || !p.isAlive()) bar.removePlayer(p);
    }

    /** As casas que racham e as que somem neste tick. */
    private void floor(int now) {
        boolean heard = false;
        for (int x = 0; x < CollapseRules.SIZE; x++) {
            for (int z = 0; z < CollapseRules.SIZE; z++) {
                int t = CollapseRules.fallsAt(x, z, total);
                if (t < 0) continue;
                if (t - CollapseRules.WARN == now) crack(x, z);
                if (t != now) continue;
                BlockPos p = at(x, 0, z);
                if ((x + z) % 2 == 0) debris(Vec3.atBottomCenterOf(p.above()), 5);
                drop(x, z);
                if (!heard) level.playSound(null, p, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.2F, 0.6F);
                heard = true;
            }
        }
    }

    /** O chão da casa (ou o degrau, o entulho e o trono em cima dela) racha em roxo. */
    private void crack(int x, int z) {
        level.setBlock(at(x, surface(x, z), z), Blocks.CRYING_OBSIDIAN.defaultBlockState(), QUIET);
    }

    /** A altura do bloco em que se pisa na casa: o chão, ou até três blocos cheios em cima dele. */
    private int surface(int x, int z) {
        int y = 0;
        while (y < 3 && level.getBlockState(at(x, y + 1, z)).isCollisionShapeFullBlock(level, at(x, y + 1, z))) y++;
        return y;
    }

    /** O chão, o que está de pé em cima dele e um pouco da rocha embaixo. */
    private void drop(int x, int z) {
        int up = 1;
        while (up < TOP && !level.getBlockState(at(x, up, z)).isAir()) up++;
        for (int y = up - 1; y >= 0; y--) {
            level.setBlock(at(x, y, z), Blocks.AIR.defaultBlockState(), QUIET);
            AlchemyMagic.forget(level, at(x, y, z));
        }
        for (int y = -1; y >= -PIT; y--) {
            BlockPos p = at(x, y, z);
            AlchemyMagic.forget(level, p);
            if (level.getBlockState(p).is(GROUND)) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        }
    }

    private void rocks(List<ServerPlayer> here) {
        RandomSource rnd = level.getRandom();
        if (time % ROCK_EVERY == 0 && time + CollapseRules.ROCK_WARN < total) {
            int x = rnd.nextInt(CollapseRules.SIZE), z = rnd.nextInt(CollapseRules.SIZE);
            if (!here.isEmpty() && rnd.nextInt(3) > 0) {                        // duas em cada três miram alguém
                BlockPos p = here.get(rnd.nextInt(here.size())).blockPosition();
                for (int i = 0; i < CollapseRules.SIZE * CollapseRules.SIZE; i++) {
                    BlockPos q = at(i % CollapseRules.SIZE, 0, i / CollapseRules.SIZE);
                    if (q.getX() != p.getX() || q.getZ() != p.getZ()) continue;
                    x = i % CollapseRules.SIZE;
                    z = i / CollapseRules.SIZE;
                }
            }
            if (CollapseRules.fallsAt(x, z, total) > time + CollapseRules.ROCK_WARN) {
                int y = surface(x, z) + 1;
                rocks.add(new Rock(x, y, z, time + CollapseRules.ROCK_WARN));
                Vec3 c = Vec3.atBottomCenterOf(at(x, y, z));
                PacketDistributor.sendToPlayersNear(level, null, c.x, c.y, c.z, 48.0D,
                        new Payloads.KnightFx(Payloads.KnightFx.ROCK, c, Vec3.ZERO, 1.0F, 0.0F, CollapseRules.ROCK_WARN));
            }
        }
        rocks.removeIf(r -> {
            if (r.at > time) return false;
            Vec3 c = Vec3.atBottomCenterOf(at(r.x, r.y, r.z));
            debris(c, 14);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.5F, 0.5F);
            for (ServerPlayer p : here) if (CollapseRules.rockHits(p.getX() - c.x, p.getZ() - c.z, p.getY() - c.y)) hurt(p);
            return true;
        });
    }

    /** Leva para a sala dos selos quem caiu no buraco e os itens que perderam o chão (no fim, tudo o que está na arena). */
    private void rescue(boolean all) {
        AABB area = new AABB(box.minX(), box.minY() - PIT - 1, box.minZ(), box.maxX() + 1, all ? box.maxY() + 1 : box.minY() + 0.6D, box.maxZ() + 1);
        for (Entity e : level.getEntities((Entity) null, area, e -> !(e instanceof Enemy) && !(e instanceof Player p && !counts(p)))) {
            if (!area.contains(e.position()) || !(all && e.getY() >= box.minY()) && !hole(level, e.blockPosition(), box.minY()) || e.isPassenger() && !(e instanceof Player)) continue;
            move(e);
        }
    }

    /** Está num buraco aberto pelo desabamento? (e não num túnel que alguém cavou embaixo da arena) */
    static boolean hole(ServerLevel level, BlockPos pos, int floor) {
        for (int y = pos.getY(); y <= floor; y++) if (!level.getBlockState(pos.atY(y)).isAir()) return false;
        return true;
    }

    private void move(Entity e) {
        e.stopRiding();
        e.resetFallDistance();
        e.setDeltaMovement(Vec3.ZERO);
        e.teleportTo(safe.getX() + 0.5D, safe.getY(), safe.getZ() + 0.5D);
        if (e instanceof ServerPlayer p) {
            Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "collapse_out");
            if (hurts) hurt(p);
        }
    }

    /** O que sobrou cai de uma vez, todos saem e os escombros tomam a passagem. */
    private void finish(boolean hurt) {
        hurts = hurt;
        rescue(true);
        for (int x = 0; x < CollapseRules.SIZE; x++) {
            for (int z = 0; z < CollapseRules.SIZE; z++) if (CollapseRules.fallsAt(x, z, total) >= 0) drop(x, z);
        }
        Block[] rubble = { Blocks.COBBLED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE, Blocks.CRACKED_DEEPSLATE_TILES };
        for (int x = 13; x <= 15; x++) {
            for (int z = 0; z < CollapseRules.DOORSTEP; z++) {
                for (int y = 1; y <= KnightArena.DOOR_HEIGHT; y++) {
                    AlchemyMagic.forget(level, at(x, y, z));
                    level.setBlock(at(x, y, z), rubble[level.getRandom().nextInt(rubble.length)].defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        rescue(true);                                                           // o que o chão soltou ao cair (baús postos no criativo)
        debris(Vec3.atBottomCenterOf(at(14, 2, 0)), 40);
        level.playSound(null, at(14, 2, 0), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0F, 0.6F);
        KnightData.of(level).collapse(id.pos(), true);
        stop();
    }

    private void stop() {
        if (bar != null) bar.removeAllPlayers();
        RUNNING.remove(id, this);
    }

    private static boolean counts(Player p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    private void hurt(ServerPlayer p) {
        p.hurtServer(level, new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE)), CollapseConfig.DAMAGE.get().floatValue());
    }

    private void debris(Vec3 at, int count) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLED_DEEPSLATE.defaultBlockState()), at.x, at.y + 0.2D, at.z, count, 0.5D, 0.2D, 0.5D, 0.1D);
    }

    private void sound(net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
        level.playSound(null, at(14, 6, 14), s, SoundSource.BLOCKS, volume, pitch);
    }
}
