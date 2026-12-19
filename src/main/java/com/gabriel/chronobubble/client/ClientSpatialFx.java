package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lado do cliente da Magia Espacial: os Fragmentos de Espaço de cada mago (HUD e os cubinhos de vidro girando em volta
 * dele) e os efeitos dos cortes. Tudo desenhado por geometria (quads), sem partículas.
 */
final class ClientSpatialFx {
    static final int CYAN = 0x7FE8FF, WHITE = 0xF0FCFF, GLASS = 0xBEECFF, PURPLE = 0x9650E6, VOID = 0x180A28;
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/white.png"));
    private static final Map<Integer, int[]> FRAGMENTS = new HashMap<>();
    /** Raio, altura (fração da altura do corpo), tamanho e velocidade da órbita dos fragmentos. */
    private static final double ORBIT_R = 0.9D, ORBIT_H = 0.6D;
    private static final float FRAG_SIZE = 0.12F, ORBIT_SPEED = 0.06F;

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, double dist) {
    }

    private ClientSpatialFx() {
    }

    static void setFragments(int entity, int count, int max) {
        if (count <= 0) FRAGMENTS.remove(entity);
        else FRAGMENTS.put(entity, new int[] { count, max });
    }

    static int fragmentsOf(int entity) {
        int[] f = FRAGMENTS.get(entity);
        return f == null ? 0 : f[0];
    }

    /** O máximo que o servidor avisou (0 se ainda não avisou). */
    static int maxOf(int entity) {
        int[] f = FRAGMENTS.get(entity);
        return f == null ? 0 : f[1];
    }

    static void clear() {
        FRAGMENTS.clear();
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        if (FRAGMENTS.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        float t = now + partial;
        List<Quad> quads = new ArrayList<>();
        for (Map.Entry<Integer, int[]> e : FRAGMENTS.entrySet()) {
            Entity owner = level.getEntity(e.getKey());
            if (owner == null) continue;
            fragments(quads, owner.getPosition(partial), owner.getBbHeight(), e.getValue()[0], t, cam);
        }
        flush(stack, out, cam, quads);
    }

    /** Os fragmentos: cubinhos de vidro girando em volta do peito, cada um tombando no próprio eixo. */
    private static void fragments(List<Quad> quads, Vec3 feet, float height, int count, float t, Vec3 cam) {
        for (int i = 0; i < count; i++) {
            double a = t * ORBIT_SPEED + i * (Math.PI * 2 / count);
            double bob = Math.sin(t * 0.08D + i * 1.7D) * 0.08D;
            Vec3 c = feet.add(Math.cos(a) * ORBIT_R, height * ORBIT_H + bob, Math.sin(a) * ORBIT_R);
            float spin = t * 0.09F + i;
            cube(quads, c, FRAG_SIZE, spin, spin * 0.7F, argb(150, GLASS), argb(220, WHITE), cam);
        }
    }

    /**
     * Cubo girado ({@code yaw} no eixo Y, {@code pitch} no X): faces de vidro translúcidas e uma moldura mais clara
     * (as faces de cima ficam um pouco mais claras para parecer vidro).
     */
    static void cube(List<Quad> quads, Vec3 c, float half, float yaw, float pitch, int face, int edge, Vec3 cam) {
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -half : half, y = (i & 2) == 0 ? -half : half, z = (i & 4) == 0 ? -half : half;
            double cy = Math.cos(pitch), sy = Math.sin(pitch);
            double y1 = y * cy - z * sy, z1 = y * sy + z * cy;
            double cx = Math.cos(yaw), sx = Math.sin(yaw);
            v[i] = c.add(x * cx + z1 * sx, y1, -x * sx + z1 * cx);
        }
        int[][] faces = { { 0, 1, 3, 2 }, { 4, 6, 7, 5 }, { 0, 4, 5, 1 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 5, 7, 3 } };
        for (int[] f : faces) add(quads, v[f[0]], v[f[1]], v[f[2]], v[f[3]], face, cam);
        // moldura: um quad fino em cada aresta de cima e de baixo (o brilho do vidro)
        int[][] edges = { { 0, 1 }, { 1, 3 }, { 3, 2 }, { 2, 0 }, { 4, 5 }, { 5, 7 }, { 7, 6 }, { 6, 4 } };
        for (int[] e : edges) ribbon(quads, v[e[0]], v[e[1]], half * 0.25F, edge, cam);
    }

    static void ribbon(List<Quad> quads, Vec3 a, Vec3 b, float width, int argb, Vec3 cam) {
        if ((argb >>> 24) < 3) return;
        Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5D).subtract(cam));
        if (side.lengthSqr() < 1.0E-9D) return;
        side = side.normalize().scale(width * 0.5D);
        add(quads, a.add(side), b.add(side), b.subtract(side), a.subtract(side), argb, cam);
    }

    static void add(List<Quad> quads, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, Vec3 cam) {
        double dist = a.add(b).add(c).add(d).scale(0.25D).distanceToSqr(cam);
        quads.add(new Quad(a, b, c, d, argb, dist));
        quads.add(new Quad(d, c, b, a, argb, dist));
    }

    static void flush(PoseStack stack, SubmitNodeCollector out, Vec3 cam, List<Quad> quads) {
        if (quads.isEmpty()) return;
        quads.sort((a, b) -> Double.compare(b.dist, a.dist));
        AfterWater.submit(out, stack, TYPE, (pose, buf) -> {
            for (Quad q : quads) {
                v(buf, pose, q.a.subtract(cam), q.argb);
                v(buf, pose, q.b.subtract(cam), q.argb);
                v(buf, pose, q.c.subtract(cam), q.argb);
                v(buf, pose, q.d.subtract(cam), q.argb);
            }
        });
    }

    static int argb(int a, int rgb) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }

    private static void v(VertexConsumer buf, PoseStack.Pose pose, Vec3 p, int argb) {
        buf.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
