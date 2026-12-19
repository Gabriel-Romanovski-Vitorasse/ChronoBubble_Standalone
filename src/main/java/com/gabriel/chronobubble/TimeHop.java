package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Time Hop: um salto curto no tempo para a frente (até {@code hop.distance} blocos, sem atravessar paredes). No
 * lugar de onde o jogador saiu fica uma bolha-fantasma que se parte.
 */
public final class TimeHop {
    private static final Map<UUID, Long> READY = new HashMap<>();

    private TimeHop() {
    }

    static void cast(ServerPlayer p) {
        long now = p.level().getGameTime();
        Long ready = READY.get(p.getUUID());
        if (ready != null && now < ready) {
            Messages.bar(p, ChatFormatting.GRAY, "cooldown", Messages.seconds((ready - now) / 20.0D));
            return;
        }
        if (!TimeMagic.canAfford(p, Config.f(TimeConfig.HOP_MANA), TimeConfig.HOP_TIME.get())) {
            Messages.bar(p, ChatFormatting.RED, "no_mana_or_time");
            return;
        }
        Vec3 dest = destination(p);
        if (dest == null) {
            Messages.bar(p, ChatFormatting.GRAY, "hop_blocked");
            return;
        }
        TimeMagic.spend(p, Config.f(TimeConfig.HOP_MANA), TimeConfig.HOP_TIME.get());
        READY.put(p.getUUID(), now + TimeConfig.HOP_COOLDOWN_TICKS.get());
        Payloads.cooldown(p, Payloads.HOP, TimeConfig.HOP_COOLDOWN_TICKS.get());
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Ghost(from.x, from.y + p.getBbHeight() * 0.5D, from.z,
                Math.max(p.getBbHeight() * 0.62F, p.getBbWidth() * 0.9F)));
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.0D, from.z, 30, 0.3D, 0.6D, 0.3D, 0.05D);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        level.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.0D, dest.z, 20, 0.3D, 0.6D, 0.3D, 0.05D);
        level.playSound(null, dest.x, dest.y, dest.z, ChronoBubble.STASIS_START.get(), SoundSource.PLAYERS, 0.7F, 1.6F);
    }

    /** Onde o jogador vai parar: na direção em que olha, antes de bater numa parede, num lugar onde caiba. */
    static Vec3 destination(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, Math.max(-0.3D, Math.min(0.6D, look.y)), look.z);
        if (flat.lengthSqr() < 1.0E-4D) return null;
        flat = flat.normalize();
        Vec3 start = p.position().add(0.0D, 0.1D, 0.0D);
        Vec3 end = start.add(flat.scale(TimeConfig.HOP_DISTANCE.get()));
        HitResult wall = p.level().clip(new ClipContext(start.add(0.0D, p.getEyeHeight() * 0.5D, 0.0D),
                end.add(0.0D, p.getEyeHeight() * 0.5D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double dist = wall.getType() == HitResult.Type.MISS ? TimeConfig.HOP_DISTANCE.get()
                : wall.getLocation().distanceTo(start.add(0.0D, p.getEyeHeight() * 0.5D, 0.0D)) - 0.8D;
        for (double d = dist; d >= 1.0D; d -= 0.5D) {
            Vec3 at = start.add(flat.scale(d));
            if (p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position())))) return at;
        }
        return null;
    }

    static void forget(UUID player) {
        READY.remove(player);
    }
}
