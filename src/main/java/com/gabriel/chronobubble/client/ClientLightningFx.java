package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.LightningConfig;
import com.gabriel.chronobubble.LightningTimeline;
import com.gabriel.chronobubble.Payloads;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * O que o Relâmpago tem na tela agora: os raios, os efeitos de uma vez só, as esferas voando e o que dura (Salim na mão,
 * Nadaras, Eletrizado, Manto e Campo). O desenho de cada um está em {@link LightningScenes}. Sem partículas do jogo.
 */
final class ClientLightningFx {
    private static final float BOLT_LIFE = 10.0F, SHOT_LIFE = 8.0F;

    private record Bolt(Vec3 from, Vec3 to, int seed, float width, long born) {
    }

    /** Um efeito de uma vez só, que dura {@code life} ticks. */
    record Fx(int kind, int id, Vec3 a, Vec3 b, float size, int ticks, long born, int life, long seed) {
    }

    /** Algo que dura e o servidor reenvia: {@code size} é a idade quando chegou. */
    record Held(float size, Vec3 b, long born, long until) {
    }

    private static final class Orb {
        Vec3 prev, pos, vel;
        float size;
        boolean big;
        long born, tick;
    }

    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static final List<Fx> EFFECTS = new ArrayList<>();
    private static final Map<Integer, Orb> ORBS = new HashMap<>();
    private static final Map<Integer, Held> SALIM = new HashMap<>(), NADARAS = new HashMap<>();
    /** Eletrizados: até quando mostrar os arcos e até quando o raio sobre a cabeça (só os do próprio mago). */
    private static final Map<Integer, long[]> MARKS = new HashMap<>();

    /** Onde os raios da magia caíram há pouco, e até quando lembrar. */
    private static final Map<Vec3, Long> STRUCK = new HashMap<>();

    private ClientLightningFx() {
    }

    static void clear() {
        BOLTS.clear();
        EFFECTS.clear();
        ORBS.clear();
        SALIM.clear();
        NADARAS.clear();
        MARKS.clear();
        STRUCK.clear();
    }

    /** O raio do jogo em {@code at} foi chamado pela magia, que já desenhou o dela. */
    static boolean drew(Vec3 at) {
        return STRUCK.keySet().stream().anyMatch(p -> p.distanceToSqr(at) < 0.25D);
    }

    static void bolt(Vec3 from, Vec3 to, int seed, float width, long now) {
        BOLTS.add(new Bolt(from, to, seed, width, now));
    }

    static void handle(Payloads.LightningFx p, long now) {
        switch (p.kind()) {
            case Payloads.LightningFx.SALIM -> hold(SALIM, p, now);
            case Payloads.LightningFx.NADARAS -> hold(NADARAS, p, now);
            case Payloads.LightningFx.STATIC -> {
                long[] m = MARKS.computeIfAbsent(p.id(), k -> new long[2]);
                m[0] = now + p.ticks();
                if (p.size() > 0) m[1] = now + p.ticks();
            }
            case Payloads.LightningFx.ORB -> {
                Orb o = ORBS.get(p.id());
                if (o == null) {
                    o = new Orb();
                    o.born = now;
                    o.pos = p.a().subtract(p.b());
                    ORBS.put(p.id(), o);
                }
                o.prev = o.pos;
                o.pos = p.a();
                o.vel = p.b();
                o.size = p.size();
                o.big = p.ticks() == 1;
                o.tick = now;
            }
            case Payloads.LightningFx.ORB_GONE -> ORBS.remove(p.id());
            default -> {
                if (p.kind() == Payloads.LightningFx.ORB_BURST) ORBS.remove(p.id());
                if (p.kind() == Payloads.LightningFx.STRIKE || p.kind() == Payloads.LightningFx.STORM) {
                    STRUCK.values().removeIf(until -> now >= until);
                    STRUCK.put(p.b(), now + 60);
                }
                int life = switch (p.kind()) {
                    case Payloads.LightningFx.SHOT -> (int) SHOT_LIFE;
                    case Payloads.LightningFx.ORB_BURST -> 14;
                    default -> Math.max(1, p.ticks());
                };
                EFFECTS.add(new Fx(p.kind(), p.id(), p.a(), p.b(), p.size(), p.ticks(), now, life, Double.hashCode(p.a().x * 31 + p.a().z) + now));
            }
        }
    }

    private static void hold(Map<Integer, Held> map, Payloads.LightningFx p, long now) {
        if (p.ticks() == 0) map.remove(p.id());
        else map.put(p.id(), new Held(p.size(), p.b(), now, now + p.ticks()));
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        List<Integer> mantles = ClientAuras.with(0), fields = ClientAuras.with(1);
        if (level == null || BOLTS.isEmpty() && EFFECTS.isEmpty() && ORBS.isEmpty() && SALIM.isEmpty() && NADARAS.isEmpty() && MARKS.isEmpty()
                && mantles.isEmpty() && fields.isEmpty()) return;
        float t = now + partial;
        LightningBrush brush = new LightningBrush(cam);
        LightningScenes scenes = new LightningScenes(brush, t);
        Entity self = mc.options.getCameraType().isFirstPerson() ? mc.getCameraEntity() : null;

        BOLTS.removeIf(b -> t - b.born() >= BOLT_LIFE);
        for (Bolt b : BOLTS) {
            float age = Math.max(0.0F, t - b.born()), al = 1.0F - age / BOLT_LIFE;
            double len = b.from().distanceTo(b.to());
            brush.bolt(b.from(), b.to(), b.width(), b.seed() + (long) (age / 2.0F), Math.min(0.42D, 0.05D + len * 0.03D), (int) Math.min(5, len * 0.8D), al);
        }
        EFFECTS.removeIf(f -> t - f.born() >= f.life());
        for (Fx f : EFFECTS) {
            float age = Math.max(0.0F, t - f.born()), k = age / f.life();
            switch (f.kind()) {
                case Payloads.LightningFx.WARN -> scenes.warn(f, age, k);
                case Payloads.LightningFx.STRIKE -> scenes.strike(f, age);
                case Payloads.LightningFx.BURN -> scenes.burn(f, age);
                case Payloads.LightningFx.STORM -> scenes.storm(f, age, k);
                case Payloads.LightningFx.KERAUNOS -> scenes.keraunos(f, k, self != null && self.getId() == f.id());
                case Payloads.LightningFx.ORB_BURST -> scenes.orbBurst(f, k);
                case Payloads.LightningFx.HIT -> brush.spikes(f.a(), f.size() * (0.6D + 0.6D * k), 7, 0.045D * Math.max(1.0F, f.size()), f.seed(), 0, 1.0F - k);
                default -> {                                                 // os tiros da Nadaras saem com os círculos
                }
            }
        }
        for (Iterator<Map.Entry<Integer, Orb>> it = ORBS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Orb> e = it.next();
            Orb o = e.getValue();
            if (t - o.tick > 6.0F) {
                it.remove();
                continue;
            }
            Vec3 at = LightningBrush.lerp(o.prev, o.pos, LightningBrush.clamp(t - o.tick));
            scenes.orb(at, o.vel, o.size * LightningBrush.clamp(0.5F + (t - o.born) / 8.0F), o.big, e.getKey());
        }
        for (Map.Entry<Integer, Held> e : live(SALIM, t)) {
            Entity p = level.getEntity(e.getKey());
            Held h = e.getValue();
            if (p != null) scenes.salim(p, partial, LightningBrush.clamp((h.size() + t - h.born()) / Math.max(1.0D, h.b().x)), h.b().y, p == self);
        }
        for (Map.Entry<Integer, Held> e : live(NADARAS, t)) {
            Entity p = level.getEntity(e.getKey());
            Held h = e.getValue();
            float age = h.size() + t - h.born();
            if (p != null && age <= LightningTimeline.NADARAS_TICKS)
                scenes.nadaras(p.getPosition(partial), (int) h.b().x, age, shots(e.getKey()), p == self);
        }
        for (Fx f : EFFECTS)                                                 // o último tiro sai quando os círculos já sumiram
            if (f.kind() == Payloads.LightningFx.SHOT && !NADARAS.containsKey(f.id())) scenes.beam(f.a(), f.b(), (t - f.born()) / SHOT_LIFE, f.seed(), self != null && self.getId() == f.id());
        for (Iterator<Map.Entry<Integer, long[]>> it = MARKS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, long[]> e = it.next();
            if (t >= e.getValue()[0]) {
                it.remove();
                continue;
            }
            Entity x = level.getEntity(e.getKey());
            if (x == null || !x.isAlive() || x == self) continue;
            scenes.arcs(x, partial, 3, 1.0F);
            if (t < e.getValue()[1]) scenes.mark(x.getPosition(partial).add(0, x.getBbHeight() + 0.55D, 0));
        }
        for (int id : mantles) {
            Entity x = level.getEntity(id);
            if (x != null && x != self && !x.isInvisible()) scenes.arcs(x, partial, 2, 0.8F);
        }
        for (int id : fields) {
            Entity x = level.getEntity(id);
            if (x != null) scenes.field(x, partial, com.gabriel.chronobubble.LightningAmp.field(Math.max(0, ClientAuras.stage(id, 1)), LightningConfig.FIELD_RADIUS.get()), x == self);
        }
        ClientSpatialFx.flush(stack, out, cam, brush.quads);
    }

    private static List<Map.Entry<Integer, Held>> live(Map<Integer, Held> map, float t) {
        map.values().removeIf(h -> t >= h.until());
        return List.copyOf(map.entrySet());
    }

    /** Os tiros da Nadaras de {@code owner} que ainda estão no ar, por círculo. */
    private static Map<Integer, Fx> shots(int owner) {
        Map<Integer, Fx> m = new HashMap<>();
        for (Fx f : EFFECTS) if (f.kind() == Payloads.LightningFx.SHOT && f.id() == owner) m.put(f.ticks(), f);
        return m;
    }
}
