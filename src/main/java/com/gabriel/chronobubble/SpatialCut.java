package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Corte Espacial (slot 1): o espaço se abre como vidro e recorta o que estiver no caminho, inclusive blocos (que voltam
 * sozinhos, veja {@link SpatialErase}). Parte do dano ignora a armadura (o espaço é cortado, não o corpo).
 * <ul>
 *   <li>tecla: um corte à frente;</li>
 *   <li>Shift: corte e passo, o mago reaparece do outro lado do corte;</li>
 *   <li>Alt: sequência de cortes, cada um com um passo, e um corte a mais por Fragmento de Espaço.</li>
 * </ul>
 */
final class SpatialCut {
    static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ChronoBubble.id("spatial_cut"));
    /** Chaves das recargas (cada variação tem a sua, todas mostradas no slot 1). */
    private static final int KEY_CUT = 0, KEY_STEP = 10, KEY_SEQUENCE = 20;
    /** Meia abertura do cone do corte (graus). */
    private static final double CONE_DEGREES = 25.0D;

    /** Sequências em andamento: quantos cortes faltam e quando sai o próximo. */
    private static final class Sequence {
        int left;
        long next;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim;

        Sequence(int left, long next, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim) {
            this.left = left;
            this.next = next;
            this.dim = dim;
        }
    }

    private static final Map<UUID, Sequence> SEQUENCES = new HashMap<>();

    private SpatialCut() {
    }

    static void cast(ServerPlayer p, int mode) {
        if (mode == Payloads.SHIFT) step(p);
        else if (mode == Payloads.ALT) sequence(p);
        else if (SpatialMagic.pay(p, KEY_CUT, SpatialMagic.CUT, SpatialConfig.CUT_MANA.get(), SpatialConfig.CUT_COOLDOWN.get())) {
            cut(p);
        }
    }

    // ---------------------------------------------------------------- o corte

    /** Um corte à frente: apaga a fenda nos blocos, fere quem está no cone e dá um fragmento se acertou alguém. */
    static void cut(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        double range = SpatialConfig.CUT_RANGE.get();
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        List<BlockPos> path = new ArrayList<>();
        int[][] line = SpatialShapes.line(eye.x, eye.y, eye.z, dir.x, dir.y, dir.z, range);
        for (int i = 1; i < line.length; i++) path.add(new BlockPos(line[i][0], line[i][1], line[i][2]));
        SpatialErase.erase(p, level, path, SpatialConfig.CUT_ERASE_LIMIT.get());

        double cos = Math.cos(Math.toRadians(CONE_DEGREES));
        boolean hit = false;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range + 1.0D),
                e -> e != p && e.isAlive() && Combat.canHurt(p, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > range + e.getBbWidth() * 0.5D || dist < 1.0E-4D) continue;
            if (to.scale(1.0D / dist).dot(dir) < cos) continue;
            if (!p.hasLineOfSight(e)) continue;
            hurt(p, e);
            hit = true;
        }
        if (hit) SpaceFragments.add(p);
        Vec3 end = eye.add(dir.scale(range));
        fx(level, Payloads.SpatialFx.CUT, p, eye.add(dir.scale(0.8D)).subtract(0, 0.25D, 0), end.subtract(0, 0.25D, 0), 8);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.6F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7F, 0.6F);
    }

    /** Dano do corte: parte ignora a armadura ({@link SpatialRules#blendArmor}). */
    static void hurt(ServerPlayer p, LivingEntity e) {
        ServerLevel level = (ServerLevel) p.level();
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE), p);
        float raw = SpatialConfig.CUT_DAMAGE.get().floatValue();
        float toughness = e.getAttributes().hasAttribute(Attributes.ARMOR_TOUGHNESS) ? (float) e.getAttributeValue(Attributes.ARMOR_TOUGHNESS) : 0.0F;
        float armored = CombatRules.getDamageAfterAbsorb(e, raw, source, e.getArmorValue(), toughness);
        e.hurtServer(level, source, SpatialRules.blendArmor(raw, armored, SpatialConfig.CUT_PIERCE.get().floatValue()));
    }

    // ---------------------------------------------------------------- corte e passo (Shift)

    static void step(ServerPlayer p) {
        if (!SpatialMagic.COOLDOWNS.ready(p, KEY_STEP)) return;
        Vec3 dir = flat(p);
        if (dir == null) return;
        int max = SpatialConfig.STEP_RANGE.get();
        int d = SpatialShapes.stepDistance(passable(p, dir, max), max);
        if (d == 0) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_no_room");
            return;
        }
        if (!SpatialMagic.pay(p, KEY_STEP, SpatialMagic.CUT, SpatialConfig.STEP_MANA.get(), SpatialConfig.STEP_COOLDOWN.get())) return;
        move(p, dir, d, true);
    }

    /**
     * Leva o mago {@code d} blocos na direção {@code dir}: apaga os blocos do caminho, fere quem estava nele (se
     * {@code hurt}) e desenha o passo.
     */
    private static void move(ServerPlayer p, Vec3 dir, int d, boolean hurt) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position(), dest = from.add(dir.scale(d));
        List<BlockPos> path = new ArrayList<>();
        for (int i = 1; i <= d; i++) {
            BlockPos feet = BlockPos.containing(from.add(dir.scale(i)));
            path.add(feet);
            path.add(feet.above());
        }
        SpatialErase.erase(p, level, path, path.size());
        if (hurt) {
            boolean hit = false;
            AABB box = new AABB(from, dest).inflate(0.6D, 0.0D, 0.6D).expandTowards(0, p.getBbHeight(), 0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive() && Combat.canHurt(p, e))) {
                hurt(p, e);
                hit = true;
            }
            if (hit) SpaceFragments.add(p);
        }
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        fx(level, Payloads.SpatialFx.STEP, p, from.add(mid), dest.add(mid), 10);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        level.playSound(null, from.x, from.y, from.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.7F, 1.2F);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.6F);
    }

    /** A direção para onde o mago olha, só na horizontal (null se olha reto para cima ou para baixo). */
    private static Vec3 flat(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, 0, look.z);
        return flat.lengthSqr() < 1.0E-4D ? null : flat.normalize();
    }

    /**
     * Para cada bloco à frente (1 a {@code max}), se o mago pode ficar ali: os dois blocos do corpo vazios ou que o corte
     * pode apagar, o chão de baixo não é lava e dentro dos limites de altura do mundo.
     */
    private static boolean[] passable(ServerPlayer p, Vec3 dir, int max) {
        ServerLevel level = (ServerLevel) p.level();
        boolean[] out = new boolean[max];
        Set<BlockPos> seen = new HashSet<>();
        for (int i = 1; i <= max; i++) {
            BlockPos feet = BlockPos.containing(p.position().add(dir.scale(i)));
            boolean ok = level.isInWorldBounds(feet) && level.isInWorldBounds(feet.above())
                    && open(p, level, feet, seen) && open(p, level, feet.above(), seen)
                    && !level.getBlockState(feet.below()).is(net.minecraft.world.level.block.Blocks.LAVA)
                    && !level.getBlockState(feet).is(net.minecraft.world.level.block.Blocks.LAVA);
            out[i - 1] = ok;
        }
        return out;
    }

    private static boolean open(ServerPlayer p, ServerLevel level, BlockPos pos, Set<BlockPos> seen) {
        BlockState s = level.getBlockState(pos);
        if (s.getCollisionShape(level, pos).isEmpty() && s.getFluidState().isEmpty()) return true;
        return seen.add(pos) && SpatialErase.canErase(p, level, pos);
    }

    // ---------------------------------------------------------------- sequência (Alt)

    static void sequence(ServerPlayer p) {
        if (SEQUENCES.containsKey(p.getUUID())) return;
        if (!SpatialMagic.pay(p, KEY_SEQUENCE, SpatialMagic.CUT, SpatialConfig.SEQUENCE_MANA.get(), SpatialConfig.SEQUENCE_COOLDOWN.get())) return;
        int extra = SpaceFragments.spend(p, SpatialConfig.SEQUENCE_MAX_EXTRA.get());
        int n = SpatialRules.sequenceCuts(extra, SpatialConfig.SEQUENCE_BASE.get(), SpatialConfig.SEQUENCE_MAX_EXTRA.get());
        SEQUENCES.put(p.getUUID(), new Sequence(n, p.level().getGameTime(), p.level().dimension()));
    }

    static void tick(MinecraftServer server) {
        if (SEQUENCES.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Sequence>> it = SEQUENCES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Sequence> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Sequence s = e.getValue();
            if (p == null || !p.isAlive() || p.level().dimension() != s.dim || !Magic.SPATIAL.equals(TimeMagic.magic(p))) {
                it.remove();
                continue;
            }
            if (p.level().getGameTime() < s.next) continue;
            cut(p);
            Vec3 dir = flat(p);
            int stepMax = (int) Math.round(SpatialConfig.SEQUENCE_STEP.get());
            if (dir != null && stepMax > 0) {
                int d = SpatialShapes.stepDistance(passable(p, dir, stepMax), stepMax);
                if (d > 0) move(p, dir, d, false);
            }
            s.left--;
            s.next = p.level().getGameTime() + SpatialConfig.SEQUENCE_INTERVAL.get();
            if (s.left <= 0) it.remove();
        }
    }

    static void forget(UUID player) {
        SEQUENCES.remove(player);
    }

    static void clear() {
        SEQUENCES.clear();
    }

    private static void fx(ServerLevel level, int kind, ServerPlayer p, Vec3 a, Vec3 b, int ticks) {
        PacketDistributor.sendToPlayersNear(level, null, p.getX(), p.getY(), p.getZ(), 64.0D, new Payloads.SpatialFx(kind, p.getId(), a, b, ticks));
    }
}
