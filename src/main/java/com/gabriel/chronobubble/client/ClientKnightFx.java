package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.client.ClientSpatialFx.Quad;
import com.gabriel.chronobubble.contract.ContractRules;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.gabriel.chronobubble.client.ClientSpatialFx.add;
import static com.gabriel.chronobubble.client.ClientSpatialFx.argb;
import static com.gabriel.chronobubble.client.ClientSpatialFx.ribbon;

/**
 * Os avisos dos golpes do Cavaleiro do Vazio, desenhados no chão: a área roxa enche até a hora em que o golpe acerta. As
 * pedras do desabamento têm sombra vermelha, como os golpes de O Sem-Nome ({@link Payloads.KnightFx#RED}).
 * Também puxa o próprio jogador para a Fenda (quem move o jogador é o cliente dele).
 */
final class ClientKnightFx {
    private static final int GLOW = 0xB060FF, HOT = 0xE8C4FF, DANGER = 0xE02A30, EMBER = 0xFF8070, GUARD = 0x3AA8D0, FROST = 0xBFF0FF, VOID = 0x0A0412;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** Ticks a mais de brilho depois que o golpe acerta. */
    private static final int AFTER = 8;

    private record Mark(Payloads.KnightFx fx, long born) {
    }

    private static final List<Mark> MARKS = new ArrayList<>();

    private ClientKnightFx() {
    }

    static void clear() {
        MARKS.clear();
    }

    static void handle(Payloads.KnightFx fx, long now) {
        if (fx.kind() == Payloads.KnightFx.CLEAR) {                             // o golpe foi cortado: os avisos dele somem
            ClientContractFx.clearSwords();
            MARKS.removeIf(m -> {                                               // a pétala some do mesmo jeito: o aviso dela fica
                int kind = m.fx.kind() & ~Payloads.KnightFx.RED;
                return fx.width() > 0 || kind != Payloads.KnightFx.BLADE && kind != Payloads.KnightFx.CRACK && kind != Payloads.KnightFx.PETAL;
            });
            return;
        }
        if (fx.kind() == Payloads.KnightFx.SWORD) {
            ClientContractFx.sword(fx, now);
            return;
        }
        if (fx.kind() == Payloads.KnightFx.CRACK) MARKS.removeIf(m -> m.fx.kind() == Payloads.KnightFx.CRACK);
        if (MARKS.size() > 60) MARKS.removeFirst();
        MARKS.add(new Mark(fx, now));
    }

    /** A cada tick do cliente: a Fenda puxa. Correr para fora vence a puxada. */
    static void tick(Minecraft mc) {
        if (MARKS.isEmpty() || mc.level == null || mc.player == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        var p = mc.player;
        if (p.isCreative() || p.isSpectator() || !p.isAlive()) return;
        for (Mark m : MARKS) {
            if (m.fx.kind() != Payloads.KnightFx.RIFT || now - m.born >= m.fx.ticks()) continue;
            Vec3 pull = m.fx.at().subtract(p.position());
            double d = pull.length();
            if (d > m.fx.radius() || d < 0.6D) continue;
            Vec3 v = pull.scale(0.05D / d);
            p.setDeltaMovement(p.getDeltaMovement().add(v.x, Math.min(v.y, 0.0D), v.z));
        }
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        if (MARKS.isEmpty()) return;
        List<Quad> quads = new ArrayList<>();
        MARKS.removeIf(m -> (now - m.born) + partial > m.fx.ticks() + (lingers(m.fx.kind()) ? AFTER : 0) || now < m.born - 20);
        for (Mark m : MARKS) {
            float t = Math.max(0.0F, (now - m.born) + partial), k = Math.min(1.0F, t / m.fx.ticks());
            float after = Math.max(0.0F, t - m.fx.ticks()) / AFTER;             // 0 → 1 depois do golpe
            draw(quads, m.fx, t, k, after, cam);
        }
        ClientSpatialFx.flush(stack, out, cam, quads);
    }

    private static boolean lingers(int flagged) {
        int kind = flagged & ~Payloads.KnightFx.RED;
        return kind != Payloads.KnightFx.BLADE && kind != Payloads.KnightFx.WAVE && kind != Payloads.KnightFx.CRACK;
    }

    private static void draw(List<Quad> quads, Payloads.KnightFx f, float t, float k, float after, Vec3 cam) {
        Vec3 c = f.at().add(0, 0.06D, 0);
        float r = f.radius(), fade = 1.0F - after;
        int kind = f.kind() & ~Payloads.KnightFx.RED;
        boolean red = kind != f.kind(), guard = kind == Payloads.KnightFx.GUARD;
        int glow = red ? DANGER : guard ? GUARD : GLOW, hot = red ? EMBER : guard ? FROST : HOT;
        // no vermelho o aviso é mais cheio: o chão da ilha é negro
        int soft = argb((int) ((after > 0 ? 170 : red ? 80 : 45) * fade), glow), full = argb((int) ((after > 0 ? 200 : red ? 120 : 80) * fade), after > 0 ? hot : glow),
                line = argb((int) (230 * fade), hot);
        switch (kind) {
            case Payloads.KnightFx.FAN -> {
                double mid = Math.atan2(f.dir().z, f.dir().x), half = Math.toRadians(f.width());
                sector(quads, c, mid - half, mid + half, 0, r, soft, cam);
                sector(quads, c.add(0, 0.01D, 0), mid - half, mid + half, 0, r * k, full, cam);
                arc(quads, c.add(0, 0.02D, 0), mid - half, mid + half, r, 0.09F, line, cam);
                for (double a : new double[] { mid - half, mid + half }) strip(quads, c.add(0, 0.02D, 0), at(c, a, r), 0.09F, line, cam);
            }
            case Payloads.KnightFx.LINE -> {
                Vec3 side = f.dir().cross(UP).normalize().scale(f.width()), end = f.dir().scale(r);
                add(quads, c.add(side), c.add(side).add(end), c.subtract(side).add(end), c.subtract(side), soft, cam);
                Vec3 up = c.add(0, 0.01D, 0), part = end.scale(k);
                add(quads, up.add(side), up.add(side).add(part), up.subtract(side).add(part), up.subtract(side), full, cam);
                Vec3 e = c.add(0, 0.02D, 0);
                strip(quads, e.add(side), e.add(side).add(end), 0.09F, line, cam);
                strip(quads, e.subtract(side), e.subtract(side).add(end), 0.09F, line, cam);
                strip(quads, e.add(side).add(end), e.subtract(side).add(end), 0.09F, line, cam);
            }
            case Payloads.KnightFx.CIRCLE -> circle(quads, c, r, k, soft, full, line, cam);
            case Payloads.KnightFx.WAVE -> {
                float at = r * k;
                int wall = argb((int) (190 * (1.0F - k * 0.5F)), GLOW), top = argb((int) (230 * (1.0F - k * 0.5F)), HOT);
                int n = 40;
                for (int i = 0; i < n; i++) {                                   // um muro baixo de luz: dá para pular
                    double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
                    Vec3 p = at(c, a, at), q = at(c, b, at);
                    double h = 0.45D + 0.12D * Math.sin(i * 2.3D + t);
                    add(quads, p, q, q.add(0, h, 0), p.add(0, h, 0), wall, cam);
                    ribbon(quads, p.add(0, h, 0), q.add(0, h, 0), 0.08F, top, cam);
                }
                sector(quads, c, 0, Math.PI * 2, Math.max(0, at - 1.2F), at, argb(70, GLOW), cam);
            }
            case Payloads.KnightFx.BLADE -> blade(quads, f, t, glow, hot, cam);
            case Payloads.KnightFx.RIFT -> {
                float burst = f.width();
                sector(quads, c, 0, Math.PI * 2, burst, r, argb((int) (26 * fade), GLOW), cam);
                circle(quads, c.add(0, 0.01D, 0), burst, k, soft, full, line, cam);
                sector(quads, c.add(0, 0.04D, 0), 0, Math.PI * 2, 0, 0.5F + 0.5F * k, argb((int) (240 * fade), VOID), cam);
                for (int i = 0; i < 10; i++) {                                  // riscos correndo para o meio
                    double a = i * Math.PI / 5 + t * 0.02D;
                    double from = r * (1.0D - (t * 0.04D + i * 0.37D) % 1.0D);
                    if (after <= 0 && from > 1.2D) strip(quads, at(c, a, from).add(0, 0.05D, 0), at(c, a - 0.12D, Math.max(0.8D, from - 1.1D)).add(0, 0.05D, 0), 0.07F, argb(170, HOT), cam);
                }
            }
            case Payloads.KnightFx.CUT -> {
                sector(quads, c, 0, Math.PI * 2, 0, r, argb((int) ((after > 0 ? 120 : 20 + 40 * k) * fade), after > 0 ? HOT : GLOW), cam);
                arc(quads, c.add(0, 0.02D, 0), 0, Math.PI * 2, r * (1.0F - 0.92F * k), 0.14F, line, cam);      // o anel fecha até ele
                arc(quads, c.add(0, 0.02D, 0), 0, Math.PI * 2, r, 0.12F, line, cam);
            }
            case Payloads.KnightFx.RAIN -> {
                circle(quads, c, r, k, soft, full, line, cam);
                float fall = Math.max(0.0F, (k - 0.75F) * 4.0F);                // o pilar desce da fenda no fim do aviso
                if (fall > 0) beam(quads, c.add(0, 13.0D * (1.0D - fall), 0), c.add(0, 13.0D, 0), 0.5F * fade + 0.1F, argb((int) (200 * fade), GLOW), argb((int) (230 * fade), HOT), cam);
            }
            case Payloads.KnightFx.ROCK -> {
                circle(quads, c, r, k, argb((int) (90 * fade), DANGER), argb((int) (130 * fade), DANGER), argb((int) (230 * fade), 0xFF8070), cam);
                float fall = (k - 0.6F) / 0.4F;                                 // a pedra aparece no fim do aviso
                if (fall > 0 && after <= 0) rock(quads, c.add(0, 0.7D + 11.0D * (1.0D - fall * fall), 0), t * 0.15D, cam);
            }
            case Payloads.KnightFx.CRACK -> {                                   // a fenda aberta no alto da cúpula
                float in = Math.min(1.0F, t / 6.0F) * (0.9F + 0.1F * (float) Math.sin(t * 0.2F));
                sector(quads, f.at(), 0, Math.PI * 2, 0, r * in, argb(235, VOID), cam);
                arc(quads, f.at().subtract(0, 0.03D, 0), 0, Math.PI * 2, r * in, 0.25F, argb(230, GLOW), cam);
                for (int i = 0; i < 7; i++) {
                    double a = i * 0.9D;
                    strip(quads, at(f.at(), a, r * in).subtract(0, 0.03D, 0), at(f.at(), a + 0.16D, r * in + 0.8D + 0.5D * (i % 3)).subtract(0, 0.03D, 0), 0.12F, argb(200, HOT), cam);
                }
            }
            case Payloads.KnightFx.PETAL -> petal(quads, c, (int) f.width(), argb((int) ((((int) t / 4 & 1) == 0 ? 90 : 170) * fade), DANGER), line, cam);
            case Payloads.KnightFx.GUARD -> {                                   // não bata agora: o anel azul fecha enquanto ele guarda
                for (double y : new double[] { 0.0D, 0.7D, 1.4D, 2.1D }) arc(quads, c.add(0, y, 0), 0, Math.PI * 2, r, 0.12F, line, cam);
                if (after <= 0) arc(quads, c.add(0, 0.02D, 0), 0, Math.PI * 2 * (1.0F - k), r + 0.3F, 0.2F, full, cam);
            }
            default -> {
            }
        }
    }

    /** A pétala da ilha que vai sumir, no contorno dela. */
    private static void petal(List<Quad> quads, Vec3 c, int petal, int fill, int line, Vec3 cam) {
        double mid = Math.PI / 2 + petal * Math.PI * 2 / ContractRules.PETALS, half = Math.PI / ContractRules.PETALS;
        int n = 14;
        for (int i = 0; i < n; i++) {
            double a = mid - half + 2 * half * i / n, b = mid - half + 2 * half * (i + 1) / n;
            Vec3 out0 = at(c, a, ContractRules.edge(Math.cos(a), Math.sin(a))), out1 = at(c, b, ContractRules.edge(Math.cos(b), Math.sin(b)));
            Vec3 in0 = at(c, a, ContractRules.CORE), in1 = at(c, b, ContractRules.CORE);
            add(quads, in0, out0, out1, in1, fill, cam);
            strip(quads, out0.add(0, 0.02D, 0), out1.add(0, 0.02D, 0), 0.15F, line, cam);
            strip(quads, in0.add(0, 0.02D, 0), in1.add(0, 0.02D, 0), 0.15F, line, cam);
            if (i == 0) strip(quads, in0.add(0, 0.02D, 0), out0.add(0, 0.02D, 0), 0.15F, line, cam);
            if (i == n - 1) strip(quads, in1.add(0, 0.02D, 0), out1.add(0, 0.02D, 0), 0.15F, line, cam);
        }
    }

    private static void circle(List<Quad> quads, Vec3 c, float r, float k, int soft, int full, int line, Vec3 cam) {
        sector(quads, c, 0, Math.PI * 2, 0, r, soft, cam);
        sector(quads, c.add(0, 0.01D, 0), 0, Math.PI * 2, 0, r * k, full, cam);
        arc(quads, c.add(0, 0.02D, 0), 0, Math.PI * 2, r, 0.09F, line, cam);
    }

    /** Lâmina em meia-lua, deitada, com a ponta da curva para a frente. */
    private static void blade(List<Quad> quads, Payloads.KnightFx f, float t, int glow, int hot, Vec3 cam) {
        Vec3 c = f.at().add(f.dir().scale(t)), fwd = f.dir().normalize();
        Vec3 side = fwd.cross(UP);
        if (side.lengthSqr() < 1.0E-4D) side = new Vec3(1, 0, 0);
        side = side.normalize().scale(f.radius());
        Vec3 prevOut = null, prevIn = null;
        for (int i = 0; i <= 10; i++) {
            double a = (i / 10.0D - 0.5D) * Math.PI * 0.95D;
            Vec3 outer = c.add(side.scale(Math.sin(a))).add(fwd.scale((Math.cos(a) - 0.6D) * f.radius()));
            Vec3 inner = c.add(side.scale(Math.sin(a) * 0.94D)).add(fwd.scale((Math.cos(a) * 0.45D - 0.6D) * f.radius()));
            if (prevOut != null) {
                add(quads, prevIn, prevOut, outer, inner, argb(210, glow), cam);
                ribbon(quads, prevOut, outer, 0.12F, argb(240, hot), cam);
            }
            prevOut = outer;
            prevIn = inner;
        }
    }

    /** Um bloco de pedra girando. */
    private static void rock(List<Quad> quads, Vec3 c, double turn, Vec3 cam) {
        Vec3[] p = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -0.65D : 0.65D, y = (i & 2) == 0 ? -0.55D : 0.55D, z = (i & 4) == 0 ? -0.65D : 0.65D;
            double w = y * Math.sin(turn) + z * Math.cos(turn);
            p[i] = c.add(x * Math.cos(turn) - w * Math.sin(turn), y * Math.cos(turn) - z * Math.sin(turn), x * Math.sin(turn) + w * Math.cos(turn));
        }
        int[][] faces = { { 0, 1, 3, 2 }, { 4, 5, 7, 6 }, { 0, 1, 5, 4 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 3, 7, 5 } };
        int[] shades = { 0x3A3A40, 0x34343A, 0x26262B, 0x4C4C54, 0x303036, 0x404047 };
        for (int i = 0; i < 6; i++) add(quads, p[faces[i][0]], p[faces[i][1]], p[faces[i][2]], p[faces[i][3]], argb(255, shades[i]), cam);
    }

    private static void beam(List<Quad> quads, Vec3 a, Vec3 b, float half, int color, int core, Vec3 cam) {
        ribbon(quads, a, b, half * 2.0F, color, cam);
        ribbon(quads, a, b, half * 0.8F, core, cam);
    }

    private static Vec3 at(Vec3 c, double angle, double r) {
        return c.add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
    }

    /** Faixa deitada no chão (não vira para a câmera). */
    private static void strip(List<Quad> quads, Vec3 a, Vec3 b, float width, int color, Vec3 cam) {
        Vec3 s = b.subtract(a).cross(UP);
        if (s.lengthSqr() < 1.0E-8D) return;
        s = s.normalize().scale(width * 0.5D);
        add(quads, a.add(s), b.add(s), b.subtract(s), a.subtract(s), color, cam);
    }

    /** Setor de coroa circular no chão, entre dois ângulos e dois raios. */
    private static void sector(List<Quad> quads, Vec3 c, double from, double to, double r0, double r1, int color, Vec3 cam) {
        if ((color >>> 24) < 3 || r1 - r0 < 0.01D) return;
        int n = Math.max(6, (int) Math.ceil((to - from) / 0.2D));
        for (int i = 0; i < n; i++) {
            double a = from + (to - from) * i / n, b = from + (to - from) * (i + 1) / n;
            add(quads, at(c, a, r0), at(c, a, r1), at(c, b, r1), at(c, b, r0), color, cam);
        }
    }

    private static void arc(List<Quad> quads, Vec3 c, double from, double to, double r, float width, int color, Vec3 cam) {
        sector(quads, c, from, to, Math.max(0.0D, r - width * 0.5D), r + width * 0.5D, color, cam);
    }
}
