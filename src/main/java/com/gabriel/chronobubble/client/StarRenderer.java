package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Estrela do Rei Mago em 3D: uma estrela de 4 pontas com espessura, presa na testa de quem usa o capacete. Segue a
 * cabeça do mesmo jeito que o modelo do jogador (corpo, cabeça virada, olhar para cima/baixo, agachar).
 * Posição: o pixel da testa da skin (coluna 6, linha 2 da frente da cabeça).
 */
final class StarRenderer {
    private static final RenderType TYPE = RenderTypes.entityCutout(ChronoBubble.id("textures/effect/white.png"));
    /** Em pixels do modelo (1/16 de bloco). */
    private static final float FOREHEAD_X = 2.5F, FOREHEAD_Y = -5.5F, FACE_Z = -4.0F;
    private static final float OUTER = 1.5F, INNER = 0.45F, DEPTH = 0.6F;
    private static final int[] LIGHT = { 150, 170, 225 }, MID = { 58, 70, 130 }, DARK = { 29, 35, 84 };

    private StarRenderer() {
    }

    static void submit(Minecraft mc, PoseStack stack, SubmitNodeCollector out, Vec3 cam, float partial) {
        if (mc.level == null) return;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (!p.getItemBySlot(EquipmentSlot.HEAD).is(ChronoBubble.WIZARD_KING_STAR.get())) continue;
            if (p.isInvisible() || p.deathTime > 0 || p.isSleeping() || p.isVisuallySwimming() || p.isFallFlying() || p.isAutoSpinAttack()) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            boolean crouch = p.isCrouching();
            float scale = p.getScale();
            float headRot = Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot);
            float bodyRot = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
            float yRot = Mth.wrapDegrees(headRot - bodyRot), xRot = p.getXRot(partial);
            Vec3 pos = p.getPosition(partial);
            int light = mc.getEntityRenderDispatcher().getPackedLightCoords(p, partial);

            stack.pushPose();
            // o mesmo caminho do renderizador do jogador (LivingEntityRenderer + AvatarRenderer + HumanoidModel)
            stack.translate(pos.x - cam.x, pos.y - cam.y + (crouch ? scale * -2.0F / 16.0F : 0.0F), pos.z - cam.z);
            stack.scale(scale, scale, scale);
            stack.rotate(Axis.YP.rotationDegrees(180.0F - bodyRot));
            stack.scale(-1.0F, -1.0F, 1.0F);
            stack.scale(0.9375F, 0.9375F, 0.9375F);
            stack.translate(0.0F, -1.501F, 0.0F);
            stack.translate(0.0F, (crouch ? 4.2F : 0.0F) / 16.0F, 0.0F);               // pivô da cabeça
            stack.rotate(new Quaternionf().rotationZYX(0.0F, yRot * Mth.DEG_TO_RAD, xRot * Mth.DEG_TO_RAD));
            stack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);                         // daqui em diante, pixels
            stack.translate(FOREHEAD_X, FOREHEAD_Y, FACE_Z);
            out.submitCustomGeometry(stack, TYPE, (pose, b) -> drawStar(pose, b, light));
            stack.popPose();
        }
    }

    private static void v(VertexConsumer b, PoseStack.Pose pose, float x, float y, float z, int[] c, int light, float nx, float ny, float nz) {
        b.addVertex(pose, x, y, z).setColor(c[0], c[1], c[2], 255).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** Estrela no plano da testa, saindo da cara (para -z): frente em 4 "pipas" e as laterais. */
    private static void drawStar(PoseStack.Pose pose, VertexConsumer b, int light) {
        float[] px = new float[8], py = new float[8];
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4.0D * i - Math.PI / 2.0D;                      // ponta 0 para cima
            float r = i % 2 == 0 ? OUTER : INNER;
            px[i] = r * (float) Math.cos(a);
            py[i] = r * (float) Math.sin(a);
        }
        float zf = -DEPTH;
        for (int k = 0; k < 4; k++) {                                            // frente
            int o = 2 * k, i0 = (o + 7) % 8, i1 = o + 1;
            v(b, pose, 0.0F, 0.0F, zf, LIGHT, light, 0, 0, -1);
            v(b, pose, px[i0], py[i0], zf, MID, light, 0, 0, -1);
            v(b, pose, px[o], py[o], zf, DARK, light, 0, 0, -1);
            v(b, pose, px[i1], py[i1], zf, MID, light, 0, 0, -1);
        }
        for (int i = 0; i < 8; i++) {                                            // laterais
            int j = (i + 1) % 8;
            float nx = py[j] - py[i], ny = -(px[j] - px[i]);
            float len = (float) Math.sqrt(nx * nx + ny * ny);
            nx /= len;
            ny /= len;
            v(b, pose, px[i], py[i], 0.0F, DARK, light, nx, ny, 0);
            v(b, pose, px[j], py[j], 0.0F, DARK, light, nx, ny, 0);
            v(b, pose, px[j], py[j], zf, DARK, light, nx, ny, 0);
            v(b, pose, px[i], py[i], zf, DARK, light, nx, ny, 0);
        }
    }
}
