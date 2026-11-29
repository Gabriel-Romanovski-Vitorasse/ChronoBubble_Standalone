package com.gabriel.chronobubble;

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

    static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    static String seconds(double s) {
        return String.format(Locale.ROOT, "%.1f", s);
    }

    static void arm(ServerPlayer p) {
        if (!TimeMagic.canAfford(p, Config.f(Config.STEAL_PUNCH_MANA), 0)) {
            bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        ARMED.put(p.getUUID(), p.level().getGameTime() + Math.round(Config.PUNCH_ARMED_SECONDS.get() * 20.0D));
        bar(p, ChatFormatting.AQUA, "steal_armed", seconds(Config.PUNCH_ARMED_SECONDS.get()));
    }

    /** O soco armado acertou: dano extra (mágico) e Time para quem bateu. */
    static void onHit(ServerPlayer p, LivingEntity target) {
        Long until = ARMED.remove(p.getUUID());
        if (until == null || p.level().getGameTime() > until) return;
        if (!TimeMagic.canAfford(p, Config.f(Config.STEAL_PUNCH_MANA), 0)) {
            bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        TimeMagic.spend(p, Config.f(Config.STEAL_PUNCH_MANA), 0);
        ServerLevel level = (ServerLevel) p.level();
        target.hurtServer(level, p.damageSources().indirectMagic(p, p), Config.f(Config.STEAL_PUNCH_DAMAGE));
        gain(p, Config.STEAL_PUNCH_TIME.get());
        stealParticles(level, target, 14);
    }

    static void throwOrb(ServerPlayer p) {
        long now = p.level().getGameTime();
        Long ready = THROW_READY.get(p.getUUID());
        if (ready != null && now < ready) {
            bar(p, ChatFormatting.GRAY, "cooldown", seconds((ready - now) / 20.0D));
            return;
        }
        if (!TimeMagic.canAfford(p, Config.f(Config.STEAL_THROW_MANA), 0)) {
            bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        TimeMagic.spend(p, Config.f(Config.STEAL_THROW_MANA), 0);
        THROW_READY.put(p.getUUID(), now + Config.THROW_COOLDOWN_TICKS.get());
        Payloads.cooldown(p, Payloads.STEAL, Config.THROW_COOLDOWN_TICKS.get());
        StasisOrb orb = new StasisOrb(p.level(), p);
        orb.steal = true;
        orb.shootFromRotation(p, p.getXRot(), p.getYRot(), 0.0F, Config.f(Config.THROW_SPEED), 0.5F);
        p.level().addFreshEntity(orb);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_PEARL_THROW, SoundSource.PLAYERS, 0.8F, 0.9F);
    }

    /** A esfera do Time Steal acertou: drena parte da vida e dá Time a quem arremessou. */
    static void orbHit(ServerPlayer p, LivingEntity target) {
        float drain = StealRules.drain(target.getHealth(), Config.f(Config.STEAL_THROW_FRACTION), Config.f(Config.STEAL_THROW_CAP));
        if (drain <= 0.0F) return;
        ServerLevel level = (ServerLevel) p.level();
        target.hurtServer(level, p.damageSources().indirectMagic(p, p), drain);
        int time = StealRules.timeFor(drain, Config.f(Config.STEAL_TIME_PER_HP));
        gain(p, time);
        stealParticles(level, target, 20);
        bar(p, ChatFormatting.AQUA, "steal_gain", time);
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

    static void forget(UUID player) {
        ARMED.remove(player);
        THROW_READY.remove(player);
    }
}
