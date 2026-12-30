package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Combat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Eletrizado: a marca que a Tenjolia, as Esferas Derrubadoras e o Campo Estático deixam em quem ferem. Vale só para o mago
 * que a deixou, dura alguns segundos e não se gasta; os outros golpes dele a aproveitam. Alvo molhado conta sempre.
 */
final class LightningStatic {
    private static final CrackBook<UUID> MARKS = new CrackBook<>();
    /** De quantos em quantos ticks um arco passa pelo corpo de quem está marcado. */
    private static final int ARC_EVERY = 8;

    private LightningStatic() {
    }

    /** O tempo é o da dimensão principal, igual em todas. */
    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    static void charge(ServerPlayer p, LivingEntity e) {
        int ticks = LightningConfig.STATIC_TICKS.get();
        if (ticks > 0 && e.isAlive()) MARKS.crack(p.getUUID(), e.getUUID(), now(p.level().getServer()) + ticks);
    }

    static boolean charged(ServerPlayer p, LivingEntity e) {
        return e.isInWaterOrRain() || MARKS.has(p.getUUID(), e.getUUID(), now(p.level().getServer()));
    }

    /** O inimigo eletrizado (nunca aldeão, animal ou bicho do mago) mais perto de {@code c}, até {@code r}; null se não há. */
    static LivingEntity nearest(ServerPlayer p, ServerLevel level, Vec3 c, double r, java.util.function.Predicate<LivingEntity> fits) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
                        e -> Combat.enemy(p, e) && middle(e).distanceToSqr(c) <= r * r && fits.test(e) && charged(p, e))
                .stream().min(Comparator.comparingDouble(e -> middle(e).distanceToSqr(c))).orElse(null);
    }

    static Vec3 middle(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() * 0.55D, 0);
    }

    /** Descarga num eletrizado: o raio salta dele para os inimigos mais perto, com parte do dano. */
    static void jump(ServerPlayer p, LivingEntity from) {
        ServerLevel level = (ServerLevel) from.level();
        double r = LightningConfig.JUMP_RANGE.get();
        Vec3 c = middle(from);
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
                e -> e != from && Combat.enemy(p, e) && middle(e).distanceToSqr(c) <= r * r && from.hasLineOfSight(e)
                        && ChronoZone.clipLight(level, c, middle(e), p) == null);
        near.stream().sorted(Comparator.comparingDouble(e -> middle(e).distanceToSqr(c))).limit(LightningConfig.JUMPS.get()).forEach(e -> {
            LightningMagic.drawBoltAt(level, c, middle(e), 0.06F);
            LightningMagic.shock(p, e, LightningConfig.BOLT_DAMAGE.get() * LightningConfig.JUMP_DAMAGE.get());
        });
    }

    static void tick(MinecraftServer server) {
        if (MARKS.size() == 0) return;
        long now = now(server);
        MARKS.expire(now);
        if (now % ARC_EVERY != 0) return;
        MARKS.removeIf((owner, target) -> {                                          // sem o mago, morto ou em outra dimensão
            ServerPlayer p = server.getPlayerList().getPlayer(owner);
            if (p == null || !p.isAlive() || !TimeMagic.lightning(p)) return true;
            if (!(((ServerLevel) p.level()).getEntity(target) instanceof LivingEntity e) || !e.isAlive()) return true;
            arc(e);
            return false;
        });
    }

    /** Um raio curto entre dois pontos do corpo. */
    private static void arc(LivingEntity e) {
        RandomSource r = e.getRandom();
        LightningMagic.drawBoltAt((ServerLevel) e.level(), onBody(e, r), onBody(e, r), 0.03F);
    }

    private static Vec3 onBody(LivingEntity e, RandomSource r) {
        double a = r.nextDouble() * Math.PI * 2, w = e.getBbWidth() * 0.6D;
        return e.position().add(Math.cos(a) * w, r.nextDouble() * e.getBbHeight(), Math.sin(a) * w);
    }

    /** Antimagia: quem está na área deixa de estar eletrizado. */
    static void negate(ServerLevel level, Vec3 c, double r, java.util.function.Predicate<UUID> spare) {
        if (MARKS.size() == 0) return;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r)))
            MARKS.removeIf((owner, target) -> target.equals(e.getUUID()) && !spare.test(owner));
    }

    static void forget(UUID player) {
        MARKS.forgetOwner(player);
    }

    static void clear() {
        MARKS.clear();
    }
}
