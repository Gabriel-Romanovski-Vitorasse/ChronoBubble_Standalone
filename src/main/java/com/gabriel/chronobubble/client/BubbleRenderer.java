package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.BubbleFx;
import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.Config;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.List;

/**
 * A bolha do Chrono Stasis: esfera translúcida com fresnel (borda azul, centro quase transparente, brilho suave) e
 * uma faixa de numerais romanos inclinada, girando devagar. Mesmo desenho do ChronoBubble 1.16.5, com a entrada
 * animada, as ondas dos golpes e os cacos da quebra.
 */
public final class BubbleRenderer {
    private static final float SPHERE_ALPHA = 0.80F;
    private static final float CENTER_ALPHA = 0.10F;
    private static final float RIM_POWER = 1.8F;
    private static final float RING_ALPHA = 0.90F;
    private static final float RING_TILT_TOWARD = 22.0F;
    private static final float RING_TILT_SIDE = 12.0F;
    private static final float TOWARD_VARIATION = 14.0F;
    private static final float SIDE_VARIATION = 28.0F;
    private static final float RING_SPEED = 0.8F;
    public static final float MOB_BAND = 0.18F;
    private static final float RING_TEX_ASPECT = 16.0F;
    private static final int LAT_SEGMENTS = 18;
    private static final int LON_SEGMENTS = 32;
    private static final int RING_SEGMENTS = 64;
    static final int FULL_BRIGHT = 15728880;

    private static final float[] CENTER_RGB = { 0.84F, 0.93F, 1.00F };
    private static final float[] EDGE_RGB = { 0.30F, 0.60F, 1.00F };
    private static final float[] GOLD_CENTER_RGB = { 1.00F, 0.95F, 0.80F };
    private static final float[] GOLD_EDGE_RGB = { 1.00F, 0.72F, 0.18F };
    private static final Vector3f HIGHLIGHT_DIR = new Vector3f(-0.45F, 0.65F, 0.6F).normalize();

    static final Identifier SPHERE_TEX = ChronoBubble.id("textures/effect/sphere.png");
    static final Identifier RING_TEX = ChronoBubble.id("textures/effect/ring.png");
    // Transl\u00facido SEM gravar profundidade: com o entityTranslucent, a bolha "apagava" a \u00e1gua (e outros
    // transl\u00facidos desenhados depois) que ficasse atr\u00e1s dela, e dava para ver atrav\u00e9s da \u00e1gua.
    static final RenderType SPHERE_TYPE = RenderTypes.entityTranslucentEmissive(SPHERE_TEX);
    static final RenderType RING_TYPE = RenderTypes.entityTranslucentEmissive(RING_TEX);

    private BubbleRenderer() {
    }

    /** Raio da bolha em volta de uma entidade com essas medidas. */
    public static float radius(float width, float height) {
        return Math.max(height * 0.62F, width * 0.9F) * Config.f(Config.SPHERE_SCALE);
    }

    /**
     * Envia a bolha centrada na origem da pilha.
     *
     * @param camYaw   rotação horizontal da câmera (a faixa se vira para quem olha)
     * @param entry    0..1 da entrada animada (1 = acabou)
     * @param ripples  ondas ativas ({dx, dy, dz, tick de início}) ou null
     * @param worldNow tick do mundo com a fração, para a idade das ondas
     */
    public static void submit(PoseStack stack, SubmitNodeCollector out, float radius, float fade, float time, float bandRatio,
                              int seed, float camYaw, float entry, List<float[]> ripples, float worldNow) {
        submit(stack, out, radius, fade, time, bandRatio, seed, camYaw, entry, ripples, worldNow, false);
    }

    /** Igual ao de cima; {@code gold} pinta a bolha de dourado (a cúpula da Chrono Anastasis). */
    public static void submit(PoseStack stack, SubmitNodeCollector out, float radius, float fade, float time, float bandRatio,
                              int seed, float camYaw, float entry, List<float[]> ripples, float worldNow, boolean gold) {
        float toward = RING_TILT_TOWARD + TOWARD_VARIATION * signedNoise(seed, 1);
        float side = RING_TILT_SIDE + SIDE_VARIATION * signedNoise(seed, 2);
        float dirSign = signedNoise(seed, 3) < 0.0F ? -1.0F : 1.0F;
        float spin = dirSign * (time * RING_SPEED + BubbleFx.entrySpin(entry)) + 360.0F * signedNoise(seed, 4);
        float flash = BubbleFx.entryFlash(entry);
        float ringGrow = 1.0F + 0.5F * (1.0F - BubbleFx.easeOutBack(entry));
        final List<float[]> rip = ripples == null ? null : List.copyOf(ripples);

        AfterWater.submit(out, stack, SPHERE_TYPE, (pose, b) -> drawSphere(pose, b, radius, SPHERE_ALPHA * fade, flash, rip, worldNow, gold));

        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(180.0F - camYaw));
        stack.pushPose();
        stack.rotate(Axis.XP.rotationDegrees(toward));
        stack.rotate(Axis.ZP.rotationDegrees(side));
        stack.rotate(Axis.YP.rotationDegrees(spin));
        float r1 = radius * 1.04F * ringGrow, h1 = radius * bandRatio, a1 = RING_ALPHA * fade;
        AfterWater.submit(out, stack, RING_TYPE, (pose, b) -> drawRing(pose, b, r1, h1, a1, gold));
        stack.popPose();
        if (Config.SECOND_RING.get()) {
            stack.pushPose();
            stack.rotate(Axis.XP.rotationDegrees(-toward));
            stack.rotate(Axis.ZP.rotationDegrees(side - 65.0F));
            stack.rotate(Axis.YP.rotationDegrees(-spin * 0.6F));
            float r2 = radius * 1.08F * ringGrow, h2 = radius * bandRatio * 0.75F, a2 = RING_ALPHA * 0.8F * fade;
            AfterWater.submit(out, stack, RING_TYPE, (pose, b) -> drawRing(pose, b, r2, h2, a2, gold));
            stack.popPose();
        }
        stack.popPose();
    }

    /** Número "aleatório" em [-1, 1], sempre o mesmo para o mesmo (seed, canal). */
    static float signedNoise(int seed, int channel) {
        int h = seed * 0x9E3779B1 + channel * 0x85EBCA77;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h & 0xFFFFFF) / (float) 0x7FFFFF - 1.0F;
    }

    /** 1 = superfície de frente para quem olha, 0 = de lado. A câmera fica na origem do espaço da pose. */
    static float facing(PoseStack.Pose pose, float x, float y, float z, float nx, float ny, float nz) {
        Vector4f p = new Vector4f(x, y, z, 1.0F).mul(pose.pose());
        Vector3f n = new Vector3f(nx, ny, nz).mul(pose.normal()).normalize();
        float dist = (float) Math.sqrt(p.x * p.x + p.y * p.y + p.z * p.z);
        if (dist < 1.0E-4F) return 1.0F;
        return Math.min(1.0F, Math.abs(n.x * p.x + n.y * p.y + n.z * p.z) / dist);
    }

    static void drawSphere(PoseStack.Pose pose, VertexConsumer b, float r, float alphaF, float flash, List<float[]> ripples, float worldNow,
                           boolean gold) {
        for (int i = 0; i < LAT_SEGMENTS; i++) {
            double lat0 = Math.PI * (-0.5 + (double) i / LAT_SEGMENTS);
            double lat1 = Math.PI * (-0.5 + (double) (i + 1) / LAT_SEGMENTS);
            float y0 = (float) Math.sin(lat0), c0 = (float) Math.cos(lat0);
            float y1 = (float) Math.sin(lat1), c1 = (float) Math.cos(lat1);
            float v0 = 1.0F - (float) i / LAT_SEGMENTS, v1 = 1.0F - (float) (i + 1) / LAT_SEGMENTS;
            for (int j = 0; j < LON_SEGMENTS; j++) {
                double lon0 = 2 * Math.PI * j / LON_SEGMENTS, lon1 = 2 * Math.PI * (j + 1) / LON_SEGMENTS;
                float x00 = (float) Math.cos(lon0), z00 = (float) Math.sin(lon0);
                float x01 = (float) Math.cos(lon1), z01 = (float) Math.sin(lon1);
                float u0 = (float) j / LON_SEGMENTS, u1 = (float) (j + 1) / LON_SEGMENTS;
                bubbleVertex(pose, b, r, x00 * c0, y0, z00 * c0, u0, v0, alphaF, flash, ripples, worldNow, gold);
                bubbleVertex(pose, b, r, x01 * c0, y0, z01 * c0, u1, v0, alphaF, flash, ripples, worldNow, gold);
                bubbleVertex(pose, b, r, x01 * c1, y1, z01 * c1, u1, v1, alphaF, flash, ripples, worldNow, gold);
                bubbleVertex(pose, b, r, x00 * c1, y1, z00 * c1, u0, v1, alphaF, flash, ripples, worldNow, gold);
            }
        }
    }

    private static void bubbleVertex(PoseStack.Pose pose, VertexConsumer b, float r, float nx, float ny, float nz, float u, float v,
                                     float alphaF, float flash, List<float[]> ripples, float worldNow, boolean gold) {
        float wave = 0.0F;
        if (ripples != null) {
            for (float[] rp : ripples) {
                wave += BubbleFx.ripple(nx * rp[0] + ny * rp[1] + nz * rp[2], (worldNow - rp[3]) / BubbleFx.RIPPLE_TICKS);
            }
            wave = Math.min(1.5F, wave);
        }
        float rr = r * (1.0F + 0.08F * wave);
        fresnelVertex(pose, b, rr * nx, rr * ny, rr * nz, nx, ny, nz, u, v, alphaF, Math.max(flash, wave), gold);
    }

    /** Vértice com a cor e a opacidade do fresnel; {@code glow} 0..1 puxa para um branco-azulado e acende. */
    static void fresnelVertex(PoseStack.Pose pose, VertexConsumer b, float x, float y, float z, float nx, float ny, float nz,
                              float u, float v, float alphaF, float glow) {
        fresnelVertex(pose, b, x, y, z, nx, ny, nz, u, v, alphaF, glow, false);
    }

    static void fresnelVertex(PoseStack.Pose pose, VertexConsumer b, float x, float y, float z, float nx, float ny, float nz,
                              float u, float v, float alphaF, float glow, boolean gold) {
        float[] center = gold ? GOLD_CENTER_RGB : CENTER_RGB, edge = gold ? GOLD_EDGE_RGB : EDGE_RGB;
        float rim = (float) Math.pow(1.0F - facing(pose, x, y, z, nx, ny, nz), RIM_POWER);
        Vector3f n = new Vector3f(nx, ny, nz).mul(pose.normal()).normalize();
        float spec = (float) Math.pow(Math.max(0.0F, n.dot(HIGHLIGHT_DIR)), 24.0F) * 0.7F;
        float red = lerp(center[0], edge[0], rim) + spec;
        float green = lerp(center[1], edge[1], rim) + spec;
        float blue = lerp(center[2], edge[2], rim) + spec;
        float alpha = alphaF * (CENTER_ALPHA + (1.0F - CENTER_ALPHA) * rim) + spec * alphaF;
        if (glow > 0.0F) {
            float g = Math.min(1.0F, glow);
            red = lerp(red, gold ? 1.00F : 0.80F, g);
            green = lerp(green, gold ? 0.95F : 0.97F, g);
            blue = lerp(blue, gold ? 0.75F : 1.00F, g);
            alpha = Math.min(1.0F, alpha + g * 1.1F * alphaF);
        }
        b.addVertex(pose, x, y, z)
                .setColor(byteOf(red), byteOf(green), byteOf(blue), byteOf(alpha))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }

    /** Faixa de numerais: um cilindro baixo com a textura repetida sem esticar. */
    static void drawRing(PoseStack.Pose pose, VertexConsumer b, float radius, float height, float alphaF, boolean gold) {
        int alpha = byteOf(alphaF);
        float half = height * 0.5F;
        int repeats = height <= 0.0F ? 1 : Math.max(1, Math.round((float) (2.0 * Math.PI * radius) / (height * RING_TEX_ASPECT)));
        for (int j = 0; j < RING_SEGMENTS; j++) {
            double a0 = 2 * Math.PI * j / RING_SEGMENTS, a1 = 2 * Math.PI * (j + 1) / RING_SEGMENTS;
            float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0);
            float x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
            float u0 = repeats * (1.0F - (float) j / RING_SEGMENTS), u1 = repeats * (1.0F - (float) (j + 1) / RING_SEGMENTS);
            ringVertex(pose, b, radius * x0, -half, radius * z0, u0, 1.0F, x0, z0, alpha, gold);
            ringVertex(pose, b, radius * x1, -half, radius * z1, u1, 1.0F, x1, z1, alpha, gold);
            ringVertex(pose, b, radius * x1, half, radius * z1, u1, 0.0F, x1, z1, alpha, gold);
            ringVertex(pose, b, radius * x0, half, radius * z0, u0, 0.0F, x0, z0, alpha, gold);
        }
    }

    private static void ringVertex(PoseStack.Pose pose, VertexConsumer b, float x, float y, float z, float u, float v, float nx, float nz, int alpha,
                                   boolean gold) {
        b.addVertex(pose, x, y, z).setColor(255, gold ? 214 : 255, gold ? 110 : 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT).setNormal(pose, nx, 0.0F, nz);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static int byteOf(float f) {
        return Math.max(0, Math.min(255, (int) (f * 255.0F)));
    }
}
