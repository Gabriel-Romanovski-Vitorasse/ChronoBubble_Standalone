package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sacrifício do Cubo (slot 3), inspirado no Spaces Sacrifice: o espaço é recortado em caixas de vidro.
 * <ul>
 *   <li>toque: um poliedro (3×3×15) que sai da frente do mago na direção do olhar e apaga tudo o que estiver dentro;</li>
 *   <li>Alt: um cubo grande onde se mira, gastando Fragmentos de Espaço;</li>
 *   <li>Shift: a prisão de vidro.</li>
 * </ul>
 * Os dois golpes têm tensão (as arestas se traçando) e o dano sai no estalo, como o Corte.
 */
final class SpaceCube {
    private static final int KEY_PRISM = 2, KEY_BIG = 12, KEY_PRISON = 22;

    /** Uma caixa orientada: começa em {@code origin}, vai {@code length} em {@code dir}, seção {@code width × height}. */
    record Box(Vec3 origin, Vec3 dir, double width, double height, double length) {
        Vec3 side() {
            Vec3 s = dir.cross(new Vec3(0, 1, 0));
            return s.lengthSqr() < 1.0E-6D ? new Vec3(1, 0, 0) : s.normalize();
        }

        Vec3 up() {
            return side().cross(dir).normalize();
        }

        Vec3 center() {
            return origin.add(dir.scale(length / 2.0D));
        }

        /** A caixa alinhada que envolve esta. */
        AABB bounds() {
            Vec3 a = side().scale(width / 2.0D), b = up().scale(height / 2.0D), end = origin.add(dir.scale(length));
            AABB box = new AABB(origin, end);
            double ex = Math.abs(a.x) + Math.abs(b.x), ey = Math.abs(a.y) + Math.abs(b.y), ez = Math.abs(a.z) + Math.abs(b.z);
            return box.inflate(ex, ey, ez);
        }

        /** O centro do corpo de {@code e} está dentro da caixa (alargada pela metade do corpo)? */
        boolean holds(LivingEntity e) {
            Vec3 p = e.getBoundingBox().getCenter().subtract(origin);
            double along = p.dot(dir), w = e.getBbWidth() / 2.0D, h = e.getBbHeight() / 2.0D;
            return along >= -w && along <= length + w && Math.abs(p.dot(side())) <= width / 2.0D + w && Math.abs(p.dot(up())) <= height / 2.0D + h;
        }
    }

    /** Um golpe em tensão: a caixa fica presa onde foi lançada e estala depois de {@code windup} ticks. */
    private record Pending(Box box, int[][] blocks, float damage, int eraseLimit, long castAt, int windup, ResourceKey<Level> dim) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private SpaceCube() {
    }

    static void cast(ServerPlayer p, int mode) {
        if (PENDING.containsKey(p.getUUID())) return;
        if (mode == Payloads.SHIFT) prison(p);
        else if (mode == Payloads.ALT) bigCube(p);
        else prism(p);
    }

    // ---------------------------------------------------------------- poliedro (toque)

    private static void prism(ServerPlayer p) {
        if (!SpatialMagic.pay(p, KEY_PRISM, SpatialMagic.CUBE, SpatialConfig.PRISM_MANA.get(), SpatialConfig.PRISM_COOLDOWN.get())) return;
        Vec3 dir = p.getViewVector(1.0F).normalize(), origin = p.getEyePosition().add(dir);
        Box box = new Box(origin, dir, SpatialConfig.PRISM_WIDTH.get(), SpatialConfig.PRISM_HEIGHT.get(), SpatialConfig.PRISM_LENGTH.get());
        int[][] blocks = SpatialShapes.prism(origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, box.width(), box.height(), box.length());
        prepare(p, box, blocks, SpatialConfig.PRISM_DAMAGE.get().floatValue(), SpatialConfig.PRISM_ERASE_LIMIT.get(), SpatialConfig.PRISM_WINDUP.get());
    }

    // ---------------------------------------------------------------- cubo grande (Alt)

    private static void bigCube(ServerPlayer p) {
        if (!SpatialMagic.COOLDOWNS.ready(p, KEY_BIG)) return;
        int cost = SpatialConfig.BIG_CUBE_FRAGMENTS.get();
        if (!SpatialRules.canAffordFragments(SpaceFragments.count(p), cost)) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_no_fragments", cost);
            return;
        }
        double range = SpatialConfig.BIG_CUBE_RANGE.get();
        LivingEntity target = SpatialAim.entity(p, range);
        BlockPos c = BlockPos.containing(target != null ? target.getBoundingBox().getCenter() : SpatialAim.point(p, range));
        if (!SpatialMagic.pay(p, KEY_BIG, SpatialMagic.CUBE, SpatialConfig.BIG_CUBE_MANA.get(), SpatialConfig.BIG_CUBE_COOLDOWN.get())) return;
        SpaceFragments.spend(p, cost);
        int size = SpatialConfig.BIG_CUBE_SIZE.get() | 1;
        Vec3 center = Vec3.atCenterOf(c);
        Box box = new Box(center.subtract(size / 2.0D, 0, 0), new Vec3(1, 0, 0), size, size, size);
        prepare(p, box, SpatialShapes.cube(c.getX(), c.getY(), c.getZ(), size), SpatialConfig.BIG_CUBE_DAMAGE.get().floatValue(),
                SpatialConfig.BIG_CUBE_ERASE_LIMIT.get(), SpatialConfig.BIG_CUBE_WINDUP.get());
    }

    // ---------------------------------------------------------------- tensão e estalo

    private static void prepare(ServerPlayer p, Box box, int[][] blocks, float damage, int eraseLimit, int windup) {
        ServerLevel level = (ServerLevel) p.level();
        Pending c = new Pending(box, blocks, damage, eraseLimit, level.getGameTime(), windup, level.dimension());
        if (windup <= 0) {
            snap(p, c);
            return;
        }
        PENDING.put(p.getUUID(), c);
        send(level, p, Payloads.SpatialBox.TENSION, box, windup);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.5F);
        Vec3 m = box.center();
        level.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.8F);
    }

    /** O estalo: apaga os blocos da caixa (do mais perto ao mais longe), fere quem está dentro e desenha o golpe. */
    private static void snap(ServerPlayer p, Pending c) {
        ServerLevel level = (ServerLevel) p.level();
        List<BlockPos> positions = new ArrayList<>(c.blocks().length);
        for (int[] b : c.blocks()) positions.add(new BlockPos(b[0], b[1], b[2]));
        SpatialErase.erase(p, level, positions, c.eraseLimit());
        boolean hit = false;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, c.box().bounds().inflate(1.0D),
                e -> e != p && e.isAlive() && com.gabriel.chronobubble.common.Combat.canHurt(p, e) && c.box().holds(e))) {
            SpatialCut.hurt(p, e, c.damage());
            hit = true;
        }
        if (hit) SpaceFragments.add(p);
        send(level, p, Payloads.SpatialBox.SNAP, c.box(), CubeTimeline.TOTAL);
        Vec3 m = c.box().center();
        level.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.6F, 0.7F);
        level.playSound(null, m.x, m.y, m.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.4F, 0.5F);
        level.playSound(null, m.x, m.y, m.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    private static void send(ServerLevel level, ServerPlayer p, int kind, Box box, int ticks) {
        Vec3 m = box.center();
        PacketDistributor.sendToPlayersNear(level, null, m.x, m.y, m.z, 96.0D, new Payloads.SpatialBox(kind, p.getId(), box.origin(), box.dir(),
                (float) box.width(), (float) box.height(), (float) box.length(), ticks));
    }

    // ---------------------------------------------------------------- prisão (Shift): Task 5

    private static void prison(ServerPlayer p) {
        Messages.bar(p, ChatFormatting.GRAY, "spatial_soon");
    }

    // ---------------------------------------------------------------- tick

    static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Pending> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Pending c = e.getValue();
            if (p == null || !p.isAlive() || p.level().dimension() != c.dim() || !Magic.SPATIAL.equals(TimeMagic.magic(p))) {
                it.remove();
                continue;
            }
            if (!CutTimeline.due(p.level().getGameTime(), c.castAt(), c.windup())) continue;
            it.remove();
            snap(p, c);
        }
    }

    static void forget(UUID player) {
        PENDING.remove(player);
    }

    static void clear() {
        PENDING.clear();
    }
}
