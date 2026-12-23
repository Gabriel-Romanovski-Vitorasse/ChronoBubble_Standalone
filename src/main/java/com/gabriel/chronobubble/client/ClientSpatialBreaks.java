package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.CubeTimeline;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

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

/** O espaço se partindo: a rachadura no corpo, a caixa que fatia e engole, a barreira trincando e a cela esmagada. */
final class ClientSpatialBreaks {
    private ClientSpatialBreaks() {
    }

    private static float clamp(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    // ---------------------------------------------------------------- rachadura

    /** O tamanho da rachadura num corpo (1 = um zumbi). */
    private static double size(Entity e) {
        return Math.max(0.45D, Math.min(3.0D, Math.max(e.getBbHeight() / 1.95D, e.getBbWidth() / 1.2D)));
    }

    /**
     * A fenda serrilhada atravessando o corpo na diagonal, com o vazio dentro, galhos finos e duas placas de vidro
     * escorregadas em sentidos opostos. Abre larga no golpe, assenta em {@code 6} ticks e some nos últimos 10.
     */
    static void crack(List<ClientSpatialFx.Quad> quads, Entity e, float age, float left, float partial, long seed, Vec3 cam) {
        double s = size(e);
        float fresh = 1.0F - clamp(age / 6.0F), alpha = clamp(left / 10.0F) * (0.85F + 0.15F * fresh);
        gash(quads, e.getPosition(partial).add(0, e.getBbHeight() * 0.54D, 0), s, e.getBbWidth() * 0.5D + 0.14D, 0.85F + 0.65F * fresh, alpha, 0.9F + 0.5F * fresh, seed, cam);
    }

    private static void gash(List<ClientSpatialFx.Quad> quads, Vec3 center, double s, double front, float open, float alpha, float shift, long seed, Vec3 cam) {
        Vec3 n = cam.subtract(center).multiply(1, 0, 1);
        n = n.lengthSqr() < 1.0E-6D ? new Vec3(0, 0, 1) : n.normalize();
        Vec3 side = new Vec3(0, 1, 0).cross(n).normalize(), c = center.add(n.scale(front));
        Random r = new Random(seed);
        Vec3[] p = new Vec3[7];
        for (int i = 0; i < 7; i++) {
            double jag = i > 0 && i < 6 ? (r.nextDouble() - 0.5D) * 0.28D : 0.0D;
            p[i] = c.add(side.scale((-0.5D + i / 6.0D) * s)).add(0, (-0.55D + 1.1D * i / 6.0D + jag) * s, 0);
        }
        Vec3 along = p[6].subtract(p[0]).normalize(), across = n.cross(along).normalize();
        for (int k = -1; k <= 1; k += 2) {                                  // as duas metades fora de lugar
            Vec3 off = along.scale(k * 0.10D * shift * s).add(n.scale(0.02D)), lip = across.scale(k * 0.05D * s);
            Vec3 rim0 = p[0].add(off).add(across.scale(k * 0.25D * s)).add(along.scale(0.10D * s));
            Vec3 rim3 = p[3].add(off).add(across.scale(k * 0.41D * s)), rim6 = p[6].add(off).add(across.scale(k * 0.25D * s)).subtract(along.scale(0.10D * s));
            Vec3[] rim = { rim0, lerp(rim0, rim3, 1 / 3.0D), lerp(rim0, rim3, 2 / 3.0D), rim3, lerp(rim3, rim6, 1 / 3.0D), lerp(rim3, rim6, 2 / 3.0D), rim6 };
            for (int i = 0; i < 6; i++) {
                add(quads, p[i].add(off).add(lip), p[i + 1].add(off).add(lip), rim[i + 1], rim[i], argb((int) (62 * alpha), GLASS), cam);
                ribbon(quads, rim[i], rim[i + 1], (float) (0.02D * s), argb((int) (150 * alpha), WHITE), cam);
            }
            ribbon(quads, p[0].add(off).add(lip), rim[0], (float) (0.02D * s), argb((int) (150 * alpha), WHITE), cam);
            ribbon(quads, p[6].add(off).add(lip), rim[6], (float) (0.02D * s), argb((int) (150 * alpha), WHITE), cam);
        }
        double[] wide = { 1.5D, 1.12D, 0.9D, 0.62D };
        int[] tone = { argb((int) (110 * alpha), CYAN), argb((int) (240 * alpha), WHITE), argb((int) (255 * alpha), PURPLE), argb((int) (255 * alpha), VOID) };
        for (int m = 0; m < 4; m++) {                                       // do claro para o vazio
            Vec3 lift = n.scale(0.04D + 0.02D * m);
            for (int i = 0; i < 6; i++) {
                Vec3 a = across.scale(open * 0.11D * s * Math.sin(i * Math.PI / 6) * wide[m]), b = across.scale(open * 0.11D * s * Math.sin((i + 1) * Math.PI / 6) * wide[m]);
                add(quads, p[i].add(lift).add(a), p[i + 1].add(lift).add(b), p[i + 1].add(lift).subtract(b), p[i].add(lift).subtract(a), tone[m], cam);
            }
        }
        for (int i = 1; i < 6; i++) {
            Vec3 lift = n.scale(0.05D), d = across.scale(r.nextBoolean() ? 1 : -1).add(along.scale(r.nextDouble() * 1.2D - 0.6D)).normalize();
            Vec3 mid = p[i].add(d.scale((0.12D + 0.08D * r.nextDouble()) * s));
            Vec3 end = mid.add(d.add(along.scale(r.nextDouble() * 1.6D - 0.8D)).normalize().scale((0.08D + 0.10D * r.nextDouble()) * s));
            ribbon(quads, p[i].add(lift), mid.add(lift), 0.03F, argb((int) (230 * alpha), WHITE), cam);
            ribbon(quads, mid.add(lift), end.add(lift), 0.015F, argb((int) (210 * alpha), CYAN), cam);
        }
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return a.add(b.subtract(a).scale(k));
    }

    /** O Foco num alvo rachado: a rachadura estoura em cacos, com dois anéis. */
    static void burst(List<ClientSpatialFx.Quad> quads, Vec3 c, double s, float k, float age, long seed, Vec3 cam) {
        Vec3 n = cam.subtract(c).normalize(), at = c.add(n.scale(0.5D * s));
        shards(quads, at, age, 1.0F - k, 26, 0.5D * s, 0.07F * (float) s, seed, cam);
        ring(quads, at, n, (0.3D + age * 0.09D) * s, 0.05F, argb((int) (230 * (1.0F - k)), WHITE), cam);
        ring(quads, at, n, (0.2D + age * 0.06D) * s, 0.04F, argb((int) (230 * (1.0F - k)), PURPLE), cam);
    }

    private static void shards(List<ClientSpatialFx.Quad> quads, Vec3 c, float age, float fade, int n, double spread, float half, long seed, Vec3 cam) {
        Random r = new Random(seed);
        for (int i = 0; i < n; i++) {
            Vec3 d = new Vec3(r.nextGaussian(), 0.3D + 0.8D * r.nextGaussian(), r.nextGaussian()).normalize();
            Vec3 p = c.add(d.scale(spread * 0.4D + age * 0.1D * (0.5D + 0.8D * r.nextDouble()))).add(0, -0.004D * age * age, 0);
            cube(quads, p, half * (0.5F + 0.8F * r.nextFloat()), age * 0.3F + i, age * 0.2F + i, argb((int) (150 * fade), GLASS), argb((int) (230 * fade), WHITE), cam);
        }
    }

    // ---------------------------------------------------------------- a caixa que engole

    /**
     * O cubo e o poliedro depois do clarão: linhas ciano fatiam a caixa em cubinhos, eles se soltam e são sugados em
     * espiral para um buraco (no meio do cubo; no poliedro, embaixo da mira, perto da mão, e os da ponta vão primeiro), que fecha num
     * ponto de luz. {@code v} são os oito cantos (bit 0 = lado, bit 1 = cima, bit 2 = comprimento).
     */
    static void swallow(List<ClientSpatialFx.Quad> quads, Vec3[] v, boolean isCube, float t, long seed, Vec3 cam) {
        Vec3 x = v[1].subtract(v[0]), y = v[2].subtract(v[0]), z = v[4].subtract(v[0]), axis = isCube ? y.normalize() : z.normalize();
        int nx = (int) Math.max(1, Math.round(x.length())), ny = (int) Math.max(1, Math.round(y.length())), nz = (int) Math.max(1, Math.round(z.length()));
        Vec3 hole = isCube ? v[0].add(v[7]).scale(0.5D) : v[0].add(x.scale(0.5D)).add(y.scale(0.22D)).add(axis.scale(1.6D));
        double big = isCube ? x.length() / 5.0D : 0.35D * Math.min(x.length(), y.length()) / 3.0D;
        float lines = CubeTimeline.slices(t) * (1.0F - clamp((t - 9.0F) / 4.0F));
        if (lines > 0.0F) {
            float drawn = CubeTimeline.slices(t);
            int tone = argb((int) (210 * lines), CYAN);
            for (int side = 0; side < 2; side++) {                          // nas faces do lado e de cima e de baixo
                for (int i = 1; i < nz; i++) {
                    Vec3 a = v[0].add(z.scale(i / (double) nz));
                    ribbon(quads, a.add(x.scale(side)), a.add(x.scale(side)).add(y.scale(drawn)), 0.025F, tone, cam);
                    ribbon(quads, a.add(y.scale(side)), a.add(y.scale(side)).add(x.scale(drawn)), 0.025F, tone, cam);
                }
                for (int i = 1; i < ny; i++) {
                    Vec3 a = v[0].add(y.scale(i / (double) ny)).add(x.scale(side));
                    ribbon(quads, a, a.add(z.scale(drawn)), 0.025F, tone, cam);
                }
                for (int i = 1; i < nx; i++) {
                    Vec3 a = v[0].add(x.scale(i / (double) nx)).add(y.scale(side));
                    ribbon(quads, a, a.add(z.scale(drawn)), 0.025F, tone, cam);
                }
            }
        }
        if (t > CubeTimeline.SLICED - 2 && t < CubeTimeline.HOLE_END) {
            Random r = new Random(seed);
            float in = clamp((t - CubeTimeline.SLICED + 2) / 2.0F);
            Vec3[] b = basis(axis);
            int[] colors = { GLASS, CYAN, PURPLE };
            boolean huge = nx * ny * nz > 200;                             // caixas ampliadas: só a casca, para não pesar
            for (int i = 0; i < nx; i++) {
                for (int j = 0; j < ny; j++) {
                    for (int l = 0; l < nz; l++) {
                        float luck = r.nextFloat();
                        boolean shell = i == 0 || j == 0 || i == nx - 1 || j == ny - 1 || isCube && (l == 0 || l == nz - 1);
                        if (!shell && (huge || luck > 0.35F)) continue;
                        float k = CubeTimeline.pull(t, isCube ? luck : 0.8F * (1.0F - l / (float) nz) + 0.2F * luck);
                        if (k >= 1.0F) continue;
                        Vec3 at = v[0].add(x.scale((i + 0.5D) / nx)).add(y.scale((j + 0.5D) / ny)).add(z.scale((l + 0.5D) / nz)).subtract(hole);
                        double h = at.dot(axis) * (1.0D - k), a = at.dot(b[0]) * (1.0D - k), c = at.dot(b[1]) * (1.0D - k), spin = k * 2.6D;
                        Vec3 p = hole.add(axis.scale(h)).add(b[0].scale(a * Math.cos(spin) - c * Math.sin(spin))).add(b[1].scale(a * Math.sin(spin) + c * Math.cos(spin)));
                        int rgb = colors[(int) (luck * 30) % 3];
                        float clear = in * clamp(((float) p.distanceTo(cam) - 2.5F) / 5.0F);       // não tapa a visão de quem lança
                        if (clear <= 0.02F) continue;
                        cube(quads, p, 0.4F * (1.0F - 0.8F * k), (float) spin * 1.5F + k * luck * 2.0F, k * 2.0F * luck, argb((int) (70 * clear), rgb),
                                argb((int) (130 * clear), k > 0.3F ? WHITE : rgb), cam);
                    }
                }
            }
        }
        float open = CubeTimeline.hole(t);
        if (open > 0.0F) {
            disc(quads, hole, (float) (1.28D * big * open), argb(230, WHITE), cam, 0.0D);
            disc(quads, hole, (float) (1.2D * big * open), argb(255, PURPLE), cam, 0.04D);
            disc(quads, hole, (float) (big * open), argb(255, VOID), cam, 0.08D);
            for (int i = 0; i < 3; i++) {                                   // anéis fechando sobre ele
                float q = (t * 0.09F + i / 3.0F) % 1.0F;
                ring(quads, hole, axis.add(b(i)), (2.6D * (1.0F - q) + 0.9D) * big, 0.045F, argb((int) (210 * q * open), CYAN), cam);
            }
        }
        float spark = CubeTimeline.spark(t);
        if (spark > 0.0F) {
            for (Vec3 d : new Vec3[] { x.normalize(), y.normalize(), z.normalize() })
                ribbon(quads, hole.subtract(d.scale(2.6D * big * spark)), hole.add(d.scale(2.6D * big * spark)), 0.1F * spark, argb((int) (255 * spark), WHITE), cam);
            shards(quads, hole, t - CubeTimeline.HOLE_END, spark, 18, 0.6D * big, 0.1F * (float) Math.max(0.5D, big), seed, cam);
        }
    }

    private static Vec3 b(int i) {
        return new Vec3(0.25D, 0.1D * i, 0.15D * i);
    }

    // ---------------------------------------------------------------- barreira

    /** O último golpe que a barreira segurou: de onde veio, quando foi e quando ela se refaz. */
    record Hit(Vec3 dir, float born, int ticks) {
    }

    /**
     * A barreira: uma casca de placas de seis lados em volta do mago, girando devagar. As placas do lado golpeado se partem e só
     * voltam, acesas, quando ela pode segurar outro golpe; no golpe, trincas correm pela casca.
     */
    static void barrier(List<ClientSpatialFx.Quad> quads, Vec3 c, float r, float age, float born, Hit hit, float t, Vec3 cam) {
        float on = clamp(age / 6.0F);
        float since = hit == null ? 1.0E6F : t - hit.born, left = hit == null ? -1.0E6F : hit.ticks - since;
        boolean open = left > 0.0F;                                         // ainda não se refez
        for (int la = -3; la <= 4; la++) {
            double lat = la * Math.PI / 9.0D;
            int ring = Math.max(1, (int) Math.round(13 * Math.cos(lat)));
            for (int i = 0; i < ring; i++) {
                Vec3 n = plate(la, lat, i, ring, age);
                double half = 0.6D * on * r / 3.0D;
                float hurt = 0.0F;
                if (hit != null && left > -12.0F) hurt = clamp(((float) plate(la, lat, i, ring, hit.born - born).dot(hit.dir) - 0.62F) / 0.33F);
                Vec3[] b = basis(n);
                Vec3 at = c.add(n.scale(r * on));
                if (open && hurt > 0.45F) {                                 // esta se partiu: um caco cai para dentro e some
                    float k = clamp(since / 14.0F);
                    if (k < 1.0F) {
                        Vec3 p = at.subtract(n.scale(0.25D + 0.5D * k)).add(0, -0.8D * k * k, 0);
                        add(quads, p.add(b[0].scale(half * 0.5D)), p.add(b[1].scale(half * 0.5D)), p.subtract(b[0].scale(half * 0.5D)), p, argb((int) (170 * (1.0F - k)), PURPLE), cam);
                    }
                    continue;
                }
                float lit = hurt > 0.0F ? open ? hurt * clamp(1.0F - since / 20.0F) : hurt * clamp(1.0F + left / 12.0F) : 0.0F;
                float shimmer = 0.7F + 0.3F * (float) Math.sin(age * 0.12D + i * 1.7D + la);
                Vec3[] v = new Vec3[6];
                for (int q = 0; q < 6; q++) v[q] = at.add(b[0].scale(Math.cos(q * Math.PI / 3) * half)).add(b[1].scale(Math.sin(q * Math.PI / 3) * half));
                int face = argb((int) ((22 + 60 * lit) * on), GLASS);
                add(quads, v[0], v[1], v[2], v[3], face, cam);
                add(quads, v[3], v[4], v[5], v[0], face, cam);
                int edge = argb((int) (Math.min(1.0F, 0.42F * shimmer + 0.6F * lit) * 255 * on), lit > 0.3F ? WHITE : CYAN);
                for (int q = 0; q < 6; q++) ribbon(quads, v[q], v[(q + 1) % 6], 0.025F + 0.035F * lit, edge, cam);
            }
        }
        if (since < 20.0F) {
            float fade = 1.0F - since / 20.0F;
            Vec3[] b = basis(hit.dir);
            Random rnd = new Random((long) (hit.born * 31L));
            for (int i = 0; i < 11; i++) {
                double a = 2 * Math.PI * i / 11 + rnd.nextDouble() * 0.4D - 0.2D;
                Vec3 prev = c.add(hit.dir.scale(r * 1.01D));
                for (int j = 1; j < 4; j++) {
                    a += rnd.nextDouble() * 0.7D - 0.35D;
                    double w = j * 0.21D * clamp(since / 3.0F);
                    Vec3 next = c.add(hit.dir.add(b[0].scale(Math.cos(a) * w)).add(b[1].scale(Math.sin(a) * w)).normalize().scale(r * 1.01D));
                    ribbon(quads, prev, next, 0.16F / j, argb((int) (110 * fade), PURPLE), cam);
                    ribbon(quads, prev, next, 0.07F / j, argb((int) (240 * fade), WHITE), cam);
                    prev = next;
                }
            }
            shards(quads, c.add(hit.dir.scale(r)), since, fade, 12, 0.4D, 0.07F, (long) hit.born, cam);
        }
    }

    private static Vec3 plate(int la, double lat, int i, int ring, float age) {
        double lon = 2 * Math.PI * (i + (la & 1) * 0.5D) / ring + age * 0.004D;
        return new Vec3(Math.cos(lat) * Math.cos(lon), Math.sin(lat), Math.cos(lat) * Math.sin(lon));
    }

    // ---------------------------------------------------------------- prender e esmagar

    /** A cela esmagada: cada parede vira quatro cacos grandes que voam para fora, com o corte do espaço no meio. */
    static void crush(List<ClientSpatialFx.Quad> quads, Vec3[] v, int[][] walls, float age, float k, long seed, Vec3 cam) {
        Vec3 c = v[0].add(v[7]).scale(0.5D);
        Random r = new Random(seed);
        float fade = 1.0F - k;
        for (int[] w : walls) {
            Vec3 center = v[w[0]].add(v[w[2]]).scale(0.5D), out = center.subtract(c).normalize();
            Vec3 mid = center.add(v[w[1]].subtract(v[w[0]]).scale(r.nextDouble() * 0.4D - 0.2D)).add(v[w[3]].subtract(v[w[0]]).scale(r.nextDouble() * 0.4D - 0.2D));
            for (int i = 0; i < 4; i++) {
                Vec3 a = v[w[i]], b = v[w[(i + 1) % 4]], m = a.add(b).add(mid).scale(1.0D / 3.0D);
                Vec3 move = out.scale(age * 0.13D * (0.7D + 0.6D * r.nextDouble())).add(m.subtract(center).scale(age * 0.07D)).add(0, -0.006D * age * age, 0);
                Vec3 p = lerp(m, a, 0.86D).add(move), q = lerp(m, b, 0.86D).add(move), s = lerp(m, mid, 0.86D).add(move);
                add(quads, p, q, s, s, argb((int) (110 * fade), GLASS), cam);
                int edge = argb((int) (250 * fade), WHITE);
                ribbon(quads, p, q, 0.035F, edge, cam);
                ribbon(quads, q, s, 0.035F, edge, cam);
                ribbon(quads, s, p, 0.035F, edge, cam);
            }
        }
        double h = v[7].y - v[0].y;
        gash(quads, c, Math.abs(h) / 1.5D, Math.abs(v[7].x - v[0].x) * 0.5D, 1.6F * fade, (float) Math.sqrt(fade), 1.6F, seed, cam);
        ring(quads, c, new Vec3(0, 1, 0), (0.6D + age * 0.05D) * Math.abs(h), 0.06F, argb((int) (230 * fade), PURPLE), cam);
    }
}
