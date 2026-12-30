package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
import static com.gabriel.chronobubble.LightningHoming.*;
import static com.gabriel.chronobubble.LightningSky.*;
import static com.gabriel.chronobubble.LightningCharge.*;
import static com.gabriel.chronobubble.LightningCircles.*;

/** Esfera Derrubadora, a rajada e o Salim do Trovão (segurar para carregar) (separado de {@link LightningArts}). */
public final class LightningOrbs {
    private LightningOrbs() {
    }

    // ---------- orbes: Esfera Derrubadora e Salim do Trovão ----------

    /** Orbe voando: de quem, onde, para onde vai, quanto vive, se é a bola grande (Salim) e com que força. */
    static final class Orb {
        final UUID owner;
        final ResourceKey<Level> dim;
        Vec3 pos, vel;
        int life;
        final boolean big;
        final double damage, radius;

        Orb(UUID owner, ResourceKey<Level> dim, Vec3 pos, Vec3 vel, int life, boolean big, double damage, double radius) {
            this.owner = owner;
            this.dim = dim;
            this.pos = pos;
            this.vel = vel;
            this.life = life;
            this.big = big;
            this.damage = damage;
            this.radius = radius;
        }
    }

    static final List<Orb> ORBS = new ArrayList<>();
    /** Rajada da Esfera Derrubadora: quantos orbes ainda faltam e quando sai o próximo. */
    static final Map<UUID, int[]> BARRAGE = new HashMap<>();

    /** Shift 3 (Manto ligado): um orbe pequeno e rápido que, ao acertar, colapsa e puxa quem estiver perto. */
    static void downOrb(ServerPlayer p) {
        if (!LightningMagic.mantleOn(p)) {
            Messages.bar(p, ChatFormatting.GRAY, "mantle_needed");
            return;
        }
        if (!LightningMagic.pay(p, LightningSpells.MANTLE, LightningConfig.ORB_MANA.get(), LightningConfig.ORB_CHARGE.get(), LightningConfig.ORB_COOLDOWN.get())) return;
        throwOrb(p);
    }

    /** Alt 3 (Manto ligado): rajada de orbes, um de cada mão, um atrás do outro. */
    static void barrage(ServerPlayer p) {
        if (!LightningMagic.mantleOn(p)) {
            Messages.bar(p, ChatFormatting.GRAY, "mantle_needed");
            return;
        }
        if (!LightningMagic.pay(p, LightningSpells.MANTLE, LightningConfig.ORB_MANA.get() * 2, LightningConfig.BARRAGE_CHARGE.get(), LightningConfig.BARRAGE_COOLDOWN.get())) return;
        BARRAGE.put(p.getUUID(), new int[] { LightningConfig.BARRAGE_COUNT.get(), 0 });
    }

    static void throwOrb(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        ORBS.add(new Orb(p.getUUID(), p.level().dimension(), LightningMagic.hand(p), look.scale(1.4D), 40, false,
                LightningConfig.ORB_DAMAGE.get(), LightningConfig.ORB_PULL_RADIUS.get()));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.35F, 1.9F);
    }

    /** Salim do Trovão: quem está carregando a bola (desde quando). */
    static final Map<UUID, Long> CHARGING = new HashMap<>();

    /** Alt 4 (segurar): a bola de raios começa a crescer na frente da mão; soltar a tecla lança. */
    static void salimStart(ServerPlayer p) {
        if (CHARGING.containsKey(p.getUUID())) return;
        if (!LightningMagic.pay(p, LightningSpells.STATIC_FIELD, LightningConfig.SALIM_MANA.get(), LightningConfig.SALIM_CHARGE.get(), LightningConfig.SALIM_COOLDOWN.get())) return;
        CHARGING.put(p.getUUID(), p.level().getGameTime());
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.8F);
    }

    /** Soltou a tecla: a bola sai devagar para a mira, maior e mais forte quanto mais tempo ficou carregando. */
    static void onRelease(ServerPlayer p, int spell) {
        if (spell == LightningSpells.STATIC_FIELD) salimFire(p);
    }

    static void salimFire(ServerPlayer p) {
        Long start = CHARGING.remove(p.getUUID());
        if (start == null) return;
        double k = Math.min(1.0D, (p.level().getGameTime() - start) / (double) LightningConfig.SALIM_CHARGE_TICKS.get());
        double damage = LightningConfig.SALIM_MIN_DAMAGE.get() + (LightningConfig.SALIM_MAX_DAMAGE.get() - LightningConfig.SALIM_MIN_DAMAGE.get()) * k;
        double radius = 2.5D + (LightningConfig.SALIM_RADIUS.get() - 2.5D) * k;
        ORBS.add(new Orb(p.getUUID(), p.level().dimension(), salimPos(p, k), p.getViewVector(1.0F).scale(0.55D), 100, true, damage, radius));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.6F, 1.2F + (float) k * 0.4F);
    }

    /** Onde fica a bola enquanto carrega: um pouco à frente da mão (mais longe quanto maior). */
    static Vec3 salimPos(ServerPlayer p, double k) {
        return LightningMagic.hand(p).add(p.getViewVector(1.0F).scale(0.8D + k * 0.8D));
    }

    static void orbTick(MinecraftServer server) {
        // carregando o Salim: a bola cresce faiscando; carregada demais, sai sozinha
        for (UUID id : new ArrayList<>(CHARGING.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || !TimeMagic.lightning(p)) {
                CHARGING.remove(id);
                continue;
            }
            long held = p.level().getGameTime() - CHARGING.get(id);
            double k = Math.min(1.0D, held / (double) LightningConfig.SALIM_CHARGE_TICKS.get());
            Vec3 at = salimPos(p, k);
            ServerLevel level = (ServerLevel) p.level();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4 + (int) (k * 10), 0.15D + k * 0.35D, 0.15D + k * 0.35D,
                    0.15D + k * 0.35D, 0.05D);
            if (held % 3 == 0) {
                Vec3 r = new Vec3(level.getRandom().nextDouble() - 0.5D, level.getRandom().nextDouble() - 0.5D, level.getRandom().nextDouble() - 0.5D)
                        .normalize().scale(0.3D + k * 0.8D);
                LightningMagic.drawBolt(p, at, at.add(r), 0.03F);
            }
            if (held >= LightningConfig.SALIM_CHARGE_TICKS.get() + 60) salimFire(p);
        }
        // rajada: um orbe a cada 4 ticks
        for (UUID id : new ArrayList<>(BARRAGE.keySet())) {
            int[] b = BARRAGE.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || b[0] <= 0) {
                BARRAGE.remove(id);
                continue;
            }
            if (b[1]++ % 4 == 0) {
                throwOrb(p);
                b[0]--;
            }
        }
        for (Iterator<Orb> it = ORBS.iterator(); it.hasNext(); ) {
            Orb o = it.next();
            ServerLevel level = server.getLevel(o.dim);
            ServerPlayer p = server.getPlayerList().getPlayer(o.owner);
            if (level == null || p == null || --o.life <= 0) {
                if (level != null && p != null) burst(level, p, o);
                it.remove();
                continue;
            }
            if (o.big) seek(level, p, o);
            Vec3 next = o.pos.add(o.vel);
            boolean hit = false;
            HitResult wall = level.clip(new ClipContext(o.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (wall.getType() != HitResult.Type.MISS) {
                next = wall.getLocation();
                hit = true;
            }
            double size = o.big ? 0.4D + o.radius * 0.12D : 0.3D;
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(o.pos, next).inflate(size),
                    e -> e != p && e.isAlive() && !e.isSpectator() && Combat.canHurt(p, e)).isEmpty()) hit = true;
            Vec3 zone = ChronoZone.clipLight(level, o.pos, next, p);
            if (zone != null) {                                              // a Zona do Tempo de outro desfaz o orbe
                ChronoZone.frozenLight(level, zone, o.vel);
                it.remove();
                continue;
            }
            o.pos = next;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.pos.x, o.pos.y, o.pos.z, o.big ? 12 : 4, size, size, size, 0.05D);
            if (o.big && level.getGameTime() % 2 == 0) {
                Vec3 r = new Vec3(level.getRandom().nextDouble() - 0.5D, level.getRandom().nextDouble() - 0.5D, level.getRandom().nextDouble() - 0.5D)
                        .normalize().scale(size * 1.6D);
                LightningMagic.drawBoltAt(level, o.pos, o.pos.add(r), 0.05F);
            }
            if (hit) {
                burst(level, p, o);
                it.remove();
            }
        }
    }

    /** O Salim faz uma curva leve até o eletrizado mais perto, se ele estiver à frente e sem parede no meio. */
    static void seek(ServerLevel level, ServerPlayer p, Orb o) {
        LivingEntity t = LightningStatic.nearest(p, level, o.pos, LightningConfig.SALIM_SEEK.get(), e -> {
            Vec3 c = LightningStatic.middle(e);
            return c.subtract(o.pos).dot(o.vel) > 0.0D
                    && level.clip(new ClipContext(o.pos, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
        });
        if (t == null) return;
        Vec3 d = LightningStatic.middle(t).subtract(o.pos);
        double[] v = OrbRules.steer(new double[] { o.vel.x, o.vel.y, o.vel.z }, new double[] { d.x, d.y, d.z }, Math.toRadians(LightningConfig.SALIM_TURN.get()));
        o.vel = new Vec3(v[0], v[1], v[2]);
    }

    /** O orbe estoura: o pequeno colapsa e puxa; a bola grande explode empurrando para fora. */
    static void burst(ServerLevel level, ServerPlayer p, Orb o) {
        double r = o.radius;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(o.pos, o.pos).inflate(r),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.distanceToSqr(o.pos) <= r * r)) {
            if (!Combat.canHurt(p, e)) continue;
            LightningMagic.shock(p, e, o.damage);
            if (!o.big) LightningStatic.charge(p, e);
            Vec3 d = o.pos.subtract(e.position().add(0, e.getBbHeight() * 0.5D, 0));
            if (d.lengthSqr() > 1.0E-4D && !TimeAging.isBoss(e)) {
                Vec3 v = o.big ? d.normalize().scale(-0.8D).add(0, 0.35D, 0) : d.normalize().scale(Math.min(1.0D, d.length() * 0.25D));
                e.push(v.x, v.y, v.z);
                e.needsSync = true;
            }
            LightningMagic.drawBoltAt(level, o.pos, e.position().add(0, e.getBbHeight() * 0.55D, 0), 0.05F);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.pos.x, o.pos.y, o.pos.z, o.big ? 80 : 25, r * 0.4D, r * 0.4D, r * 0.4D, 0.5D);
        if (o.big) {
            level.sendParticles(ParticleTypes.EXPLOSION, o.pos.x, o.pos.y, o.pos.z, 3, 0.6D, 0.6D, 0.6D, 0);
            level.playSound(null, o.pos.x, o.pos.y, o.pos.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 1.1F);
        } else {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, o.pos.x, o.pos.y, o.pos.z, 30, r * 0.4D, r * 0.4D, r * 0.4D, 0.4D);
            level.playSound(null, o.pos.x, o.pos.y, o.pos.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.7F, 1.7F);
        }
    }
}
