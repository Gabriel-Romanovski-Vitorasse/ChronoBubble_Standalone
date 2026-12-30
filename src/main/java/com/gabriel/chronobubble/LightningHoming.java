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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.gabriel.chronobubble.LightningArts.*;
import static com.gabriel.chronobubble.LightningSky.*;
import static com.gabriel.chronobubble.LightningCharge.*;
import static com.gabriel.chronobubble.LightningOrbs.*;
import static com.gabriel.chronobubble.LightningCircles.*;

/** Tenjolia: o raio que persegue o alvo (separado de {@link LightningArts}). */
public final class LightningHoming {
    private LightningHoming() {
    }

    // ---------- Tenjolia: raio que persegue ----------

    static final class Homing {
        final UUID owner;
        final ResourceKey<Level> dim;
        final int target;
        Vec3 pos;
        int life;

        Homing(UUID owner, ResourceKey<Level> dim, int target, Vec3 pos, int life) {
            this.owner = owner;
            this.dim = dim;
            this.target = target;
            this.pos = pos;
            this.life = life;
        }
    }

    /** Até onde do alvo os raios a mais do Mana Method buscam outros inimigos (blocos). */
    private static final double EXTRA_RANGE = 8.0D;
    static final List<Homing> HOMING = new ArrayList<>();

    static void tenjolia(ServerPlayer p) {
        double range = LightningConfig.TENJOLIA_RANGE.get();
        LivingEntity target = SpatialAim.entity(p, range);
        if (target == null) {                                                // ninguém na mira: o inimigo mais perto num cone à frente
            Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
            target = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
                            e -> Combat.enemy(p, e)
                                    && e.position().add(0, e.getBbHeight() * 0.5D, 0).subtract(eye).normalize().dot(look) > 0.85D)
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
        }
        if (target == null) {
            Messages.bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        int stage = LightningMagic.pay(p, LightningSpells.DISCHARGE, LightningConfig.TENJOLIA_MANA.get(), LightningConfig.TENJOLIA_CHARGE.get(), LightningConfig.TENJOLIA_COOLDOWN.get());
        if (stage < 0) return;
        // com o círculo, cada raio a mais busca outro inimigo perto do alvo; sem outro, vai no mesmo
        LivingEntity first = target;
        List<LivingEntity> targets = new ArrayList<>(List.of(first));
        p.level().getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(EXTRA_RANGE),
                        e -> e != first && Combat.enemy(p, e) && e.distanceTo(first) <= EXTRA_RANGE && first.hasLineOfSight(e))
                .stream().sorted(Comparator.comparingDouble(first::distanceToSqr)).forEach(targets::add);
        for (int i = 0; i < LightningAmp.homing(stage); i++)
            HOMING.add(new Homing(p.getUUID(), p.level().dimension(), targets.get(i < targets.size() ? i : 0).getId(), LightningMagic.hand(p), 60));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4F, 2.0F);
    }

    static void homingTick(MinecraftServer server) {
        for (Iterator<Homing> it = HOMING.iterator(); it.hasNext(); ) {
            Homing h = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(h.owner);
            ServerLevel level = server.getLevel(h.dim);
            if (p == null || level == null || --h.life <= 0) {
                it.remove();
                continue;
            }
            if (!(level.getEntity(h.target) instanceof LivingEntity t) || !t.isAlive()) {
                it.remove();
                continue;
            }
            Vec3 aim = t.position().add(0, t.getBbHeight() * 0.55D, 0);
            Vec3 d = aim.subtract(h.pos);
            double speed = 2.2D;
            Vec3 next = d.length() <= speed ? aim : h.pos.add(d.normalize().scale(speed));
            // um pouco de zigue-zague no caminho, como um raio de verdade
            next = next.add((level.getRandom().nextDouble() - 0.5D) * 0.5D, (level.getRandom().nextDouble() - 0.5D) * 0.5D,
                    (level.getRandom().nextDouble() - 0.5D) * 0.5D);
            Vec3 zone = ChronoZone.clipLight(level, h.pos, next, p);
            if (zone != null) {                                              // a Zona do Tempo de outro segura o raio
                ChronoZone.frozenLight(level, zone, next.subtract(h.pos));
                LightningMagic.drawBoltAt(level, h.pos, zone, 0.07F);
                it.remove();
                continue;
            }
            HitResult wall = level.clip(new ClipContext(h.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (wall.getType() != HitResult.Type.MISS) next = wall.getLocation();
            LightningMagic.drawBoltAt(level, h.pos, next, 0.07F);
            h.pos = next;
            if (h.pos.distanceToSqr(aim) < 1.2D) {
                LightningMagic.shock(p, t, LightningConfig.TENJOLIA_DAMAGE.get());
                LightningStatic.charge(p, t);
                level.playSound(null, aim.x, aim.y, aim.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.8F);
                it.remove();
            } else if (wall.getType() != HitResult.Type.MISS) {
                LightningMagic.hitFx(level, next, 0.6F);
                it.remove();
            }
        }
    }
}
