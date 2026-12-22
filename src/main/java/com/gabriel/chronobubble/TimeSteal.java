package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Time Steal: tirar o tempo de vida do alvo e transformá-lo em Time.
 * <ul>
 *   <li>tecla: arma o soco; o próximo golpe causa dano extra e rende Time;</li>
 *   <li>Shift: arremessa a esfera, que drena parte da vida do alvo (cada ponto vale Time);</li>
 *   <li>Alt: o alvo na mira apodrece ({@link TimeRot}): dano e Time chegam aos poucos.</li>
 * </ul>
 */
public final class TimeSteal {
    private static final Map<UUID, Long> ARMED = new HashMap<>();
    private static final Map<UUID, Long> THROW_READY = new HashMap<>();

    private TimeSteal() {
    }

    static void arm(ServerPlayer p) {
        if (!TimeMagic.canAfford(p, Config.f(TimeConfig.STEAL_PUNCH_MANA), 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        ARMED.put(p.getUUID(), p.level().getGameTime() + Math.round(TimeConfig.PUNCH_ARMED_SECONDS.get() * 20.0D));
        Messages.bar(p, ChatFormatting.AQUA, "steal_armed", Messages.seconds(TimeConfig.PUNCH_ARMED_SECONDS.get()));
    }

    /** O soco armado acertou: dano extra (mágico) e Time para quem bateu. */
    static void onHit(ServerPlayer p, LivingEntity target) {
        if (target instanceof com.gabriel.chronobubble.dungeon.Archivist) return;     // ele não perde vida: não há Time a tirar
        Long until = ARMED.remove(p.getUUID());
        if (until == null || p.level().getGameTime() > until) return;
        if (!TimeMagic.canAfford(p, Config.f(TimeConfig.STEAL_PUNCH_MANA), 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        TimeMagic.spend(p, Config.f(TimeConfig.STEAL_PUNCH_MANA), 0);
        ServerLevel level = (ServerLevel) p.level();
        target.hurtServer(level, p.damageSources().indirectMagic(p, p), Config.f(TimeConfig.STEAL_PUNCH_DAMAGE));
        gain(p, TimeConfig.STEAL_PUNCH_TIME.get());
        stealParticles(level, target, 14);
    }

    static void throwOrb(ServerPlayer p) {
        long now = p.level().getGameTime();
        Long ready = THROW_READY.get(p.getUUID());
        if (ready != null && now < ready) {
            Messages.bar(p, ChatFormatting.GRAY, "cooldown", Messages.seconds((ready - now) / 20.0D));
            return;
        }
        if (!TimeMagic.canAfford(p, Config.f(TimeConfig.STEAL_THROW_MANA), 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        TimeMagic.spend(p, Config.f(TimeConfig.STEAL_THROW_MANA), 0);
        THROW_READY.put(p.getUUID(), now + TimeConfig.THROW_COOLDOWN_TICKS.get());
        Payloads.cooldown(p, Payloads.STEAL, TimeConfig.THROW_COOLDOWN_TICKS.get());
        StasisOrb orb = new StasisOrb(p.level(), p);
        orb.steal = true;
        orb.shootFromRotation(p, p.getXRot(), p.getYRot(), 0.0F, Config.f(TimeConfig.THROW_SPEED), 0.5F);
        p.level().addFreshEntity(orb);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_PEARL_THROW, SoundSource.PLAYERS, 0.8F, 0.9F);
    }

    /** A esfera do Time Steal acertou: drena parte da vida e dá Time a quem arremessou. */
    static void orbHit(ServerPlayer p, LivingEntity target) {
        if (target instanceof com.gabriel.chronobubble.dungeon.Archivist) return;
        float drain = StealRules.drain(target.getHealth(), Config.f(TimeConfig.STEAL_THROW_FRACTION), Config.f(TimeConfig.STEAL_THROW_CAP));
        if (drain <= 0.0F) return;
        ServerLevel level = (ServerLevel) p.level();
        target.hurtServer(level, p.damageSources().indirectMagic(p, p), drain);
        int time = StealRules.timeFor(drain, Config.f(TimeConfig.STEAL_TIME_PER_HP));
        gain(p, time);
        stealParticles(level, target, 20);
        Messages.bar(p, ChatFormatting.AQUA, "steal_gain", time);
    }

    static void gain(ServerPlayer p, int time) {
        if (time <= 0) return;
        TimeData d = TimeMagic.get(p);
        TimeMagic.set(p, d.withTime(d.time() + time));
    }

    static void stealParticles(ServerLevel level, LivingEntity target, int count) {
        level.sendParticles(ParticleTypes.ENCHANT, target.getX(), target.getY() + target.getBbHeight() * 0.6D, target.getZ(),
                count, 0.4D, 0.5D, 0.4D, 0.6D);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ChronoBubble.STASIS_END.get(), SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    static void interrupt(ServerPlayer p) {
        ARMED.remove(p.getUUID());
    }

    static void forget(UUID player) {
        ARMED.remove(player);
        THROW_READY.remove(player);
    }
}
