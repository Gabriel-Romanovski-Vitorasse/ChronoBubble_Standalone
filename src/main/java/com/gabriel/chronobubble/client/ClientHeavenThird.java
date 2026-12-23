package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.SpatialConfig;
import com.gabriel.chronobubble.ThirdRules;
import com.gabriel.chronobubble.ThirdTimeline;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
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
import static com.gabriel.chronobubble.client.ClientSpatialFx.cube;
import static com.gabriel.chronobubble.client.ClientSpatialFx.disc;
import static com.gabriel.chronobubble.client.ClientSpatialFx.ribbon;
import static com.gabriel.chronobubble.client.ClientSpatialFx.ring;

/**
 * O Terço do Céu no cliente: para onde o gigante ({@link GlassGiant}) olha, onde está cada punho, o aviso e o estrago do
 * soco, o contorno da área com o céu quebrado em volta, e o Apagar o Mundo (o orbe entre as mãos e a esfera roxa).
 */
final class ClientHeavenThird {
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
        /** Para onde ele está virado e a pupila, seguindo devagar o que ele mira. */
        double yaw = Double.NaN, lookX, lookY;
        float drawnAt;
        Vec3 aim;
        final Strike[] strikes = new Strike[2];                    // punho esquerdo, punho direito

        Third(int owner, Vec3 center, float radius, float born, float until) {
            this.owner = owner;
            this.center = center;
            this.radius = radius;
            this.born = born;
            this.until = until;
        }
    }

    /** Um soco: onde cai, quando foi avisado, quanto dura o aviso e quando foi desfeito (-1 = não foi). */
    private static final class Strike {
        final Vec3 at;
        final float born;
        final int warn;
        float cancelled = -1.0F;

        Strike(Vec3 at, float born, int warn) {
            this.at = at;
            this.born = born;
            this.warn = warn;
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
            case Payloads.SpatialThird.STRIKE -> {
                if (t == null) return;
                if (p.ticks() <= 0) {                              // o dono caiu no meio do aviso: os punhos voltam
                    for (Strike s : t.strikes) if (s != null && s.cancelled < 0 && now < s.born + s.warn) s.cancelled = now;
                    return;
                }
                t.aim = p.center();
                Vec3 to = p.center().subtract(t.center);
                double yaw = Math.atan2(to.x, to.z), side = Double.isNaN(t.yaw) ? 1 : Math.sin(yaw - t.yaw);
                int hand = side >= 0 ? 1 : 0;
                if (busy(t.strikes[hand], now)) hand = 1 - hand;
                t.strikes[hand] = new Strike(p.center(), now, p.ticks());
            }
            default -> {
            }
        }
    }

    private static boolean busy(Strike s, float t) {
        return s != null && t < s.born + s.warn + ThirdTimeline.RETURN;
    }

    static void collect(PoseStack stack, SubmitNodeCollector out, List<ClientSpatialFx.Quad> quads, Vec3 cam, float t, float partial) {
        if (THIRDS.isEmpty()) return;
        GlassGiant giant = new GlassGiant(quads, cam);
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
            body(quads, giant, th, t, age, fade, broken, partial, cam);
            if (blasted) blast(quads, th, t - th.endAt, cam);
        }
        giant.submit(stack, out);
    }

    /** Vira o gigante e a pupila um pouco por quadro, na direção do último alvo (ou de onde o dono estava olhando). */
    private static void turn(Third th, float t) {
        if (Double.isNaN(th.yaw)) {
            var level = Minecraft.getInstance().level;
            Entity owner = level == null ? null : level.getEntity(th.owner);
            Vec3 to = owner == null ? new Vec3(0, 0, 1) : th.center.subtract(owner.position());
            th.yaw = Math.atan2(to.x, to.z);
            th.drawnAt = t;
        }
        double k = 1.0D - Math.exp(-0.18D * Math.max(0.0F, Math.min(20.0F, t - th.drawnAt)));
        th.drawnAt = t;
        double wantX = 0, wantY = 0;
        if (th.aim != null) {
            Vec3 to = th.aim.subtract(th.center);
            double turn = Math.atan2(to.x, to.z) - th.yaw;
            turn = Math.atan2(Math.sin(turn), Math.cos(turn));             // pelo lado mais curto
            th.yaw += turn * k * 0.8D;
            wantX = Math.max(-1, Math.min(1, Math.sin(turn) * 1.5D));
            wantY = Math.max(-1, Math.min(1, (to.y - GlassGiant.EYE_Y) / Math.max(4.0D, to.horizontalDistance())));
        }
        th.lookX += (wantX - th.lookX) * k;
        th.lookY += (wantY - th.lookY) * k;
    }

    private static void body(List<ClientSpatialFx.Quad> quads, GlassGiant giant, Third th, float t, float age, float fade, float broken, float partial, Vec3 cam) {
        if (fade <= 0.01F) return;
        turn(th, t);
        Vec3 c = th.center, up = new Vec3(0, 1, 0);
        float grown = Math.min(ThirdTimeline.assemble(age), fade);
        ring(quads, c.add(0, 0.06D, 0), up, th.radius * grown, 0.1F, argb((int) (170 * fade), CYAN), cam);      // a área
        sky(quads, th, grown, cam);
        GlassGiant.Frame f = GlassGiant.body(c, th.yaw, age);
        boolean deleting = th.deleteAt >= 0 && (th.endAt < 0 || th.erased);
        float call = deleting ? ThirdTimeline.assemble((t - th.deleteAt) * 2.0F) : 0.0F;
        GlassGiant.Hand[] hands = new GlassGiant.Hand[2];
        for (int i = 0; i < 2; i++) hands[i] = hand(quads, th.strikes[i], f, i == 0 ? -1 : 1, t, age, call, cam);
        giant.draw(f, age, Math.min(age, ThirdTimeline.ASSEMBLE * fade), th.lookX, th.lookY - call * 0.6D, hands[1], hands[0], call);
        if (deleting && th.endAt < 0) orb(quads, th, f.at(0, 4.9D, 5.0D), t, partial, cam);
        if (broken > 0.0F) {                                                // os cacos saem do corpo e caem
            java.util.Random r = new java.util.Random(th.owner * 31L + 7L);
            for (int i = 0; i < 40; i++) {
                Vec3 at = f.at(r.nextGaussian() * 2.2D, 1.0D + r.nextDouble() * 12.0D, r.nextGaussian()), dir = at.subtract(c.add(0, 6, 0)).normalize();
                at = at.add(dir.scale(broken * (2.0D + 4.0D * r.nextDouble()))).add(0, -broken * broken * 5.0D, 0);
                float spin = broken * 6.0F + i;
                cube(quads, at, 0.12F + 0.2F * r.nextFloat(), spin, spin * 0.6F, argb((int) (150 * fade), GLASS), argb((int) (230 * fade), WHITE), cam);
            }
        }
    }

    /** Onde está um punho agora: em repouso, no meio de um soco ou de mãos abertas em volta do orbe ({@code call}). */
    private static GlassGiant.Hand hand(List<ClientSpatialFx.Quad> quads, Strike s, GlassGiant.Frame f, int side, float t, float age, float call, Vec3 cam) {
        GlassGiant.Hand rest = GlassGiant.rest(f, side, age);
        if (call > 0.0F) {
            Vec3 dir = f.dir(-side, 0, 0.12D).normalize();
            rest = new GlassGiant.Hand(lerp(rest.pos(), f.at(side * 3.5D, 4.7D, 4.6D), call), lerp(rest.dir(), dir, call).normalize(), f.y(), 1.0F - 0.75F * call);
        }
        if (!busy(s, t)) return rest;
        float now = s.cancelled >= 0 ? s.cancelled - s.born : t - s.born;
        float raise = ThirdTimeline.raise(now, s.warn), fall = ThirdTimeline.fall(now, s.warn);
        float back = s.cancelled >= 0 ? ThirdTimeline.assemble((t - s.cancelled) * 2.0F) : ThirdTimeline.back(now, s.warn);
        if (s.at.distanceToSqr(f.o()) > 24.0D * 24.0D) {                    // ele foi levado para longe no meio do soco: só o aviso e o estrago
            if (s.cancelled < 0) punch(quads, s, now, s.at, s.at, 0.0F, cam);
            return rest;
        }
        Vec3 high = f.at(side * 5.6D, 9.6D, 3.4D), low = s.at.add(0, 1.45D, 0), down = new Vec3(0, -1, 0).add(f.z().scale(0.06D)).normalize();
        Vec3 pos = lerp(lerp(lerp(rest.pos(), high, raise), low, fall), rest.pos(), back);
        Vec3 aim = lerp(lerp(rest.dir(), lerp(s.at.subtract(high).normalize(), down, fall), raise), rest.dir(), back).normalize();
        Vec3 up = lerp(f.y(), f.z(), fall * (1.0F - back));
        if (s.cancelled < 0) punch(quads, s, now, high, pos, fall, cam);
        return new GlassGiant.Hand(pos, aim, up, rest.grip());
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return a.add(b.subtract(a).scale(k));
    }

    /** O aviso no chão, o rastro da queda e o chão rachando em volta do punho. */
    private static void punch(List<ClientSpatialFx.Quad> quads, Strike s, float age, Vec3 high, Vec3 pos, float fall, Vec3 cam) {
        Vec3 up = new Vec3(0, 1, 0), g = s.at.add(0, 0.07D, 0);
        double radius = ThirdRules.FIST_RADIUS;
        if (age < s.warn) {
            float in = Math.min(1.0F, age / 3.0F);
            ring(quads, g, up, radius, 0.13F, argb((int) (255 * in), PURPLE), cam);
            ring(quads, g, up, radius * age / s.warn, 0.08F, argb((int) (255 * in), WHITE), cam);
        }
        float since = age - s.warn, trail = fall * (1.0F - Math.max(0.0F, since) / 3.0F);
        if (trail > 0.0F) {
            for (int i = 0; i < 4; i++) {
                Vec3 o = new Vec3(Math.cos(i * Math.PI / 2) * 0.6D, 0, Math.sin(i * Math.PI / 2) * 0.6D);
                ribbon(quads, high.add(o), pos.add(o).add(0, 0.8D, 0), 0.16F, argb((int) (130 * trail), WHITE), cam);
            }
        }
        if (since < 0.0F) return;
        float k = 1.0F - Math.min(1.0F, since / 13.0F);
        java.util.Random r = new java.util.Random((long) (s.born * 31L));
        for (int i = 0; i < 13; i++) {
            double a = 2 * Math.PI * i / 13 + (r.nextDouble() - 0.5D) * 0.3D;
            Vec3 from = g;
            for (int j = 1; j < 4; j++) {
                a += (r.nextDouble() - 0.5D) * 0.6D;
                Vec3 to = g.add(Math.cos(a) * j * 0.85D * Math.min(1.0D, since / 2 + 0.5D), 0, Math.sin(a) * j * 0.85D * Math.min(1.0D, since / 2 + 0.5D));
                ribbon(quads, from, to, 0.26F / j, argb((int) (255 * k), PURPLE), cam);
                ribbon(quads, from.add(0, 0.01D, 0), to.add(0, 0.01D, 0), 0.1F / j, argb((int) (255 * k), WHITE), cam);
                from = to;
            }
        }
        ring(quads, g, up, radius + since * 0.22D, 0.16F, argb((int) (255 * k), WHITE), cam);
        for (int i = 0; i < 24; i++) {
            double a = r.nextDouble() * Math.PI * 2, v = 0.10D + 0.14D * r.nextDouble(), h = (0.16D + 0.18D * r.nextDouble()) * since - 0.018D * since * since;
            Vec3 at = g.add(Math.cos(a) * (1.2D + v * since), Math.max(0.0D, h), Math.sin(a) * (1.2D + v * since));
            cube(quads, at, 0.13F, (float) a + since * 0.2F, since * 0.15F, argb((int) (170 * k), GLASS), argb((int) (230 * k), WHITE), cam);
        }
    }

    /** O céu se quebrando: placas de vidro e de vazio paradas no alto, em volta da área. */
    private static void sky(List<ClientSpatialFx.Quad> quads, Third th, float grown, Vec3 cam) {
        java.util.Random r = new java.util.Random(th.owner * 17L + 3L);
        for (int i = 0; i < 26; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = th.radius * (0.65D + 0.5D * r.nextDouble()), y = 8.0D + 10.0D * r.nextDouble();
            double w = (0.8D + 2.2D * r.nextDouble()) * grown, h = (0.25D + 0.5D * r.nextDouble()) * grown;
            boolean dark = r.nextInt(5) < 2;
            Vec3 c = th.center.add(Math.cos(a) * d, y, Math.sin(a) * d), side = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(w), up = new Vec3(0, h, 0);
            add(quads, c.subtract(side).subtract(up), c.add(side).subtract(up), c.add(side).add(up), c.subtract(side).add(up),
                    dark ? argb((int) (225 * grown), VOID) : argb((int) (46 * grown), GLASS), cam);
            if (!dark) continue;
            Vec3 lift = cam.subtract(c).normalize().scale(0.04D);
            for (int j = 0; j < 5; j++) {                                   // as estrelas do lado de lá
                Vec3 at = c.add(side.scale(r.nextDouble() * 1.8D - 0.9D)).add(up.scale(r.nextDouble() * 1.6D - 0.8D)).add(lift);
                ribbon(quads, at, at.add(0, 0.07D, 0), 0.07F, argb((int) (230 * grown), WHITE), cam);
            }
        }
    }

    /** O orbe saindo da varinha do dono até o meio das mãos do gigante, crescendo entre elas. */
    private static void orb(List<ClientSpatialFx.Quad> quads, Third th, Vec3 to, float t, float partial, Vec3 cam) {
        var level = Minecraft.getInstance().level;
        Entity owner = level == null ? null : level.getEntity(th.owner);
        Vec3 from = owner == null ? th.center.add(0, 1.5D, 0)
                : owner.getEyePosition(partial).add(owner.getViewVector(partial).scale(0.6D)).add(0, -0.4D, 0);
        float age = t - th.deleteAt, flight = th.windup * 0.6F;
        for (int j = 7; j >= 0; j--) {
            float k = ThirdTimeline.orb(Math.max(0.0F, age - j * 0.8F), (int) flight);
            if (k < 1.0F) disc(quads, from.add(to.subtract(from).scale(k)), 0.35F - j * 0.035F, argb(220 - j * 25, PURPLE), cam, 0.0D);
        }
        float grow = Math.min(1.0F, Math.max(0.0F, (age - flight) / Math.max(1.0F, th.windup - flight))), r = 0.35F + 1.15F * grow;
        if (age < flight) return;
        disc(quads, to, r * 1.12F, argb(255, WHITE), cam, 0.0D);
        disc(quads, to, r, argb(255, PURPLE), cam, 0.06D);
        disc(quads, to, r * 0.72F, argb(255, VOID), cam, 0.12D);
        ring(quads, to, new Vec3(0.2D, 1, 0.1D), r * 1.5D, 0.07F, argb(230, CYAN), cam);
        ring(quads, to, new Vec3(1, 0.4D, 0.2D), r * 1.7D, 0.07F, argb(230, CYAN), cam);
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
