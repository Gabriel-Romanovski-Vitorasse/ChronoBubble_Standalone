package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Fragmentos de Espaço: cada golpe que acerta solta de um a três cubinhos de vidro que giram em volta do mago (até o
 * máximo da config). A Sequência, a prisão, o cubo grande, a barreira e o Apagar o Mundo gastam os fragmentos. Fora de luta eles somem devagar. Ficam só na
 * memória do servidor.
 */
final class SpaceFragments {
    private static final class Held {
        int count;
        long lastHit;
    }

    private static final Map<UUID, Held> HELD = new HashMap<>();

    private SpaceFragments() {
    }

    static int max() {
        return SpatialConfig.FRAGMENTS_MAX.get();
    }

    /** Um golpe acertou: mais um fragmento (até o máximo). */
    static void add(ServerPlayer p) {
        add(p, 1);
    }

    /** Um golpe acertou {@code hits} inimigos ({@link SpatialRules#fragmentsFor}). */
    static void add(ServerPlayer p, int hits) {
        if (hits <= 0) return;
        Held h = HELD.computeIfAbsent(p.getUUID(), k -> new Held());
        h.lastHit = p.level().getGameTime();
        int before = h.count;
        h.count = SpatialRules.fragmentsAfterHit(h.count, SpatialRules.fragmentsFor(hits), max());
        if (h.count != before) sync(p);
    }

    static int count(ServerPlayer p) {
        Held h = HELD.get(p.getUUID());
        return h == null ? 0 : h.count;
    }

    /** Gasta até {@code n} fragmentos; devolve quantos gastou. */
    static int spend(ServerPlayer p, int n) {
        Held h = HELD.get(p.getUUID());
        if (h == null || n <= 0) return 0;
        int used = Math.min(n, h.count);
        h.count -= used;
        if (used > 0) sync(p);
        return used;
    }

    static void tick(MinecraftServer server) {
        if (HELD.isEmpty()) return;
        int grace = SpatialConfig.FRAGMENTS_GRACE.get(), interval = SpatialConfig.FRAGMENTS_DECAY_INTERVAL.get();
        for (Iterator<Map.Entry<UUID, Held>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Held> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Held h = e.getValue();
            if (p == null || !Magic.SPATIAL.equals(TimeMagic.magic(p))) {
                if (p != null && h.count > 0) {
                    h.count = 0;
                    sync(p);
                }
                it.remove();
                continue;
            }
            if (h.count > 0 && !TimeMagic.star(p) && SpatialRules.decays(p.level().getGameTime(), h.lastHit, grace, interval)) {
                h.count--;
                sync(p);
            }
            if (h.count == 0) it.remove();
        }
    }

    /** Avisa o dono e quem o vê (para desenhar a órbita e o HUD). */
    static void sync(ServerPlayer owner) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(owner, new Payloads.SpatialFragments(owner.getId(), count(owner), max()));
    }

    static void sendState(ServerPlayer viewer, Entity target) {
        if (target instanceof ServerPlayer p && count(p) > 0) {
            PacketDistributor.sendToPlayer(viewer, new Payloads.SpatialFragments(p.getId(), count(p), max()));
        }
    }

    static void forget(UUID player) {
        HELD.remove(player);
    }

    static void clear() {
        HELD.clear();
    }
}
