package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Apodrecimento (Alt + Time Steal): o alvo na mira "sente o tempo passar" por alguns segundos. A cada pulso (meio
 * segundo) leva uma parte do dano e quem lançou ganha uma parte do Time. Cinzas, fumaça e lentidão enquanto dura.
 */
public final class TimeRot {
    private static final class Rot {
        final LivingEntity target;
        final UUID attacker;
        float damageLeft;
        int timeLeft, pulsesLeft, gained;
        long nextPulse;

        Rot(LivingEntity target, UUID attacker, float damage, int time, int pulses, long firstPulse) {
            this.target = target;
            this.attacker = attacker;
            this.damageLeft = damage;
            this.timeLeft = time;
            this.pulsesLeft = pulses;
            this.nextPulse = firstPulse;
        }
    }

    private static final List<Rot> ROTS = new ArrayList<>();
    private static final Map<UUID, Long> READY = new HashMap<>();

    private TimeRot() {
    }

    static void cast(ServerPlayer p) {
        long now = p.level().getGameTime();
        Long ready = READY.get(p.getUUID());
        if (ready != null && now < ready) {
            Messages.bar(p, ChatFormatting.GRAY, "cooldown", Messages.seconds((ready - now) / 20.0D));
            return;
        }
        if (!TimeMagic.canAfford(p, Config.f(TimeConfig.ROT_MANA), 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        LivingEntity target = targetInSight(p, TimeConfig.ROT_REACH.get());
        if (target == null || target instanceof com.gabriel.chronobubble.dungeon.Archivist) {
            Messages.bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        TimeMagic.spend(p, Config.f(TimeConfig.ROT_MANA), 0);
        READY.put(p.getUUID(), now + TimeConfig.ROT_COOLDOWN_TICKS.get());
        Payloads.cooldown(p, Payloads.STEAL, TimeConfig.ROT_COOLDOWN_TICKS.get());
        int pulses = StealRules.pulsesFor((int) Math.round(TimeConfig.ROT_SECONDS.get() * 20.0D));
        ROTS.add(new Rot(target, p.getUUID(), Config.f(TimeConfig.ROT_DAMAGE), TimeConfig.ROT_TIME.get(), pulses, now + StealRules.PULSE_TICKS));
        particles((ServerLevel) p.level(), target, 18);
        p.level().playSound(null, target.getX(), target.getY(), target.getZ(), ChronoBubble.STASIS_END.get(), SoundSource.PLAYERS, 0.7F, 0.45F);
        Messages.bar(p, ChatFormatting.AQUA, "rot_start", target.getDisplayName());
    }

    /** Entidade viva na mira, até {@code reach} blocos e sem atravessar blocos (ou null). */
    static LivingEntity targetInSight(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getViewVector(1.0F).scale(reach));
        HitResult wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        AABB box = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, box,
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e != p, eye.distanceToSqr(end));
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    static void tick(MinecraftServer server) {
        if (ROTS.isEmpty()) return;
        for (Iterator<Rot> it = ROTS.iterator(); it.hasNext(); ) {
            Rot r = it.next();
            LivingEntity target = r.target;
            ServerPlayer attacker = server.getPlayerList().getPlayer(r.attacker);
            if (!target.isAlive() || attacker == null || !(target.level() instanceof ServerLevel level)) {
                finish(r, attacker);
                it.remove();
                continue;
            }
            long now = level.getGameTime();
            if (now % 2 == 0) particles(level, target, 3);
            if (now % 10 == 0) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, 1, false, false, false));
            if (now < r.nextPulse) continue;
            float dmg = r.pulsesLeft <= 1 ? r.damageLeft : r.damageLeft / r.pulsesLeft;
            int time = StealRules.share(r.timeLeft, r.pulsesLeft);
            r.damageLeft -= dmg;
            r.timeLeft -= time;
            r.pulsesLeft--;
            r.nextPulse += StealRules.PULSE_TICKS;
            if (dmg > 0.0F) target.hurtServer(level, attacker.damageSources().indirectMagic(attacker, attacker), dmg);
            if (time > 0) {
                TimeSteal.gain(attacker, time);
                r.gained += time;
            }
            particles(level, target, 12);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), ChronoBubble.STASIS_END.get(), SoundSource.PLAYERS,
                    0.35F, 0.35F + 0.1F * r.pulsesLeft);
            if (r.pulsesLeft <= 0) {
                finish(r, attacker);
                it.remove();
            }
        }
    }

    private static void finish(Rot r, ServerPlayer attacker) {
        if (attacker != null && r.gained > 0) Messages.bar(attacker, ChatFormatting.AQUA, "steal_gain", r.gained);
    }

    private static void particles(ServerLevel level, Entity target, int count) {
        double y = target.getY() + target.getBbHeight() * 0.5D;
        double sx = target.getBbWidth() * 0.4D, sy = target.getBbHeight() * 0.35D;
        level.sendParticles(ParticleTypes.ASH, target.getX(), y, target.getZ(), count, sx, sy, sx, 0.01D);
        level.sendParticles(ParticleTypes.SMOKE, target.getX(), y, target.getZ(), Math.max(1, count / 3), sx, sy, sx, 0.005D);
    }

    static void clear() {
        ROTS.clear();
        READY.clear();
    }
}
