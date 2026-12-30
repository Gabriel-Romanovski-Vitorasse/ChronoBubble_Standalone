package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import static com.gabriel.chronobubble.LightningArts.*;
import static com.gabriel.chronobubble.LightningCircles.*;
import static com.gabriel.chronobubble.LightningHoming.*;
import static com.gabriel.chronobubble.LightningOrbs.*;
import static com.gabriel.chronobubble.LightningSky.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Keraunos: a investida com o Manto de Raios (separado de {@link LightningArts}). */
public final class LightningCharge {
    private LightningCharge() {
    }

    // ---------- Keraunos: investida com o Manto ----------

    /** Vira relâmpago sobre cinco anéis de runa e atravessa até o fim do caminho, ferindo tudo (mais longe e mais forte). */
    static void keraunos(ServerPlayer p) {
        if (!LightningMagic.COOLDOWNS.ready(p, LightningSpells.FLASH_STEP)) return;
        // o caminho vem antes do custo: bloqueado, não gasta nada
        Vec3 dest = LightningMagic.destination(p, LightningConfig.DASH_DISTANCE.get() * LightningConfig.KERAUNOS_DISTANCE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D));
        if (dest == null) {
            Messages.bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        List<LivingEntity> crossed = LightningMagic.crossed(p, p.position(), dest, 1.0D);
        int stage = LightningMagic.pay(p, LightningSpells.FLASH_STEP, LightningConfig.PIERCE_MANA.get(), LightningConfig.KERAUNOS_CHARGE.get(), LightningMagic.dashCooldown(p, crossed));
        if (stage < 0) return;
        charge(p, dest, crossed);
        int bounces = LightningAmp.ricochets(stage);
        if (bounces > 0) {
            Set<UUID> hit = new HashSet<>();
            crossed.forEach(e -> hit.add(e.getUUID()));
            RICOCHETS.put(p.getUUID(), new Ricochet(p.level().dimension(), p.level().getGameTime() + BOUNCE_TICKS, bounces, hit));
        }
    }

    /** A investida em si: fere e empurra quem foi atravessado e leva o mago até {@code dest}. */
    private static void charge(ServerPlayer p, Vec3 dest, List<LivingEntity> crossed) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position();
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        for (LivingEntity e : crossed) {
            LightningMagic.shock(p, e, LightningConfig.KERAUNOS_DAMAGE.get());
            Vec3 push = e.position().subtract(from).multiply(1, 0, 1);
            if (push.lengthSqr() > 1.0E-4D && !TimeAging.isBoss(e)) e.push(push.normalize().scale(0.6D).add(0, 0.3D, 0));
        }
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        LightningMagic.fxOn(p, Payloads.LightningFx.KERAUNOS, from, dest, p.getBbHeight() * 0.55F, 18);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.7F, 1.6F);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    // ---------- ricochetes (Mana Method): os círculos no ar servem de apoio para mudar de direção ----------

    /** Ricochetes que faltam, quando sai o próximo e quem já foi ferido. */
    record Ricochet(ResourceKey<Level> dim, long at, int left, Set<UUID> hit) {
    }

    static final Map<UUID, Ricochet> RICOCHETS = new HashMap<>();
    /** Ticks entre um ricochete e outro, e até onde ele busca o próximo inimigo (blocos). */
    private static final int BOUNCE_TICKS = 5;
    private static final double BOUNCE_RANGE = 10.0D;

    static void ricochetTick(MinecraftServer server) {
        for (UUID id : List.copyOf(RICOCHETS.keySet())) {                    // um ricochete pode matar outro mago e tirar o dele
            Ricochet r = RICOCHETS.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (r == null) continue;
            if (p == null || !p.isAlive() || !TimeMagic.lightning(p) || p.level().dimension() != r.dim()) {
                RICOCHETS.remove(id);
                continue;
            }
            if (p.level().getGameTime() < r.at()) continue;
            RICOCHETS.remove(id);
            if (bounce(p, r.hit()) && r.left() > 1) RICOCHETS.put(id, new Ricochet(r.dim(), p.level().getGameTime() + BOUNCE_TICKS, r.left() - 1, r.hit()));
        }
    }

    /** Atravessa o inimigo mais perto que ainda não foi ferido e tem chão para parar depois (ou antes) dele. */
    private static boolean bounce(ServerPlayer p, Set<UUID> hit) {
        List<LivingEntity> near = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BOUNCE_RANGE),
                        e -> Combat.enemy(p, e) && !hit.contains(e.getUUID()) && e.distanceTo(p) <= BOUNCE_RANGE && p.hasLineOfSight(e))
                .stream().sorted(Comparator.comparingDouble(p::distanceToSqr)).toList();
        for (LivingEntity e : near) {
            Vec3 way = e.position().subtract(p.position());
            Vec3 dest = way.lengthSqr() < 1.0E-4D ? null : LightningMagic.destination(p, way.normalize(), way.length() + 2.5D, at -> ground(p, at));
            if (dest == null) continue;
            Set<LivingEntity> crossed = new LinkedHashSet<>(LightningMagic.crossed(p, p.position(), dest, 0.6D));
            crossed.add(e);
            crossed.removeIf(x -> !Combat.enemy(p, x) || !hit.add(x.getUUID()));   // não é mirado: aldeão no caminho não leva
            charge(p, dest, List.copyOf(crossed));
            return true;
        }
        return false;
    }

    /** Há chão firme até 3 blocos abaixo? O ricochete não é mirado: não pode jogar o mago num buraco nem na lava. */
    private static boolean ground(ServerPlayer p, Vec3 at) {
        HitResult floor = p.level().clip(new ClipContext(at.add(0, 0.1D, 0), at.add(0, -3.0D, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return floor instanceof BlockHitResult b && b.getType() != HitResult.Type.MISS && !p.level().getFluidState(b.getBlockPos()).is(FluidTags.LAVA)
                && !p.level().getFluidState(BlockPos.containing(at)).is(FluidTags.LAVA);
    }
}
