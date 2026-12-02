package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.BubbleFx;
import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * O círculo mágico de relógio das magias de Tempo, deitado no chão: o mostrador (numerais romanos e marcas), o anel de
 * engrenagem com as runas girando ao contrário e os dois ponteiros. Os ponteiros contam o que a magia faz com o tempo:
 * parados no Grigora, correndo para a frente na Aceleração e na Decadência, para trás na Reversão e na Anastasis.
 * Texturas geradas por tools/textures/make_clock_circle.py.
 */
final class ClientClock {
    private static final RenderType FACE = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/clock_circle.png"));
    private static final RenderType GEAR = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/clock_gear.png"));
    private static final RenderType HANDS = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/clock_hands.png"));
    private static final float GROW = 8.0F, FADE = 10.0F;
    /** Graus por tick do ponteiro dos minutos quando o tempo corre (o das horas anda 12 vezes menos). */
    private static final float HAND_SPEED = 30.0F;
    private static final List<Clock> CLOCKS = new ArrayList<>();

    private record Clock(double x, double y, double z, float radius, long start, int ticks, int mode, int follow) {
    }

    private ClientClock() {
    }

    static void add(double x, double y, double z, float radius, int ticks, int mode, int follow, long now) {
        CLOCKS.add(new Clock(x, y, z, radius, now, Math.max(ticks, (int) (GROW + FADE)), mode, follow));
        if (CLOCKS.size() > 40) CLOCKS.remove(0);
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Iterator<Clock> it = CLOCKS.iterator(); it.hasNext(); ) {
            Clock c = it.next();
            float age = now - c.start + partial;
            if (age > c.ticks || age < -40) {
                it.remove();
                continue;
            }
            double x = c.x, y = c.y, z = c.z;
            if (c.follow >= 0 && mc.level != null) {
                Entity e = mc.level.getEntity(c.follow);
                if (e != null) {
                    Vec3 p = e.getPosition(partial);
                    x = p.x;
                    y = p.y;
                    z = p.z;
                }
            }
            float grow = BubbleFx.easeOutBack(BubbleFx.clamp01(age / GROW));
            float alpha = BubbleFx.clamp01((c.ticks - age) / FADE) * BubbleFx.clamp01(age / 3.0F);
            float r = c.radius * grow;
            if (r < 0.02F || alpha <= 0.0F) continue;
            // entrada girando, depois o mostrador vira bem devagar e a engrenagem gira ao contrário
            float spin = (1.0F - BubbleFx.clamp01(age / GROW)) * 120.0F + age * 0.4F;
            float dir = c.mode == 1 ? 1.0F : c.mode == 2 ? -1.0F : 0.0F;
            float minute = 60.0F + dir * age * HAND_SPEED, hour = 300.0F + dir * age * HAND_SPEED / 12.0F;
            int a = (int) (alpha * 235.0F);
            stack.pushPose();
            stack.translate(x - cam.x, y + 0.03D - cam.y, z - cam.z);
            stack.pushPose();
            stack.rotate(Axis.YP.rotationDegrees(spin));
            AfterWater.submit(out, stack, FACE, (pose, b) -> flat(pose, b, -r, -r, r, r, 0.0F, 0.0F, 1.0F, 1.0F, a, 0.0F));
            AfterWater.submit(out, stack, HANDS, (pose, b) -> {
                hand(pose, b, r, hour, 0.0F, a);
                hand(pose, b, r, minute, 0.5F, a);
            });
            stack.popPose();
            stack.pushPose();
            stack.rotate(Axis.YP.rotationDegrees(-spin * 2.5F));
            AfterWater.submit(out, stack, GEAR, (pose, b) -> flat(pose, b, -r, -r, r, r, 0.0F, 0.0F, 1.0F, 1.0F, a, 0.004F));
            stack.popPose();
            stack.popPose();
        }
    }

    /** Um ponteiro: o eixo (pé da textura) no centro, apontando para {@code deg} (0 = XII, sentido horário de cima). */
    private static void hand(PoseStack.Pose pose, VertexConsumer b, float r, float deg, float u0, int a) {
        float w = r * 0.25F * 0.5F;
        double t = Math.toRadians(deg);
        float dx = (float) Math.sin(t), dz = (float) -Math.cos(t);   // para onde aponta
        float sx = -dz, sz = dx;                                      // de lado
        float y = 0.008F;
        float[][] p = {
                { -sx * w, -sz * w }, { sx * w, sz * w },
                { sx * w + dx * r, sz * w + dz * r }, { -sx * w + dx * r, -sz * w + dz * r } };
        float[][] uv = { { u0, 1.0F }, { u0 + 0.5F, 1.0F }, { u0 + 0.5F, 0.0F }, { u0, 0.0F } };
        quad(pose, b, p, uv, y, a);
    }

    private static void flat(PoseStack.Pose pose, VertexConsumer b, float x0, float z0, float x1, float z1,
                             float u0, float v0, float u1, float v1, int a, float y) {
        float[][] p = { { x0, z0 }, { x0, z1 }, { x1, z1 }, { x1, z0 } };
        float[][] uv = { { u0, v0 }, { u0, v1 }, { u1, v1 }, { u1, v0 } };
        quad(pose, b, p, uv, y, a);
    }

    /** Quadrado deitado, dos dois lados (de baixo também aparece, por exemplo olhando de dentro d'água). */
    private static void quad(PoseStack.Pose pose, VertexConsumer b, float[][] p, float[][] uv, float y, int a) {
        for (int i = 0; i < 4; i++) vertex(pose, b, p[i][0], y, p[i][1], uv[i][0], uv[i][1], a, 1.0F);
        for (int i = 3; i >= 0; i--) vertex(pose, b, p[i][0], y, p[i][1], uv[i][0], uv[i][1], a, -1.0F);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer b, float x, float y, float z, float u, float v, int a, float ny) {
        b.addVertex(pose, x, y, z).setColor(255, 222, 130, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, 0.0F, ny, 0.0F);
    }

    static void clear() {
        CLOCKS.clear();
    }
}
