package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Fx;
import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.gabriel.chronobubble.StarMagic.*;
import static com.gabriel.chronobubble.StarOrbit.*;
import static com.gabriel.chronobubble.StarQuartiles.*;
import static com.gabriel.chronobubble.StarShield.*;
import static com.gabriel.chronobubble.StarGarden.*;

/** Conjunção: troca de lugar com uma estrela (separado de {@link StarMagic}). */
public final class StarConjunction {
    private StarConjunction() {
    }

    // ---------- Conjunção (slot 5) ----------

    /** Tecla: teleporta para baixo da estrela para onde você olha. Shift: para baixo da estrela mais longe. */
    static void conjunction(ServerPlayer p, boolean farthest) {
        List<Star> mine = starsOf(p);
        if (mine.isEmpty()) {
            Messages.bar(p, ChatFormatting.GRAY, "star_none");
            return;
        }
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
        double range = StarConfig.CONJUNCTION_RANGE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D);   // Botas: +50%
        Star target = null;
        double best = farthest ? -1 : Math.cos(Math.toRadians(14.0D));
        for (Star s : mine) {
            double dist = s.at.distanceTo(eye);
            if (dist > range) continue;
            if (farthest) {
                if (dist > best) {
                    best = dist;
                    target = s;
                }
            } else {
                double dot = s.at.subtract(eye).normalize().dot(look);
                if (dot > best) {
                    best = dot;
                    target = s;
                }
            }
        }
        if (target == null) {
            Messages.bar(p, ChatFormatting.GRAY, farthest ? "star_too_far" : "star_aim");
            return;
        }
        if (!pay(p, CONJUNCTION, StarConfig.CONJUNCTION_MANA.get(), StarConfig.CONJUNCTION_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 dest = below(p, target.at);
        Vec3 from = p.position();
        level.sendParticles(ParticleTypes.END_ROD, from.x, from.y + 1.0D, from.z, 20, 0.3D, 0.6D, 0.3D, 0.05D);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.0D, from.z, 30, 0.3D, 0.6D, 0.3D, 0.1D);
        Fx.sound(level, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.6F);
        // escapa do congelamento do tempo (a magia do espaço das estrelas não fica presa)
        boolean freed = p.hasEffect(ChronoBubble.STASIS);
        if (freed) p.removeEffect(ChronoBubble.STASIS);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        fx(level, new Payloads.StarFx(FX_BEAM, target.id, p.getId(), from.add(0, 1.0D, 0), target.at, target.color, 8));
        level.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.0D, dest.z, 24, 0.3D, 0.6D, 0.3D, 0.08D);
        Fx.sound(level, dest, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 2.0F);
        if (freed) Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "star_escaped");
    }

    /** O chão logo abaixo da estrela onde o jogador cabe; se não houver (vazio), fica pendurado sob a estrela. */
    static Vec3 below(ServerPlayer p, Vec3 star) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 top = star.subtract(0, p.getBbHeight() + 0.4D, 0);
        HitResult ground = level.clip(new ClipContext(star, star.subtract(0, 40, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (ground.getType() != HitResult.Type.MISS) {
            Vec3 feet = ground.getLocation();
            if (fits(p, feet)) return feet;
        }
        return fits(p, top) ? top : star.subtract(0, 0.5D, 0);
    }

    static boolean fits(ServerPlayer p, Vec3 feet) {
        return p.level().noCollision(p, p.getBoundingBox().move(feet.subtract(p.position())));
    }
}
