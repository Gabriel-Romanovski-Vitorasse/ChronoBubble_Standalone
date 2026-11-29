package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.BubbleFx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Cliente: no fim do congelamento a bolha se parte em cacos curvos que voam para fora girando, caem e somem. */
public final class ClientShatter {
    private static final int ROWS = 6, COLS = 10;
    private static final float GAP = 0.08F;

    private record Burst(double x, double y, double z, float radius, long start, int seed) {
    }

    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final Map<Integer, Long> RECENT = new HashMap<>();

    private ClientShatter() {
    }

    static void burst(Entity e) {
        long now = e.level().getGameTime();
        Long last = RECENT.get(e.getId());
        if (last != null && now - last < 5) return;
        RECENT.put(e.getId(), now);
        float r = BubbleRenderer.radius(e.getBbWidth(), e.getBbHeight());
        double cy = e.getY() + e.getBbHeight() * 0.5D;
        BURSTS.add(new Burst(e.getX(), cy, e.getZ(), r, now, e.getId() * 31 + (int) now));
        for (int i = 0; i < 16; i++) {
            double ang = Math.PI * 2.0D * i / 16.0D;
            e.level().addParticle(ParticleTypes.END_ROD, e.getX() + Math.cos(ang) * r * 0.8D, cy + (i % 3 - 1) * r * 0.4D,
                    e.getZ() + Math.sin(ang) * r * 0.8D, Math.cos(ang) * 0.08D, 0.02D, Math.sin(ang) * 0.08D);
        }
    }

    /** Bolha que se parte num ponto qualquer (a bolha-fantasma do Time Hop). */
    static void burstAt(double x, double y, double z, float radius, long now) {
        BURSTS.add(new Burst(x, y, z, radius, now, (int) (x * 31 + z * 17 + now)));
    }

    static boolean recentlyShattered(Entity e) {
        Long t = RECENT.get(e.getId());
        return t != null && e.level().getGameTime() - t < 20;
    }

    static void clear() {
        BURSTS.clear();
        RECENT.clear();
    }

    /** Envia os cacos de todas as quebras em andamento. */
    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long gameTime, float partial) {
        RECENT.values().removeIf(t -> gameTime - t > 40);
        for (Iterator<Burst> it = BURSTS.iterator(); it.hasNext(); ) {
            Burst burst = it.next();
            float ticks = gameTime + partial - burst.start();
            if (ticks >= BubbleFx.SHATTER_TICKS) { it.remove(); continue; }
            stack.pushPose();
            stack.translate(burst.x() - cam.x, burst.y() - cam.y, burst.z() - cam.z);
            submitShards(stack, out, burst, ticks);
            stack.popPose();
        }
    }

    private static void submitShards(PoseStack stack, SubmitNodeCollector out, Burst burst, float ticks) {
        float r = burst.radius();
        float alpha = 0.8F * BubbleFx.shardAlpha(ticks / BubbleFx.SHATTER_TICKS);
        float glow = Math.max(0.0F, 1.0F - ticks / 3.0F);
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                int id = row * COLS + col;
                float n1 = BubbleRenderer.signedNoise(burst.seed() + id, 1);
                float n2 = BubbleRenderer.signedNoise(burst.seed() + id, 2);
                float n3 = BubbleRenderer.signedNoise(burst.seed() + id, 3);
                double latStep = Math.PI / ROWS, lonStep = 2.0D * Math.PI / COLS;
                double lat0 = -Math.PI / 2.0D + row * latStep, lat1 = lat0 + latStep;
                double lon0 = col * lonStep + (row % 2) * lonStep * 0.5D + n1 * lonStep * 0.15D, lon1 = lon0 + lonStep;
                lat0 += latStep * (GAP + 0.10F * Math.abs(n2));
                lat1 -= latStep * (GAP + 0.10F * Math.abs(n3));
                lon0 += lonStep * (GAP + 0.12F * Math.abs(n3));
                lon1 -= lonStep * (GAP + 0.12F * Math.abs(n1));
                double latM = (lat0 + lat1) * 0.5D, lonM = (lon0 + lon1) * 0.5D;
                float dx = (float) (Math.cos(latM) * Math.cos(lonM)), dy = (float) Math.sin(latM), dz = (float) (Math.cos(latM) * Math.sin(lonM));
                float outDist = BubbleFx.shardTravel(ticks, 0.10F + 0.05F * n2) * r;
                stack.pushPose();
                stack.translate(dx * (r + outDist), dy * (r + outDist) - BubbleFx.shardDrop(ticks), dz * (r + outDist));
                Vector3f axis = new Vector3f(n1, n2, n3);
                if (axis.lengthSquared() < 1.0E-4F) axis.set(0.0F, 1.0F, 0.0F);
                axis.normalize();
                stack.rotate(Axis.of(axis).rotationDegrees(ticks * (12.0F + 10.0F * n3)));
                final double a0 = lat0, a1 = lat1, o0 = lon0, o1 = lon1;
                out.submitCustomGeometry(stack, BubbleRenderer.SPHERE_TYPE,
                        (pose, b) -> drawPatch(pose, b, r, a0, a1, o0, o1, dx, dy, dz, alpha, glow));
                stack.popPose();
            }
        }
    }

    /** Um caco: trapézio torto recortado da esfera, centrado na origem. */
    private static void drawPatch(PoseStack.Pose pose, VertexConsumer b, float r, double lat0, double lat1, double lon0, double lon1,
                                  float cx, float cy, float cz, float alpha, float glow) {
        double latM = (lat0 + lat1) * 0.5D, lonM = (lon0 + lon1) * 0.5D, half = (lon1 - lon0) * 0.5D;
        double topHalf = half * 0.55D, skew = half * 0.25D;
        corner(pose, b, r, lat0, lon0, cx, cy, cz, alpha, glow);
        corner(pose, b, r, lat0, lon1, cx, cy, cz, alpha, glow);
        corner(pose, b, r, latM, lon1 - half * 0.1D, cx, cy, cz, alpha, glow);
        corner(pose, b, r, latM, lon0 + half * 0.1D, cx, cy, cz, alpha, glow);
        corner(pose, b, r, latM, lon0 + half * 0.1D, cx, cy, cz, alpha, glow);
        corner(pose, b, r, latM, lon1 - half * 0.1D, cx, cy, cz, alpha, glow);
        corner(pose, b, r, lat1, lonM + topHalf + skew, cx, cy, cz, alpha, glow);
        corner(pose, b, r, lat1, lonM - topHalf + skew, cx, cy, cz, alpha, glow);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer b, float r, double lat, double lon,
                               float cx, float cy, float cz, float alpha, float glow) {
        float nx = (float) (Math.cos(lat) * Math.cos(lon)), ny = (float) Math.sin(lat), nz = (float) (Math.cos(lat) * Math.sin(lon));
        BubbleRenderer.fresnelVertex(pose, b, r * (nx - cx), r * (ny - cy), r * (nz - cz), nx, ny, nz, 0.0F, 0.0F, alpha, glow);
    }
}
