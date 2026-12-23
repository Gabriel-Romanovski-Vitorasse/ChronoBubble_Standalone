package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ManaMethodRules;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.RuneShapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.gabriel.chronobubble.client.ClientSpatialFx.PURPLE;
import static com.gabriel.chronobubble.client.ClientSpatialFx.argb;
import static com.gabriel.chronobubble.client.ClientSpatialFx.ribbon;

/**
 * O círculo de runas do Mana Method. Escrevendo, as runas são douradas (a mana natural): na frente das mãos, em faixa
 * em volta do corpo e na matriz gigante do chão, uma para cada estágio. Prontas, tomam a cor do Espaço e acompanham o mago.
 */
final class ClientManaCircles {
    private static final int GOLD = 0xFFF078, AMBER = 0xF08214, SPACE = 0xE1FAFF, GREEN = 0x96F096;
    private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);
    private static final int CAST_TICKS = 6, BREAK_TICKS = 12;

    private record Circle(int state, int place, int stage, int ticks, int[] times, long born) {
        /** Há quanto tempo se escreve. */
        float written(float t) {
            return ticks + t - born;
        }

        int life() {
            return switch (state) {
                case Payloads.ManaCircle.WRITING -> times[times.length - 1] + 140 - ticks;
                case Payloads.ManaCircle.READY -> ticks + 10;
                case Payloads.ManaCircle.CAST -> CAST_TICKS;
                default -> BREAK_TICKS;
            };
        }
    }

    private static final Map<Integer, Circle> CIRCLES = new HashMap<>();
    private static boolean wasDown;
    /** A recarga do próprio jogador (para o indicador). */
    private static long rechargeEnd;
    private static int recharge;

    private ClientManaCircles() {
    }

    static boolean isEmpty() {
        return CIRCLES.isEmpty();
    }

    static void clear() {
        CIRCLES.clear();
        wasDown = false;
        rechargeEnd = 0;
    }

    static void handle(Payloads.ManaCircle p, long now) {
        var me = Minecraft.getInstance().player;
        if (me != null && me.getId() == p.owner() && p.state() >= Payloads.ManaCircle.CAST) {
            recharge = p.ticks();
            rechargeEnd = now + p.ticks();
        }
        if (p.state() == Payloads.ManaCircle.OFF) CIRCLES.remove(p.owner());
        else CIRCLES.put(p.owner(), new Circle(p.state(), p.place(), p.stage(), p.ticks(), p.times().stream().mapToInt(Integer::intValue).toArray(), now));
    }

    /** Avisa o servidor quando a tecla é apertada ou solta; menu aberto ou janela sem foco contam como solta. */
    static void keyTick(Minecraft mc) {
        boolean down = ChronoBubbleClient.MANA_KEY.isDown() && mc.gui.screen() == null && mc.isWindowActive() && mc.player.isAlive();
        if (down != wasDown) ClientPacketDistributor.sendToServer(new Payloads.ManaKey(down));
        wasDown = down;
    }

    // ---------------------------------------------------------------- desenho

    static void collect(List<ClientSpatialFx.Quad> quads, ClientLevel level, Vec3 cam, float t, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Iterator<Map.Entry<Integer, Circle>> it = CIRCLES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Circle> e = it.next();
            Circle c = e.getValue();
            Entity owner = level.getEntity(e.getKey());
            float age = t - c.born();
            if (age > c.life() || owner == null && age > 10) {
                it.remove();
                continue;
            }
            if (owner == null || age < 0) continue;
            boolean self = owner == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            Vec3 feet = owner.getPosition(partial);
            double yaw = Math.toRadians(owner.getViewYRot(partial));
            Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            // em primeira pessoa o círculo das mãos fica baixo e mais longe, para não tapar a mira
            Vec3 hands = self ? feet.add(0, owner.getEyeHeight() - 0.8D, 0).add(ahead.scale(1.5D)) : feet.add(0, 1.2D, 0).add(ahead.scale(0.95D));
            Vec3 tilt = self ? Y.scale(0.55D).add(ahead.scale(0.83D)) : Y;
            Pen pen = new Pen(quads, cam);
            switch (c.state()) {
                case Payloads.ManaCircle.WRITING -> {
                    write(pen, c, t, feet, hands, side, tilt, self);
                    nature(quads, feet, t, c.place(), owner.getId(), cam);
                }
                case Payloads.ManaCircle.READY -> {
                    float in = Math.min(1.0F, age / 5.0F), out = Math.min(1.0F, Math.max(0.0F, (c.ticks() - age) / 15.0F));
                    pen.color(SPACE, PURPLE, 255 * out);
                    circle(pen, hands, side, tilt, self ? 0.4D : 0.62D, 14, self ? 0.18D : 0.27D, t * 0.06D, 1.0F, false, 0);
                    circle(pen, feet.add(0, 0.06D, 0), X, Z, 1.35D + 2.0D * (1.0F - in) * (c.stage() - 1), 18, 0.4D, -t * 0.04D, 1.0F, false, 2);
                    for (int i = 0; i < c.stage(); i++)                      // quantos estágios ele guarda: runas em pé atrás do mago
                        rune(pen, 3 + i * 4, feet.add(0, 2.35D, 0).add(side.scale((i - (c.stage() - 1) / 2.0D) * 0.5D)), side, Y, self ? 0.0D : 0.38D);
                }
                case Payloads.ManaCircle.CAST -> {
                    float k = age / CAST_TICKS;
                    pen.color(SPACE, PURPLE, 255 * (1.0F - k));
                    circle(pen, hands.add(owner.getViewVector(partial).scale(k * 5.0D)), side, tilt, 0.62D + 1.1D * k * c.stage(), 14, 0.27D + 0.25D * k, t * 0.3D, 1.0F, false, 0);
                }
                default -> shatter(pen, feet, age, c.stage(), owner.getId());
            }
        }
    }

    private static void write(Pen pen, Circle c, float t, Vec3 feet, Vec3 hands, Vec3 side, Vec3 tilt, boolean self) {
        float w = c.written(t);
        int stage = ManaMethodRules.stage((int) w, c.times());
        float[] part = new float[3];
        for (int i = 0; i < c.times().length; i++) {
            float from = i == 0 ? 0 : c.times()[i - 1];
            part[i] = i < stage ? 1.0F : i == stage ? Math.max(0.0F, (w - from) / Math.max(1.0F, c.times()[i] - from)) : 0.0F;
        }
        pen.color(GOLD, AMBER, 255);
        circle(pen, hands, side, tilt, self ? 0.4D : 0.62D, 14, self ? 0.18D : 0.27D, t * 0.03D, part[0], false, 0);
        if (part[1] > 0) circle(pen, feet.add(0, self ? 0.35D : 1.0D, 0), X, Z, self ? 1.9D : 1.75D, 20, self ? 0.3D : 0.46D, -t * 0.02D, part[1], true, 2);
        if (part[2] > 0) {
            circle(pen, feet.add(0, 0.06D, 0), X, Z, 3.0D, 26, 0.62D, t * 0.012D, part[2], false, 4);
            circle(pen, feet.add(0, 0.06D, 0), X, Z, 3.9D, 34, 0.5D, -t * 0.012D, part[2], false, 7);
        }
        if (stage >= 3) {
            float rise = Math.min(1.0F, (w - c.times()[2]) / 8.0F);
            pen.color(GOLD, AMBER, 245 * rise);
            for (int j = 0; j < 10; j++) {
                double a = j * Math.PI / 5 - t * 0.012D;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                rune(pen, j * 5 + 3, feet.add(out.scale(5.0D)).add(0, (self ? 0.0D : 0.3D) + (self ? 0.4D : 0.6D) * rise + 0.12D * Math.sin(t * 0.12D + j), 0), new Vec3(Math.sin(a), 0, -Math.cos(a)), Y, self ? 0.7D : 0.95D);
            }
        }
    }

    /** Runas soltas em círculo no plano (u, v); {@code band}: de pé, em faixa. {@code part}: quanto já se escreveu. */
    private static void circle(Pen pen, Vec3 c, Vec3 u, Vec3 v, double r, int count, double size, double spin, float part, boolean band, int seed) {
        float written = part * count;
        for (int j = 0; j < Math.min(count, Math.ceil(written)); j++) {
            double fresh = part < 1.0F ? Math.max(0.0D, 1.0D - (written - j) / 3.0D) : 0.0D, a = spin + 2.0D * Math.PI * j / count;
            Vec3 out = u.scale(Math.cos(a)).add(v.scale(Math.sin(a))), along = v.scale(Math.cos(a)).subtract(u.scale(Math.sin(a)));
            pen.fade = (float) (1.0D - 0.6D * fresh);
            rune(pen, j * 5 + seed, c.add(out.scale(r + 0.5D * fresh)).add(0, 0.25D * fresh, 0), band ? along.scale(-1) : along, band ? Y : out, size * (1.0D + 0.5D * fresh));
        }
        pen.fade = 1.0F;
    }

    /** Uma runa no plano (along, up): o contorno aceso por baixo e o traço claro por cima. */
    private static void rune(Pen pen, int k, Vec3 c, Vec3 along, Vec3 up, double size) {
        if (size <= 0.0D) return;
        double near = c.distanceTo(pen.cam);
        float clear = pen.fade * (float) Math.max(0.0D, Math.min(1.0D, (near - 0.7D) / 0.6D));     // a que passa colada na câmera some
        if (clear * pen.alpha < 3) return;
        double s = size * 0.5D;
        Vec3 lift = pen.cam.subtract(c).scale(0.012D);                       // o traço claro um pouco à frente do contorno
        for (int layer = 0; layer < 2; layer++) {
            if (layer == 1) c = c.add(lift);
            double w = (layer == 0 ? 0.52D : 0.24D) * s * 0.5D;
            int color = argb((int) (pen.alpha * clear * (layer == 0 ? 0.9F : 1.0F)), layer == 0 ? pen.outer : pen.inner);
            double dist = near * near - layer * 0.02D;                       // a runa inteira tem uma profundidade só: contorno, depois traço
            for (double[][] line : RuneShapes.get(k)) {
                if (line.length == 1) {
                    Vec3 p = at(c, along, up, line[0], s), a = along.scale(w * 1.6D), b = up.scale(w * 1.6D);
                    pen.add(p.add(a), p.add(b), p.subtract(a), p.subtract(b), color, dist);
                }
                for (int i = 0; i + 1 < line.length; i++) {
                    double dx = line[i + 1][0] - line[i][0], dy = line[i + 1][1] - line[i][1], len = Math.sqrt(dx * dx + dy * dy);
                    if (len < 1.0E-6D) continue;
                    Vec3 dir = along.scale(dx / len).add(up.scale(dy / len)), wide = along.scale(-dy / len * w).add(up.scale(dx / len * w)), end = dir.scale(w * 0.4D);
                    Vec3 p = at(c, along, up, line[i], s).subtract(end), q = at(c, along, up, line[i + 1], s).add(end);
                    pen.add(p.add(wide), q.add(wide), q.subtract(wide), p.subtract(wide), color, dist);
                }
            }
        }
    }

    private static Vec3 at(Vec3 c, Vec3 along, Vec3 up, double[] p, double s) {
        return c.add(along.scale(p[0] * s)).add(up.scale(p[1] * s));
    }

    /** Quebrou: as runas se espalham, giram e se apagam. */
    private static void shatter(Pen pen, Vec3 feet, float age, int stage, int seed) {
        Random r = new Random(seed);
        float k = age / BREAK_TICKS;
        pen.color(GOLD, AMBER, 230 * (1.0F - k));
        for (int j = 0; j < 16 + 14 * stage; j++) {
            double a = r.nextDouble() * 2 * Math.PI, d = 0.8D + r.nextDouble() * (0.8D + stage) + k * (0.8D + r.nextDouble()), roll = r.nextDouble() * 6.28D + age * 0.25D;
            Vec3 along = new Vec3(Math.cos(roll), Math.sin(roll), 0), up = new Vec3(-Math.sin(roll), Math.cos(roll), 0);
            rune(pen, j, feet.add(Math.cos(a) * d, 0.2D + 1.6D * r.nextDouble() + 0.5D * k - 1.2D * k * k, Math.sin(a) * d), along, up, 0.2D + 0.25D * r.nextDouble());
        }
    }

    /** A mana natural: fios de luz que saem do chão em volta e vão para o círculo. Lugar rico, mais fios; pobre, poucos. */
    private static void nature(List<ClientSpatialFx.Quad> quads, Vec3 feet, float t, int place, int seed, Vec3 cam) {
        Random r = new Random(seed);
        int n = place == ManaMethodRules.Place.RICH.ordinal() ? 40 : place == ManaMethodRules.Place.POOR.ordinal() ? 8 : 24;
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * 2 * Math.PI, from = 5.0D + 4.0D * r.nextDouble(), phase = r.nextDouble(), high = 0.4D + r.nextDouble();
            double k = (t * 0.035D + phase) % 1.0D;
            Vec3 prev = null;
            for (int j = 0; j < 5; j++) {
                double q = Math.max(0.0D, k - j * 0.025D), d = from * (1.0D - q) + 1.2D * q, b = a + q * 1.3D;
                Vec3 p = feet.add(Math.cos(b) * d, 0.1D + 1.1D * Math.sin(q * Math.PI) * high, Math.sin(b) * d);
                if (prev != null && p.distanceToSqr(cam) > 1.0D)
                    ribbon(quads, prev, p, 0.07F - 0.013F * j, argb((int) (230 * Math.sin(k * Math.PI) * (1.0D - j / 5.0D)), i % 3 == 0 ? GOLD : GREEN), cam);
                prev = p;
            }
        }
    }

    /** Cor e transparência da vez, e onde os quads entram. */
    private static final class Pen {
        final List<ClientSpatialFx.Quad> quads;
        final Vec3 cam;
        int inner, outer;
        float alpha, fade = 1.0F;

        Pen(List<ClientSpatialFx.Quad> quads, Vec3 cam) {
            this.quads = quads;
            this.cam = cam;
        }

        void color(int inner, int outer, float alpha) {
            this.inner = inner;
            this.outer = outer;
            this.alpha = alpha;
        }

        void add(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, double dist) {
            ClientSpatialFx.add(quads, a, b, c, d, argb, dist, cam);
        }
    }

    // ---------------------------------------------------------------- indicador

    private static final int[] PLACE_COLORS = { 0xFF6CE07A, 0xFFFFD84A, 0xFFA8A8B0 };

    /** Três marcas embaixo da mira: enchem enquanto se escreve (verde em lugar rico, dourado no comum, cinza no pobre) e ficam claras com ele pronto. */
    static void hud(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        Circle c = CIRCLES.get(mc.player.getId());
        float t = mc.level.getGameTime() + partial;
        int w = 10, gap = 2, x = g.guiWidth() / 2 - (3 * w + 2 * gap) / 2, y = g.guiHeight() / 2 + 14;
        if (c == null || c.state() > Payloads.ManaCircle.READY) {
            if (t < rechargeEnd && recharge > 0) {
                int full = 3 * w + 2 * gap;
                g.fill(x - 1, y - 1, x + full + 1, y + 2, 0x80101826);
                g.fill(x, y, x + Math.round(full * (1.0F - (rechargeEnd - t) / recharge)), y + 1, 0xFF8890A0);
            }
            return;
        }
        boolean ready = c.state() == Payloads.ManaCircle.READY;
        for (int i = 0; i < 3; i++) {
            int x0 = x + i * (w + gap);
            boolean exists = i < c.times().length;
            g.fill(x0 - 1, y - 1, x0 + w + 1, y + 4, exists ? 0xA0101826 : 0x40101826);
            if (!exists) continue;
            float from = i == 0 ? 0 : c.times()[i - 1];
            float k = ready ? (i < c.stage() ? 1.0F : 0.0F) : Math.max(0.0F, Math.min(1.0F, (c.written(t) - from) / Math.max(1.0F, c.times()[i] - from)));
            if (k > 0) g.fill(x0, y, x0 + Math.round(w * k), y + 3, ready ? 0xFFE1FAFF : PLACE_COLORS[c.place()]);
        }
        if (ready) g.fill(x, y + 5, x + Math.round((3 * w + 2 * gap) * Math.max(0.0F, 1.0F - (t - c.born()) / c.ticks())), y + 6, 0xFF9650E6);
    }
}
