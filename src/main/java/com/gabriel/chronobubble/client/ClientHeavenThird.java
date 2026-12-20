package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.SpatialConfig;
import com.gabriel.chronobubble.ThirdRules;
import com.gabriel.chronobubble.ThirdTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static com.gabriel.chronobubble.client.ClientSpatialFx.CYAN;
import static com.gabriel.chronobubble.client.ClientSpatialFx.GLASS;
import static com.gabriel.chronobubble.client.ClientSpatialFx.PURPLE;
import static com.gabriel.chronobubble.client.ClientSpatialFx.VOID;
import static com.gabriel.chronobubble.client.ClientSpatialFx.WHITE;
import static com.gabriel.chronobubble.client.ClientSpatialFx.add;
import static com.gabriel.chronobubble.client.ClientSpatialFx.argb;
import static com.gabriel.chronobubble.client.ClientSpatialFx.basis;
import static com.gabriel.chronobubble.client.ClientSpatialFx.cube;
import static com.gabriel.chronobubble.client.ClientSpatialFx.disc;
import static com.gabriel.chronobubble.client.ClientSpatialFx.ribbon;
import static com.gabriel.chronobubble.client.ClientSpatialFx.ring;

/**
 * O Terço do Céu no cliente: a entidade de vidro e luz (coluna, três anéis de placas girando, coroa de cubos que se
 * monta, núcleo roxo, contorno da área) e o Apagar o Mundo (orbe voando, esfera roxa, anéis se partindo).
 */
final class ClientHeavenThird {
    private static final double CORE_Y = 7.0D;
    private static final int SHATTER = 20, BLAST = 16;

    private static final class Third {
        int owner;
        Vec3 center;
        float radius;
        final float born;
        float until;
        float deleteAt = -1.0F;
        int windup, fragments;
        float endAt = -1.0F;
        boolean erased;

        Third(int owner, Vec3 center, float radius, float born, float until) {
            this.owner = owner;
            this.center = center;
            this.radius = radius;
            this.born = born;
            this.until = until;
        }
    }

    private static final Map<Integer, Third> THIRDS = new HashMap<>();

    private ClientHeavenThird() {
    }

    static boolean isEmpty() {
        return THIRDS.isEmpty();
    }

    static void clear() {
        THIRDS.clear();
    }

    static void handle(Payloads.SpatialThird p, long now) {
        Third t = THIRDS.get(p.id());
        switch (p.kind()) {
            case Payloads.SpatialThird.SUMMON, Payloads.SpatialThird.MOVE, Payloads.SpatialThird.STATE -> {
                if (t == null) {                                   // quem chegou depois já vê a entidade montada
                    float born = p.kind() == Payloads.SpatialThird.SUMMON ? now : now - ThirdTimeline.ASSEMBLE;
                    THIRDS.put(p.id(), new Third(p.owner(), p.center(), p.radius(), born, now + p.ticks()));
                } else {
                    t.center = p.center();
                    t.radius = p.radius();
                    t.until = now + p.ticks();
                    if (p.kind() == Payloads.SpatialThird.STATE) t.deleteAt = -1.0F;   // um Apagar cancelado
                }
            }
            case Payloads.SpatialThird.DELETE -> {
                if (t == null) return;
                t.owner = p.owner();
                t.deleteAt = now;
                t.windup = Math.max(1, p.ticks());
                t.fragments = Math.round(p.radius());
            }
            case Payloads.SpatialThird.END, Payloads.SpatialThird.ERASED -> {
                if (t == null || t.endAt >= 0) return;
                t.endAt = now;
                t.erased = ThirdRules.showsBlast(p.kind());
                if (!t.erased) t.deleteAt = -1.0F;              // acabou sem apagar: nada de esfera roxa
            }
            default -> {
            }
        }
    }

    static void collect(List<ClientSpatialFx.Quad> quads, Vec3 cam, float t, float partial) {
        var level = Minecraft.getInstance().level;
        for (Iterator<Third> it = THIRDS.values().iterator(); it.hasNext(); ) {
            Third th = it.next();
            boolean blasted = th.endAt >= 0 && th.erased;
            float endLen = blasted ? BLAST + SHATTER : SHATTER;
            if ((th.endAt >= 0 && t - th.endAt > endLen) || t - th.until > endLen) {   // fim, mesmo se o pacote se perdeu
                it.remove();
                continue;
            }
            float age = t - th.born;
            float fade = th.endAt >= 0 ? 1.0F : ThirdTimeline.fade(th.until - t);
            float broken = 0.0F;
            if (th.endAt >= 0) {
                float since = t - th.endAt - (blasted ? BLAST * 0.5F : 0.0F);
                broken = Math.max(0.0F, Math.min(1.0F, since / SHATTER));
                fade = 1.0F - broken;
            }
            body(quads, th, age, fade, broken, cam);
            if (th.deleteAt >= 0 && th.endAt < 0 && level != null) orb(quads, th, t, partial, level.getEntity(th.owner), cam);
            if (blasted) blast(quads, th, t - th.endAt, cam);
        }
    }

    private static Vec3 core(Third th) {
        return th.center.add(0, CORE_Y, 0);
    }

    private static void body(List<ClientSpatialFx.Quad> quads, Third th, float age, float fade, float broken, Vec3 cam) {
        if (fade <= 0.01F) return;
        float k = ThirdTimeline.assemble(age);
        Vec3 c = th.center, core = core(th), up = new Vec3(0, 1, 0);
        if (broken <= 0.0F) {
            ring(quads, c.add(0, 0.06D, 0), up, th.radius, 0.08F, argb((int) (140 * fade), CYAN), cam);      // a área
            Vec3 top = c.add(0, CORE_Y * 2.0D * k, 0);
            ribbon(quads, c, top, 0.5F, argb((int) (60 * fade), CYAN), cam);                               // a coluna
            ribbon(quads, c, top, 0.12F, argb((int) (210 * fade), WHITE), cam);
        }
        double[][] rings = { { 3.5, 0.55, 0 }, { 5.0, -0.6, 2 }, { 6.5, -0.2, 0 } };
        for (int ri = 0; ri < 3; ri++) {
            double r = rings[ri][0] * k, tilt = rings[ri][1] + Math.sin(age * 0.01D + ri) * 0.08D;
            Vec3 normal = rings[ri][2] == 0 ? new Vec3(0, Math.cos(tilt), Math.sin(tilt)) : new Vec3(Math.sin(tilt), Math.cos(tilt), 0);
            if (broken <= 0.0F) ring(quads, core, normal, r, 0.07F, argb((int) (200 * fade), WHITE), cam);
            Vec3[] b = basis(normal);
            int n = 10 + ri * 2;
            double spin = age * 0.02D * (ri % 2 == 0 ? 1 : -1) + ri;
            for (int i = 0; i < n; i++) {
                double a = spin + 2 * Math.PI * i / n;
                Vec3 radial = b[0].scale(Math.cos(a)).add(b[1].scale(Math.sin(a)));
                Vec3 tangent = normal.cross(radial).normalize();
                Vec3 at = core.add(radial.scale(r));
                if (broken > 0.0F) {                                        // os cacos saem e caem
                    double seed = Math.sin(i * 12.9898D + ri * 78.233D) * 43758.5453D;
                    double jitter = seed - Math.floor(seed);
                    at = at.add(radial.scale(broken * (2.0D + 2.0D * jitter))).add(0, -broken * broken * 5.0D, 0);
                    tangent = tangent.add(normal.scale(broken * jitter * 2.0D)).normalize();
                }
                double s = 0.45D;
                Vec3 p0 = at.add(tangent.scale(-s)).add(normal.scale(-s)), p1 = at.add(tangent.scale(s)).add(normal.scale(-s)),
                        p2 = at.add(tangent.scale(s)).add(normal.scale(s)), p3 = at.add(tangent.scale(-s)).add(normal.scale(s));
                add(quads, p0, p1, p2, p3, argb((int) (55 * fade), GLASS), cam);
                int edge = argb((int) (220 * fade), CYAN);
                ribbon(quads, p0, p1, 0.04F, edge, cam);
                ribbon(quads, p1, p2, 0.04F, edge, cam);
                ribbon(quads, p2, p3, 0.04F, edge, cam);
                ribbon(quads, p3, p0, 0.04F, edge, cam);
            }
        }
        for (int i = 0; i < 16; i++) {                                    // a coroa: cubos subindo da área e se montando
            double a = 2 * Math.PI * i / 16;
            Vec3 goal = core.add(1.6D * Math.cos(a), 4.6D + 0.5D * Math.sin(a * 3), 1.6D * Math.sin(a));
            Vec3 start = c.add(6.4D * Math.cos(a), 0, 6.4D * Math.sin(a));
            float kk = ThirdTimeline.assemble(age * 1.3F - i * 0.4F);
            Vec3 at = start.add(goal.subtract(start).scale(kk));
            if (broken > 0.0F) at = at.add((at.x - c.x) * broken, -broken * broken * 7.0D, (at.z - c.z) * broken);
            float spin = age * 0.04F + i;
            cube(quads, at, 0.35F, spin, spin * 0.6F, argb((int) (110 * fade), GLASS), argb((int) (230 * fade), WHITE), cam);
        }
        if (broken <= 0.0F) {                                            // o núcleo
            float rc = 1.3F * k * (1.0F + 0.06F * (float) Math.sin(age * 0.2D));
            disc(quads, core, rc * 1.2F, argb((int) (255 * fade), WHITE), cam, 0.0D);
            disc(quads, core, rc, argb((int) (255 * fade), PURPLE), cam, 0.01D);
            disc(quads, core, rc * 0.6F, argb((int) (255 * fade), VOID), cam, 0.02D);
        }
    }

    /** O orbe saindo da varinha do dono até o núcleo, com um rastro. */
    private static void orb(List<ClientSpatialFx.Quad> quads, Third th, float t, float partial, Entity owner, Vec3 cam) {
        Vec3 from = owner == null ? th.center.add(0, 1.5D, 0)
                : owner.getEyePosition(partial).add(owner.getViewVector(partial).scale(0.6D)).add(0, -0.4D, 0);
        Vec3 to = core(th);
        float age = t - th.deleteAt;
        for (int j = 7; j >= 0; j--) {
            float k = ThirdTimeline.orb(Math.max(0.0F, age - j * 0.8F), th.windup);
            Vec3 at = from.add(to.subtract(from).scale(k));
            disc(quads, at, 0.35F - j * 0.035F, argb(220 - j * 25, PURPLE), cam, 0.0D);
        }
        Vec3 at = from.add(to.subtract(from).scale(ThirdTimeline.orb(age, th.windup)));
        disc(quads, at, 0.15F, argb(255, WHITE), cam, 0.01D);
    }

    /** Clarão e a esfera roxa crescendo até o raio do apagão e implodindo. */
    private static void blast(List<ClientSpatialFx.Quad> quads, Third th, float since, Vec3 cam) {
        if (since > BLAST + 4) return;
        float r = (float) ThirdRules.deleteRadius(SpatialConfig.DELETE_BASE_RADIUS.get(), SpatialConfig.DELETE_RADIUS_PER_FRAGMENT.get(),
                SpatialConfig.DELETE_MAX_RADIUS.get(), Math.max(1, th.fragments));
        float grow = since < 4 ? since / 4.0F : since < BLAST ? 1.0F : 1.0F - (since - BLAST) / 4.0F;
        float a = since < BLAST ? 1.0F : 1.0F - (since - BLAST) / 4.0F;
        Vec3 c = th.center;
        if (since < 3) disc(quads, c, r * 2.0F, argb((int) (220 * (1.0F - since / 3.0F)), WHITE), cam, 0.0D);
        disc(quads, c, r * grow * 1.06F, argb((int) (255 * a), WHITE), cam, 0.01D);
        disc(quads, c, r * grow, argb((int) (230 * a), PURPLE), cam, 0.02D);
        disc(quads, c, r * grow * 0.8F, argb((int) (255 * a), VOID), cam, 0.03D);
        for (Vec3 n : new Vec3[] { new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1) })
            ring(quads, c, n, r * grow, 0.08F, argb((int) (200 * a), CYAN), cam);
    }
}
