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
import static com.gabriel.chronobubble.StarQuartiles.*;
import static com.gabriel.chronobubble.StarShield.*;
import static com.gabriel.chronobubble.StarConjunction.*;
import static com.gabriel.chronobubble.StarGarden.*;

/** Constelação: as estrelas em órbita em volta do mago e o voo (separado de {@link StarMagic}). */
public final class StarOrbit {
    private StarOrbit() {
    }

    // ---------- \u00d3rbita (Shift 1) ----------

    /** 4 estrelas girando em volta do mago: cada posi\u00e7\u00e3o tem a sua estrela (ou espera voltar depois de quebrar). */
    static final class Orbit {
        final int entityId;
        final Star[] slots = new Star[4];
        final long[] regenAt = new long[4];

        Orbit(int entityId) {
            this.entityId = entityId;
        }

        int alive() {
            int n = 0;
            for (Star x : slots) if (x != null) n++;
            return n;
        }
    }

    static final Map<UUID, Orbit> ORBITS = new HashMap<>();
    static final net.minecraft.resources.Identifier FLIGHT_ID = ChronoBubble.id("star_flight");

    public static boolean orbitOn(Player p) {
        return ORBITS.containsKey(p.getUUID());
    }

    /**
     * Shift: Constela\u00e7\u00e3o em \u00f3rbita — 4 estrelas aparecem e ficam girando em volta de voc\u00ea at\u00e9 serem quebradas
     * (cada uma segura um proj\u00e9til e volta sozinha depois de um tempo), gastando um pouco de mana por segundo. Apertar de
     * novo desfaz a \u00f3rbita. Com as 4 inteiras, voc\u00ea pode voar como no criativo.
     */
    static void constellation(ServerPlayer p) {
        if (orbitOn(p)) {
            orbitOff(p, "star_orbit_off");
            return;
        }
        if (!pay(p, STAR + 30, STAR, StarConfig.CONSTELLATION_MANA.get(), StarConfig.CONSTELLATION_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Orbit o = new Orbit(p.getId());
        ORBITS.put(p.getUUID(), o);
        for (int i = 0; i < 4; i++) o.slots[i] = spawnOrbitStar(p, i);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + p.getBbHeight(), p.getZ(), 30, 1.2D, 0.2D, 1.2D, 0.05D);
        Fx.sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 1.8F);
        Fx.sound(level, p.position(), SoundEvents.BEACON_POWER_SELECT, 0.6F, 1.6F);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "star_orbit_on", String.format(java.util.Locale.ROOT, "%.1f", StarConfig.ORBIT_MANA.get()));
    }

    static Star spawnOrbitStar(ServerPlayer p, int slot) {
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        int color = COLORS[slot % COLORS.length];
        Star s = new Star(nextId++, p.getUUID(), p.getId(), level.dimension(), orbitPos(p.position(), p.getBbHeight(), slot, now),
                Long.MAX_VALUE, color, now + 10);
        s.slot = slot;
        STARS.add(s);
        fx(level, new Payloads.StarFx(FX_ORBIT_ADD, s.id, p.getId(), new Vec3(slot, 0, 0), s.at, color, 0));
        return s;
    }

    /** Desfaz a \u00f3rbita: as estrelas se apagam e o voo acaba. */
    static void orbitOff(ServerPlayer p, String message) {
        Orbit o = ORBITS.remove(p.getUUID());
        if (o == null) return;
        ServerLevel level = (ServerLevel) p.level();
        for (Star x : o.slots) {
            if (x == null) continue;
            STARS.remove(x);
            fx(level, new Payloads.StarFx(FX_REMOVE, x.id, x.ownerEntity, x.at, x.at, x.color, 0));
        }
        setFlight(p, false);
        if (message != null) Messages.bar(p, ChatFormatting.GRAY, message);
    }

    /** Uma estrela da \u00f3rbita saiu (quebrou ou foi gasta num Quartil): a posi\u00e7\u00e3o espera para ganhar outra. */
    static void orbitLost(Star s, long now) {
        Orbit o = ORBITS.get(s.owner);
        if (o == null || s.slot < 0 || o.slots[s.slot] != s) return;
        o.slots[s.slot] = null;
        o.regenAt[s.slot] = now + StarConfig.ORBIT_REGEN.get();
    }

    /** Voo livre (como no criativo) enquanto a \u00f3rbita est\u00e1 inteira. */
    static void setFlight(ServerPlayer p, boolean on) {
        var inst = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT);
        if (inst == null) return;
        boolean has = inst.hasModifier(FLIGHT_ID);
        if (on && !has) {
            inst.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(FLIGHT_ID, 1.0D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        } else if (!on && has) {
            inst.removeModifier(FLIGHT_ID);
            if (!p.isCreative() && !p.isSpectator() && p.getAbilities().flying) {
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            }
        }
    }

    /** A cada tick: as estrelas acompanham o mago, seguram proj\u00e9teis, voltam depois de quebrar e cobram a mana. */
    static void orbitTick(MinecraftServer server) {
        for (UUID id : new ArrayList<>(ORBITS.keySet())) {
            Orbit o = ORBITS.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                ORBITS.remove(id);
                continue;
            }
            if (!p.isAlive() || p.getId() != o.entityId || !starMagic(p)) {
                orbitOff(p, null);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            long now = level.getGameTime();
            if (now % 20 == 0) {                                             // mana por segundo (voando, um pouco mais)
                float cost = Config.f(StarConfig.ORBIT_MANA) + (p.getAbilities().flying ? Config.f(StarConfig.FLIGHT_MANA) : 0.0F);
                if (!TimeMagic.canAffordCharge(p, cost, 0)) {
                    orbitOff(p, "star_orbit_drained");
                    continue;
                }
                TimeMagic.spendCharge(p, cost, 0);
            }
            for (int i = 0; i < 4; i++) {
                Star x = o.slots[i];
                if (x == null) {
                    if (now >= o.regenAt[i]) {                              // a estrela volta
                        o.slots[i] = spawnOrbitStar(p, i);
                        Fx.sound(level, o.slots[i].at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 2.0F);
                    }
                    continue;
                }
                if (x.dim != level.dimension()) {                           // trocou de dimens\u00e3o: recome\u00e7a do zero
                    orbitOff(p, null);
                    break;
                }
                x.at = orbitPos(p.position(), p.getBbHeight(), i, now);
            }
            if (!ORBITS.containsKey(id)) continue;
            // proj\u00e9teis de outros que chegam perto: a estrela mais perto se joga na frente e quebra
            Vec3 c = p.position().add(0, p.getBbHeight() * 0.5D, 0);
            for (var proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, p.getBoundingBox().inflate(2.5D),
                    e -> e.isAlive() && e.getOwner() != p)) {
                if (proj.position().distanceToSqr(c) > 2.4D * 2.4D) continue;
                Star best = null;
                for (Star x : o.slots) {
                    if (x != null && (best == null || x.at.distanceToSqr(proj.position()) < best.at.distanceToSqr(proj.position()))) best = x;
                }
                if (best == null) break;
                proj.discard();
                STARS.remove(best);
                orbitLost(best, now);
                fx(level, new Payloads.StarFx(FX_REMOVE, best.id, best.ownerEntity, best.at, best.at, best.color, 1));
                level.sendParticles(ParticleTypes.END_ROD, best.at.x, best.at.y, best.at.z, 14, 0.2D, 0.2D, 0.2D, 0.1D);
                Fx.sound(level, best.at, SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 1.6F);
            }
            setFlight(p, o.alive() == 4);
            if (o.alive() < 4 && p.getAbilities().flying && now % 20 == 0) Messages.bar(p, ChatFormatting.GRAY, "star_orbit_broken", o.alive());
        }
    }

    /** Cria uma estrela em {@code at} (passou do limite: a mais antiga se apaga). */
    static void spawnStar(ServerPlayer p, Vec3 at) {
        ServerLevel level = (ServerLevel) p.level();
        List<Star> mine = starsOf(p);
        mine.removeIf(x -> x.slot >= 0);                                    // as da \u00f3rbita n\u00e3o contam no limite
        while (mine.size() >= maxStars(p)) {
            Star old = mine.remove(0);
            remove(level, old, false);
        }
        long now = level.getGameTime();
        long life = Math.round(StarConfig.STAR_SECONDS.get() * 20.0D * brilliance(p) * (TimeMagic.robe(p) ? 2.0D : 1.0D));   // Manto: o dobro
        int color = COLORS[nextColor++ % COLORS.length];
        Star s = new Star(nextId++, p.getUUID(), p.getId(), level.dimension(), at, now + life, color, now + 10);
        STARS.add(s);
        fx(level, new Payloads.StarFx(FX_ADD, s.id, p.getId(), at, at, color, (int) life));
    }

    /** Alt: Estrela Cadente — uma estrela cai do céu no ponto da mira e explode. */
    static void fallingStar(ServerPlayer p) {
        if (!pay(p, STAR + 10, StarConfig.FALLING_MANA.get(), StarConfig.FALLING_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = aimPoint(p, StarConfig.FALLING_RANGE.get(), 0.1D);
        // desce até o chão embaixo da mira (no máximo 24 blocos)
        HitResult ground = level.clip(new ClipContext(at, at.subtract(0, 24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (ground.getType() != HitResult.Type.MISS) at = ground.getLocation();
        float damage = Config.f(StarConfig.FALLING_DAMAGE) * brilliance(p);
        FALLS.add(new Fall(p.getUUID(), level.dimension(), at, level.getGameTime() + FALL_TICKS, damage));
        fx(level, new Payloads.StarFx(FX_FALL, 0, p.getId(), at, at, COLORS[nextColor++ % COLORS.length], FALL_TICKS));
        Fx.sound(level, at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0F, 0.6F);
    }

    static void impact(MinecraftServer server, Fall f) {
        ServerLevel level = server.getLevel(f.dim());
        if (level == null) return;
        ServerPlayer p = server.getPlayerList().getPlayer(f.owner());
        double r = StarConfig.FALLING_RADIUS.get();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(f.at(), f.at()).inflate(r))) {
            if (!e.isAlive() || e.distanceToSqr(f.at()) > r * r) continue;
            if (p != null && (e == p || !Combat.canHurt(p, e))) continue;
            var source = p != null ? p.damageSources().indirectMagic(p, p) : level.damageSources().magic();
            e.hurtServer(level, source, f.damage());
            Vec3 push = e.position().subtract(f.at()).multiply(1, 0, 1);
            if (push.lengthSqr() > 1.0E-4D) e.push(push.normalize().scale(0.5D).add(0, 0.35D, 0));
        }
        level.sendParticles(ParticleTypes.END_ROD, f.at().x, f.at().y + 0.3D, f.at().z, 40, 0.4D, 0.3D, 0.4D, 0.25D);
        level.sendParticles(ParticleTypes.FIREWORK, f.at().x, f.at().y + 0.5D, f.at().z, 30, 0.3D, 0.3D, 0.3D, 0.2D);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFD9C8FF), f.at().x, f.at().y + 0.5D, f.at().z, 1, 0, 0, 0, 0);
        Fx.sound(level, f.at(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.4F, 0.8F);
        Fx.sound(level, f.at(), SoundEvents.AMETHYST_BLOCK_BREAK, 1.2F, 0.7F);
    }
}
