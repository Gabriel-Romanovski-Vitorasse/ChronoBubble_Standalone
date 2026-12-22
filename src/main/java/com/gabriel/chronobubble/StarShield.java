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
import static com.gabriel.chronobubble.StarConjunction.*;
import static com.gabriel.chronobubble.StarGarden.*;

/** Quartil Escudo: a barreira de estrelas (separado de {@link StarMagic}). */
public final class StarShield {
    private StarShield() {
    }

    // ---------- Quartil Escudo (slot 4) ----------

    /** Uma barreira retangular de luz (4 estrelas nos cantos), em pé: centro, normal (para fora), meia largura e altura. */
    static final class Shield {
        final int id;
        final UUID owner;
        final ResourceKey<Level> dim;
        final Vec3 center, normal, right;
        final double half, height;
        final long until;
        final boolean reflect;
        float hp;

        Shield(int id, UUID owner, ResourceKey<Level> dim, Vec3 center, Vec3 normal, double half, double height, long until, boolean reflect, float hp) {
            this.id = id;
            this.owner = owner;
            this.dim = dim;
            this.center = center;
            this.normal = normal;
            this.right = new Vec3(-normal.z, 0, normal.x);
            this.half = half;
            this.height = height;
            this.until = until;
            this.reflect = reflect;
            this.hp = hp;
        }

        /** O segmento de {@code a} a {@code b} atravessa o retângulo? Devolve o ponto, ou null. */
        Vec3 cross(Vec3 a, Vec3 b) {
            double da = a.subtract(center).dot(normal), db = b.subtract(center).dot(normal);
            if (da * db > 0 || da == db) return null;
            Vec3 hit = a.add(b.subtract(a).scale(da / (da - db)));
            Vec3 d = hit.subtract(center);
            if (Math.abs(d.dot(right)) > half) return null;
            double y = hit.y - center.y;
            return y < 0 || y > height ? null : hit;
        }
    }

    static final List<Shield> SHIELDS = new ArrayList<>();

    /** Quartil Escudo: barreira na frente do mago (Alt: a barreira devolve os projéteis). */
    static void shield(ServerPlayer p, boolean reflect) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            Messages.bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        if (!pay(p, reflect ? SCUTUM + 20 : SCUTUM, SCUTUM, StarConfig.SCUTUM_MANA.get(), StarConfig.SCUTUM_COOLDOWN.get())) return;
        Vec3 look = p.getViewVector(1.0F).multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4D) look = new Vec3(0, 0, 1);
        look = look.normalize();
        Vec3 center = p.position().add(look.scale(1.6D));
        takeStars(p, n, center.add(0, 1.4D, 0));
        addShield(p, center, look, 2.0D, 3.0D, reflect);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, reflect ? "star_shield_reflect" : "star_shield", StarConfig.SCUTUM_SECONDS.get());
    }

    /** Shift: uma caixa de barreiras em volta do aliado da mira (ou de você, se não mirar em ninguém). */
    static void shieldAlly(ServerPlayer p) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            Messages.bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        double range = 24.0D;
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, eye.add(dir.scale(range)),
                p.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0D),
                e -> e instanceof LivingEntity le && le != p && le.isAlive() && Combat.ally(p, le), range * range);
        LivingEntity who = hit != null && hit.getEntity() instanceof LivingEntity le ? le : p;
        if (!pay(p, SCUTUM + 10, SCUTUM, StarConfig.SCUTUM_MANA.get(), StarConfig.SCUTUM_COOLDOWN.get())) return;
        Vec3 c = who.position();
        takeStars(p, n, c.add(0, 1.4D, 0));
        double h = Math.max(1.2D, who.getBbWidth() * 0.5D + 0.8D);
        Vec3[] dirs = { new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1) };
        for (Vec3 d : dirs) addShield(p, c.add(d.scale(h)), d, h, who.getBbHeight() + 0.8D, false);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "star_shield_ally", who.getDisplayName(), StarConfig.SCUTUM_SECONDS.get());
    }

    static void addShield(ServerPlayer p, Vec3 center, Vec3 normal, double half, double height, boolean reflect) {
        ServerLevel level = (ServerLevel) p.level();
        long until = level.getGameTime() + StarConfig.SCUTUM_SECONDS.get() * 20L;
        Shield s = new Shield(nextId++, p.getUUID(), level.dimension(), center, normal, half, height, until, reflect,
                Config.f(StarConfig.SCUTUM_HP) * brilliance(p));
        SHIELDS.add(s);
        int color = reflect ? 0xFFFFFF : COLORS[nextColor++ % COLORS.length];
        fx(level, new Payloads.StarFx(FX_SHIELD, s.id, (int) Math.round(half * 100) * 1000 + (int) Math.round(height * 100), center,
                normal, color, StarConfig.SCUTUM_SECONDS.get() * 20));
        Fx.sound(level, center, SoundEvents.BEACON_ACTIVATE, 0.8F, 1.8F);
    }

    static void breakShield(ServerLevel level, Shield s) {
        SHIELDS.remove(s);
        fx(level, new Payloads.StarFx(FX_SHIELD_OFF, s.id, 1, s.center, s.normal, 0, 0));
        Fx.sound(level, s.center, SoundEvents.AMETHYST_BLOCK_BREAK, 1.2F, 1.2F);
        level.sendParticles(ParticleTypes.END_ROD, s.center.x, s.center.y + s.height * 0.5D, s.center.z, 30, s.half * 0.5D, s.height * 0.3D, s.half * 0.5D, 0.1D);
    }

    /** A cada tick: projéteis que atravessariam a barreira somem (ou voltam) e monstros não passam. */
    static void shieldTick(MinecraftServer server) {
        for (Shield s : new ArrayList<>(SHIELDS)) {
            ServerLevel level = server.getLevel(s.dim);
            if (level == null || level.getGameTime() >= s.until) {
                SHIELDS.remove(s);
                if (level != null) fx(level, new Payloads.StarFx(FX_SHIELD_OFF, s.id, 0, s.center, s.normal, 0, 0));
                continue;
            }
            AABB box = new AABB(s.center, s.center).inflate(s.half + 3.0D, 0, s.half + 3.0D).expandTowards(0, s.height, 0).inflate(0, 1.0D, 0);
            ServerPlayer owner = server.getPlayerList().getPlayer(s.owner);
            for (var proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, box)) {
                if (proj.getOwner() == owner && owner != null) continue;               // os do próprio mago passam
                Vec3 a = proj.position(), b = a.add(proj.getDeltaMovement());
                Vec3 hit = s.cross(a, b);
                if (hit == null) continue;
                if (s.reflect) {
                    Vec3 v = proj.getDeltaMovement();
                    proj.setDeltaMovement(v.subtract(s.normal.scale(2.0D * v.dot(s.normal))));
                    if (owner != null) proj.setOwner(owner);
                    proj.needsSync = true;
                } else {
                    proj.discard();
                }
                level.sendParticles(ParticleTypes.END_ROD, hit.x, hit.y, hit.z, 6, 0.1D, 0.1D, 0.1D, 0.05D);
                Fx.sound(level, hit, SoundEvents.AMETHYST_CLUSTER_HIT, 1.0F, 1.6F);
            }
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy)) {
                Vec3 d = e.position().subtract(s.center);
                double depth = d.dot(s.normal), side = Math.abs(d.dot(s.right)), y = e.getY() - s.center.y;
                if (Math.abs(depth) > 0.8D + e.getBbWidth() * 0.5D || side > s.half || y < -1.0D || y > s.height) continue;
                Vec3 push = s.normal.scale(Math.signum(depth == 0 ? 1 : depth) * 0.35D);
                e.push(push.x, 0.05D, push.z);
                e.needsSync = true;
            }
        }
    }

    /** Golpes e magias que atravessariam uma barreira batem nela (ela aguenta um tanto de dano e depois se parte). */
    static void onIncomingDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (SHIELDS.isEmpty()) return;
        LivingEntity victim = event.getEntity();
        var src = event.getSource().getEntity() != null ? event.getSource().getEntity() : event.getSource().getDirectEntity();
        if (src == null || !(victim.level() instanceof ServerLevel level)) return;
        Vec3 a = src.position().add(0, src.getBbHeight() * 0.5D, 0), b = victim.position().add(0, victim.getBbHeight() * 0.5D, 0);
        for (Shield s : new ArrayList<>(SHIELDS)) {
            if (s.dim != level.dimension() || s.cross(a, b) == null) continue;
            if (src instanceof ServerPlayer sp && sp.getUUID().equals(s.owner)) continue;          // o dono atravessa
            s.hp -= event.getAmount();
            if (com.gabriel.chronobubble.dungeon.VoidKnightSword.pierces(event.getSource()))
                event.setAmount(event.getAmount() * com.gabriel.chronobubble.dungeon.VoidKnightSword.PIERCE);   // o resto a barreira segura
            else event.setCanceled(true);
            Fx.sound(level, b, SoundEvents.AMETHYST_BLOCK_HIT, 1.0F, 1.4F);
            if (s.hp <= 0) breakShield(level, s);
            return;
        }
    }
}
