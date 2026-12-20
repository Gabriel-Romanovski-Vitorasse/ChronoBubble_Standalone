package com.gabriel.chronobubble.client;

import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Os Orbes do Arcanjo no cliente: as posições chegam do servidor a cada tick
 * ({@link com.gabriel.chronobubble.Payloads.SpatialOrbs}) e cada orbe é desenhado entre as duas últimas, por
 * geometria: aro branco, roxo, o vazio no miolo, um anel ciano girando e um rastro curto.
 */
final class ClientSpatialOrbs {
    /** Raio de um orbe (blocos) e ticks até ele chegar ao tamanho ao nascer. */
    private static final float RADIUS = 0.22F, GROW_TICKS = 4.0F;

    private static final class Swarm {
        float[] prev, cur;
        long curTick, born;
    }

    private static final Map<Integer, Swarm> SWARMS = new HashMap<>();

    private ClientSpatialOrbs() {
    }

    static void update(int swarm, List<Float> xyz, long now) {
        if (xyz.isEmpty()) {
            SWARMS.remove(swarm);
            return;
        }
        float[] next = new float[xyz.size()];
        for (int i = 0; i < next.length; i++) next[i] = xyz.get(i);
        Swarm s = SWARMS.get(swarm);
        if (s == null) {
            s = new Swarm();
            s.born = now;
            s.prev = next;
            SWARMS.put(swarm, s);
        } else {
            s.prev = s.cur;
        }
        s.cur = next;
        s.curTick = now;
    }

    static boolean isEmpty() {
        return SWARMS.isEmpty();
    }

    static void clear() {
        SWARMS.clear();
    }

    /** Põe os orbes na lista de quads do {@link ClientSpatialFx} (desenhados junto com os outros efeitos). */
    static void collect(List<ClientSpatialFx.Quad> quads, Vec3 cam, float t) {
        // revoada que parou de receber pacotes (o servidor some de alcance) não fica para sempre
        SWARMS.values().removeIf(s -> t - s.curTick > 40.0F);
        for (Swarm s : SWARMS.values()) {
            float k = Math.max(0.0F, Math.min(1.0F, t - s.curTick));
            float grow = Math.max(0.0F, Math.min(1.0F, (t - s.born) / GROW_TICKS));
            int n = Math.min(s.prev.length, s.cur.length) / 3;
            for (int i = 0; i < n; i++) {
                float cx = s.cur[i * 3];
                if (Float.isNaN(cx)) continue;
                float px = s.prev[i * 3];
                Vec3 cur = new Vec3(cx, s.cur[i * 3 + 1], s.cur[i * 3 + 2]);
                Vec3 prev = Float.isNaN(px) ? cur : new Vec3(px, s.prev[i * 3 + 1], s.prev[i * 3 + 2]);
                Vec3 at = prev.add(cur.subtract(prev).scale(k));
                orb(quads, at, cur.subtract(prev), RADIUS * grow, t + i * 7.0F, cam);
            }
        }
    }

    private static void orb(List<ClientSpatialFx.Quad> quads, Vec3 c, Vec3 vel, float r, float spin, Vec3 cam) {
        if (r <= 0.005F) return;
        if (vel.lengthSqr() > 1.0E-4D) {                                     // rastro
            Vec3 tail = c.subtract(vel.scale(3.0D));
            ClientSpatialFx.ribbon(quads, c, tail, r * 1.2F, ClientSpatialFx.argb(70, ClientSpatialFx.PURPLE), cam);
            ClientSpatialFx.ribbon(quads, c, c.subtract(vel.scale(1.8D)), r * 0.5F, ClientSpatialFx.argb(150, ClientSpatialFx.CYAN), cam);
        }
        ClientSpatialFx.disc(quads, c, r * 1.8F, ClientSpatialFx.argb(50, ClientSpatialFx.PURPLE), cam, -0.01D);
        ClientSpatialFx.disc(quads, c, r * 1.15F, ClientSpatialFx.argb(255, ClientSpatialFx.WHITE), cam, 0.0D);
        ClientSpatialFx.disc(quads, c, r, ClientSpatialFx.argb(255, ClientSpatialFx.PURPLE), cam, 0.01D);
        ClientSpatialFx.disc(quads, c, r * 0.62F, ClientSpatialFx.argb(255, ClientSpatialFx.VOID), cam, 0.02D);
        Vec3 axis = new Vec3(Math.sin(spin * 0.15F) * 0.35D, 1.0D, Math.cos(spin * 0.15F) * 0.35D);
        ClientSpatialFx.ring(quads, c, axis, r * 1.7D, 0.02F, ClientSpatialFx.argb(220, ClientSpatialFx.CYAN), cam);
    }
}
