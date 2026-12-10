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
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Espadas do Julgamento (separado de {@link LightMagic}). */
public final class JudgmentSwords {
    private JudgmentSwords() {
    }

    // ---------- Espadas do Julgamento ----------

    /** Tecla: 3 espadas giram em volta e disparam sozinhas. Alt: viram um escudo giratório que destrói projéteis. */
    static void swords(ServerPlayer p, boolean shield) {
        double mana = shield ? LightConfig.SHIELD_MANA.get() : LightConfig.SWORDS_MANA.get();
        if (!pay(p, SWORDS, mana, LightConfig.SWORDS_COOLDOWN.get())) return;
        endOrbit(p.getUUID());
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        int seconds = shield ? LightConfig.SHIELD_SECONDS.get() : LightConfig.SWORDS_SECONDS.get();
        Orbit o = new Orbit(now, now + seconds * 20L, shield);
        int n = LightConfig.SWORDS_COUNT.get();
        for (int i = 0; i < n; i++) {                                        // as espadas 3D, de verdade, girando em volta
            Vec3 at = orbitPoint(p, o, i, n, now);
            LightSword sword = new LightSword(level, p, at.x, at.y, at.z, LightConfig.SWORDS_DAMAGE.get().floatValue());
            sword.hold(false);
            sword.setScale(shield ? 0.75F : 0.85F);
            sword.aimFrom(at, at.add(0, 1, 0));
            level.addFreshEntity(sword);
            o.swords.add(sword);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 10, 0.1D, 0.4D, 0.1D, 0.04D);
        }
        ORBITS.put(p.getUUID(), o);
        Fx.sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0F, 1.6F);
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.5F);
        Messages.bar(p, ChatFormatting.GOLD, shield ? "light_shield" : "light_swords", n);
    }

    /**
     * Onde cada espada est\u00e1 no carrossel: em volta do jogador, subindo e descendo de leve. No escudo elas giram mais
     * r\u00e1pido e mais perto. As espadas nascem de cima e descem at\u00e9 o lugar delas no come\u00e7o.
     */
    static Vec3 orbitPoint(ServerPlayer p, Orbit o, int i, int count, long time) {
        double speed = o.shield ? 0.32D : 0.12D, radius = o.shield ? 1.25D : 1.6D;
        double a = time * speed + i * Math.PI * 2.0D / Math.max(1, count);
        double settle = Math.max(0.0D, 1.0D - (time - o.born) / 10.0D);       // descendo no come\u00e7o
        double bob = 0.15D * Math.sin(time * 0.15D + i * 1.7D);
        // a ponta fica neste ponto e a l\u00e2mina desce dele: em p\u00e9, a ponta vai na altura da cabe\u00e7a
        double height = o.shield ? 1.0D : 2.35D;
        return p.position().add(Math.cos(a) * radius, height + bob + settle * settle * 2.5D, Math.sin(a) * radius);
    }

    static void orbitTick(ServerPlayer p, Orbit o, long now) {
        ServerLevel level = (ServerLevel) p.level();
        o.swords.removeIf(sw -> !sw.isAlive());
        int n = o.swords.size();
        for (int i = 0; i < n; i++) {
            LightSword sw = o.swords.get(i);
            Vec3 at = orbitPoint(p, o, i, n, now);
            // em p\u00e9 com a ponta para cima, inclinada para fora (no escudo, deitada na dire\u00e7\u00e3o do giro)
            Vec3 out = new Vec3(at.x - p.getX(), 0, at.z - p.getZ()).normalize();
            Vec3 tip = o.shield ? at.add(new Vec3(-out.z, 0.15D, out.x)) : at.add(out.scale(0.25D)).add(0, 1, 0);
            sw.aimFrom(at, tip);
            if (now % 2 == 0) {                                               // rastro de luz atr\u00e1s de cada espada
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y - 0.8D, at.z, 1, 0.03D, 0.3D, 0.03D, 0.0D);
            }
        }
        if (now % 4 == 0) {                                                   // anel de luz no ch\u00e3o
            for (int k = 0; k < 8; k++) {
                double a = now * 0.05D + k * Math.PI / 4;
                double rr = o.shield ? 1.25D : 1.6D;
                level.sendParticles(ParticleTypes.WAX_OFF, p.getX() + Math.cos(a) * rr, p.getY() + 0.1D, p.getZ() + Math.sin(a) * rr, 1, 0, 0, 0, 0);
            }
        }
        if (o.shield) {
            AABB box = p.getBoundingBox().inflate(3.0D);
            for (var proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, box,
                    e -> e.isAlive() && e.getOwner() != p && !(e instanceof LightSword ls && o.swords.contains(ls)))) {
                level.sendParticles(ParticleTypes.WAX_OFF, proj.getX(), proj.getY(), proj.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.0D);
                level.playSound(null, proj.getX(), proj.getY(), proj.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
                proj.discard();
            }
            return;
        }
        if (now < o.nextShot || n == 0) return;
        LivingEntity target = nearestEnemy(p, LightConfig.SWORDS_RANGE.get());
        if (target == null) return;
        // a espada mais perto do alvo vira para ele e dispara do lugar onde estava
        LightSword best = o.swords.get(0);
        for (LightSword sw : o.swords) if (sw.distanceToSqr(target) < best.distanceToSqr(target)) best = sw;
        o.swords.remove(best);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5D, 0);
        best.launch(aim, 1.9F, LightConfig.SWORDS_DAMAGE.get().floatValue());
        level.sendParticles(ParticleTypes.END_ROD, best.getX(), best.getY(), best.getZ(), 12, 0.15D, 0.15D, 0.15D, 0.08D);
        level.playSound(null, best.getX(), best.getY(), best.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8F, 1.7F);
        level.playSound(null, best.getX(), best.getY(), best.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.5F);
        o.nextShot = now + 12;
    }

    /** Acaba o carrossel: as espadas que sobraram se desfazem em luz. */
    static void endOrbit(UUID player) {
        Orbit o = ORBITS.remove(player);
        if (o == null) return;
        for (LightSword sw : o.swords) {
            if (!sw.isAlive()) continue;
            if (sw.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.END_ROD, sw.getX(), sw.getY() + 0.5D, sw.getZ(), 8, 0.1D, 0.3D, 0.1D, 0.05D);
            }
            sw.discard();
        }
    }

    /** O inimigo mais perto que d\u00e1 para ver: monstros e quem est\u00e1 mirando em voc\u00ea. */
    static LivingEntity nearestEnemy(ServerPlayer p, double range) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> e != p && e.isAlive())) {
            boolean enemy = e instanceof net.minecraft.world.entity.monster.Enemy
                    || e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p;
            if (!enemy || !Combat.canHurt(p, e) || !p.hasLineOfSight(e)) continue;
            double d = e.distanceToSqr(p);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** Shift: uma chuva de espadas cai do c\u00e9u em volta do ponto da mira. */
    static void swordRain(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(32.0D)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, p));
        LivingEntity t = TimeRot.targetInSight(p, 32.0D);
        Vec3 at = t != null ? t.position() : hit.getLocation();
        if (!pay(p, SWORDS, LightConfig.RAIN_MANA.get(), LightConfig.SWORDS_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        for (int i = 0; i < LightConfig.RAIN_COUNT.get(); i++) {
            double ox = (p.getRandom().nextDouble() - 0.5D) * 6.0D, oz = (p.getRandom().nextDouble() - 0.5D) * 6.0D;
            double oy = 10.0D + p.getRandom().nextDouble() * 6.0D;
            LightSword s = new LightSword(level, p, at.x + ox, at.y + oy, at.z + oz, LightConfig.SWORDS_DAMAGE.get().floatValue());
            s.setScale(i % 2 == 0 ? 2.5F : 2.0F);                             // espadas grandes caindo do c\u00e9u
            s.shoot(-ox * 0.05D, -1.0D, -oz * 0.05D, 1.4F, 0.0F);
            level.addFreshEntity(s);
        }
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 12.0D, at.z, 30, 2.5D, 1.5D, 2.5D, 0.02D);
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.8F);
    }
}
