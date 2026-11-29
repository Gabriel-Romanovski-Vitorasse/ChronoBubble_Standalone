package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Zona do tempo: com ela ligada, uma esfera em volta do jogador para os projéteis de outros que entram nela (eles
 * ficam presos numa bolhinha e se desfazem depois de um tempo). Gasta mana por segundo; sem mana, desliga.
 */
public final class ChronoZone {
    private static final Set<UUID> ACTIVE = new HashSet<>();

    private static final class Held {
        final Projectile projectile;
        final UUID zoneOwner;
        final long since;

        Held(Projectile projectile, UUID zoneOwner, long since) {
            this.projectile = projectile;
            this.zoneOwner = zoneOwner;
            this.since = since;
        }
    }

    private static final Map<Integer, Held> HELD = new HashMap<>();

    private ChronoZone() {
    }

    public static boolean isActive(Entity e) {
        return ACTIVE.contains(e.getUUID());
    }

    static void toggle(ServerPlayer p) {
        if (ACTIVE.remove(p.getUUID())) {
            off(p, "zone_off");
            return;
        }
        if (!TimeMagic.canAfford(p, Config.f(Config.ZONE_MANA_PER_SECOND), 0)) {
            TimeSteal.bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        ACTIVE.add(p.getUUID());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Zone(p.getId(), true));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ChronoBubble.STASIS_START.get(), SoundSource.PLAYERS, 0.8F, 0.8F);
        TimeSteal.bar(p, ChatFormatting.AQUA, "zone_on");
    }

    private static void off(ServerPlayer p, String message) {
        ACTIVE.remove(p.getUUID());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Zone(p.getId(), false));
        release(p.getUUID());
        if (message != null) TimeSteal.bar(p, ChatFormatting.GRAY, message);
    }

    /** Solta os projéteis presos pela zona de {@code owner} (voltam a cair). */
    private static void release(UUID owner) {
        for (Iterator<Held> it = HELD.values().iterator(); it.hasNext(); ) {
            Held h = it.next();
            if (!h.zoneOwner.equals(owner)) continue;
            if (h.projectile.isAlive()) {
                h.projectile.setNoGravity(false);
                PacketDistributor.sendToPlayersTrackingEntity(h.projectile, new Payloads.Stasis(h.projectile.getId(), 0));
            }
            it.remove();
        }
    }

    static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty() && HELD.isEmpty()) return;
        double radius = Config.ZONE_RADIUS.get();
        for (UUID id : new HashSet<>(ACTIVE)) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive()) {
                ACTIVE.remove(id);
                release(id);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            long now = level.getGameTime();
            if (now % 10 == 0) {
                float cost = Config.f(Config.ZONE_MANA_PER_SECOND) * 0.5F;
                if (!TimeMagic.canAfford(p, cost, 0)) {
                    off(p, "zone_no_mana");
                    continue;
                }
                TimeMagic.spend(p, cost, 0);
            }
            Vec3 c = p.position().add(0.0D, p.getBbHeight() * 0.5D, 0.0D);
            AABB box = new AABB(c, c).inflate(radius);
            for (Projectile proj : level.getEntitiesOfClass(Projectile.class, box,
                    e -> e.isAlive() && e.getOwner() != p && !HELD.containsKey(e.getId()))) {
                if (proj.position().distanceToSqr(c) > radius * radius) continue;
                HELD.put(proj.getId(), new Held(proj, id, now));
                proj.setNoGravity(true);
                PacketDistributor.sendToPlayersTrackingEntity(proj, new Payloads.Stasis(proj.getId(), Config.ZONE_DISSOLVE_TICKS.get()));
            }
        }
        // projéteis presos: parados no ar até se desfazerem
        for (Iterator<Held> it = HELD.values().iterator(); it.hasNext(); ) {
            Held h = it.next();
            Projectile proj = h.projectile;
            if (!proj.isAlive()) { it.remove(); continue; }
            proj.setDeltaMovement(Vec3.ZERO);
            if (!(proj.level() instanceof ServerLevel level)) continue;
            if (level.getGameTime() - h.since >= Config.ZONE_DISSOLVE_TICKS.get()) {
                PacketDistributor.sendToPlayersTrackingEntity(proj, new Payloads.Stasis(proj.getId(), 0));
                level.sendParticles(ParticleTypes.END_ROD, proj.getX(), proj.getY(), proj.getZ(), 8, 0.1D, 0.1D, 0.1D, 0.05D);
                level.playSound(null, proj.getX(), proj.getY(), proj.getZ(), ChronoBubble.STASIS_END.get(), SoundSource.PLAYERS, 0.5F, 1.8F);
                proj.discard();
                it.remove();
            }
        }
    }

    /** Quem passa a ver um jogador com a zona ligada recebe o estado dela. */
    static void sendState(ServerPlayer viewer, Entity target) {
        if (isActive(target)) PacketDistributor.sendToPlayer(viewer, new Payloads.Zone(target.getId(), true));
    }

    static void forget(ServerPlayer p) {
        if (ACTIVE.contains(p.getUUID())) off(p, null);
    }

    static void clear() {
        ACTIVE.clear();
        HELD.clear();
    }
}
