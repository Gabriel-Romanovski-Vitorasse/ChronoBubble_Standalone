package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Fx;
import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.gabriel.chronobubble.LightMagic.*;
import static com.gabriel.chronobubble.LightStored.*;
import static com.gabriel.chronobubble.LightForm.*;
import static com.gabriel.chronobubble.LightGliding.*;
import static com.gabriel.chronobubble.LightScabbard.*;
import static com.gabriel.chronobubble.LightArrow.*;
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Passo de Luz: o teleporte de luz (separado de {@link LightMagic}). */
public final class LightStep {
    private LightStep() {
    }

    // ---------- Passo de Luz ----------

    /** Teleporta até o ponto da mira (o bloco olhado, em cima dele, ou o ar no alcance). */
    static void step(ServerPlayer p) {
        Vec3 dest = aimedSpot(p, stepRange(p));
        if (dest == null) {
            Messages.bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        if (!pay(p, STEP, LightConfig.LIGHT_STEP_MANA.get(), LightConfig.LIGHT_STEP_COOLDOWN.get())) return;
        blink(p, dest);
    }

    /** Alcance do Passo de Luz (as Botas do Rei Mago levam 50% mais longe). */
    static double stepRange(ServerPlayer p) {
        return LightConfig.LIGHT_STEP_RANGE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D);
    }

    /** Onde dá para chegar na mira: em cima do bloco olhado, ou no ponto mais longe que caiba antes dele. */
    static Vec3 aimedSpot(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit instanceof net.minecraft.world.phys.BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK
                && bh.getDirection() == net.minecraft.core.Direction.UP) {
            Vec3 top = hit.getLocation();
            if (fits(p, top)) return top;
        }
        double max = hit.getType() == HitResult.Type.MISS ? range : hit.getLocation().distanceTo(eye) - 0.6D;
        for (double d = max; d >= 1.5D; d -= 0.5D) {
            Vec3 at = eye.add(look.scale(d)).subtract(0, p.getEyeHeight(), 0);
            if (fits(p, at)) return at;
        }
        return null;
    }

    static boolean fits(ServerPlayer p, Vec3 feet) {
        return p.level().noCollision(p, p.getBoundingBox().move(feet.subtract(p.position())));
    }

    /** O teleporte em si: rastro de luz, clarão na saída e na chegada. Não atravessa a Zona do Tempo de outro jogador. */
    static void blink(ServerPlayer p, Vec3 dest) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position();
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        Vec3 zone = ChronoZone.clipLight(level, from.add(mid), dest.add(mid), p);
        if (zone != null) {
            Vec3 dir = dest.subtract(from).normalize();
            Vec3 stop = zone.subtract(mid).subtract(dir.scale(0.8D));
            ChronoZone.frozenLight(level, zone, dir);
            if (stop.distanceToSqr(from) < 1.0D || !fits(p, stop)) {
                Messages.bar(p, ChatFormatting.GRAY, "light_zone_blocked");
                return;
            }
            dest = stop;
        }
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8), from.x, from.y + 1.0D, from.z, 1, 0, 0, 0, 0);
        draw(level, from.add(mid), dest.add(mid), 0.3D);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        level.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.0D, dest.z, 20, 0.3D, 0.6D, 0.3D, 0.1D);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 2.0F);
    }

    /** Shift: aparece nas costas do alvo na mira, já olhando para ele. */
    static void behind(ServerPlayer p) {
        LivingEntity target = TimeRot.targetInSight(p, stepRange(p));
        if (target == null) {
            Messages.bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        Vec3 back = Vec3.directionFromRotation(0.0F, target.getYRot()).scale(-(target.getBbWidth() * 0.5D + 1.0D));
        Vec3 dest = target.position().add(back);
        if (!fits(p, dest)) dest = dest.add(0, 1.0D, 0);
        if (!fits(p, dest)) {
            Messages.bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        if (!pay(p, STEP, LightConfig.BEHIND_MANA.get(), LightConfig.LIGHT_STEP_COOLDOWN.get())) return;
        blink(p, dest);
        Vec3 d = target.getEyePosition().subtract(p.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        p.teleportTo((ServerLevel) p.level(), dest.x, dest.y, dest.z, java.util.Set.of(), yaw, pitch, false);
    }

    /** Alt: Reflexo de Luz — por alguns segundos, os próximos golpes são desviados sozinhos. */
    static void reflex(ServerPlayer p) {
        if (!pay(p, STEP, LightConfig.REFLEX_MANA.get(), LightConfig.REFLEX_COOLDOWN.get())) return;
        DODGES.put(p.getUUID(), LightConfig.REFLEX_DODGES.get());
        p.addEffect(new MobEffectInstance(ChronoBubble.LIGHT_REFLEX, LightConfig.REFLEX_SECONDS.get() * 20, 0, false, false, true));
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 25, 0.4D, 0.7D, 0.4D, 0.05D);
        Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0F, 2.0F);
        Messages.bar(p, ChatFormatting.GOLD, "light_reflex", LightConfig.REFLEX_DODGES.get());
    }

    /** Com o Reflexo ativo, um golpe vindo de alguém (corpo a corpo ou projétil) é desviado: você pisca para o lado. */
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasEffect(ChronoBubble.LIGHT_REFLEX)) return;
        Entity from = event.getSource().getEntity();
        if (from == null || from == p) return;
        Integer left = DODGES.get(p.getUUID());
        if (left == null || left <= 0) return;
        Vec3 away = p.position().subtract(from.position());
        Vec3 side = new Vec3(-away.z, 0, away.x);
        if (side.lengthSqr() < 1.0E-4D) side = new Vec3(1, 0, 0);
        side = side.normalize().scale(p.getRandom().nextBoolean() ? 2.5D : -2.5D);
        Vec3 dest = null;
        for (Vec3 option : new Vec3[] { p.position().add(side), p.position().subtract(side), p.position().add(away.normalize().scale(2.5D)) }) {
            if (fits(p, option)) {
                dest = option;
                break;
            }
        }
        if (dest == null) return;
        event.setCanceled(true);
        blink(p, dest);
        if (left <= 1) {
            DODGES.remove(p.getUUID());
            p.removeEffect(ChronoBubble.LIGHT_REFLEX);
        } else {
            DODGES.put(p.getUUID(), left - 1);
        }
    }
}
