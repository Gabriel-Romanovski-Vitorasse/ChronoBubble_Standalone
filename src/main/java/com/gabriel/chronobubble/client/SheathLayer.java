package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.context.ContextKey;

/**
 * Camada extra do jogador: a bainha da Katana de Luz na cintura esquerda (enquanto ele tem a katana) e, quando o tempo
 * dela acaba, a katana entrando na bainha e as duas sumindo num brilho. As caixas e a posição vêm de
 * {@link KatanaGeometry} (gerado por tools/models/make_light_katana.py, que também desenha a prévia).
 */
final class SheathLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Tem a bainha na cintura. */
    static final ContextKey<Boolean> SCABBARD = new ContextKey<>(ChronoBubble.id("light_scabbard"));
    /** Ticks desde que começou a guardar a katana (-1 = não está guardando). */
    static final ContextKey<Integer> SHEATHING = new ContextKey<>(ChronoBubble.id("light_sheathing"));
    /** Duração da animação de guardar (o servidor usa o mesmo número). */
    static final float SHEATH_TICKS = com.gabriel.chronobubble.LightMagic.SHEATH_TICKS;
    private static final RenderType TYPE = RenderTypes.entityCutout(ChronoBubble.id("textures/effect/white.png"));
    private static final int[][] FACES = { { 0, 1, 3, 2 }, { 4, 6, 7, 5 }, { 0, 4, 5, 1 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 5, 7, 3 } };

    SheathLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector out, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !Boolean.TRUE.equals(state.getRenderData(SCABBARD))) return;
        float k = SheathPose.progress(state);
        // a katana da bainha s\u00f3 aparece quando a m\u00e3o chega na boca (a da m\u00e3o some no mesmo instante, veja
        // ChronoBubbleClient); ela entra deslizando junto com a m\u00e3o e no fim tudo encolhe num brilho
        boolean showKatana = k >= SheathPose.GRAB;
        float katanaSlide = showKatana ? SheathPose.slide(k) : 0.0F;
        float shrink = k > SheathPose.SHRINK ? Math.max(0.0F, 1.0F - (k - SheathPose.SHRINK) / (1.0F - SheathPose.SHRINK)) : 1.0F;
        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack);
        out.submitCustomGeometry(poseStack, TYPE, (pose, buf) -> {
            draw(pose, buf, KatanaGeometry.SAYA, 0.0F, shrink, lightCoords);
            if (showKatana) draw(pose, buf, KatanaGeometry.KATANA, katanaSlide, shrink, BubbleRenderer.FULL_BRIGHT);
        });
        poseStack.popPose();
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buf, float[][] boxes, float slide, float shrink, int light) {
        float[][] c = new float[8][];
        for (float[] b : boxes) {
            int i = 0;
            for (int xi = 0; xi < 2; xi++) {
                for (int yi = 0; yi < 2; yi++) {
                    for (int zi = 0; zi < 2; zi++) {
                        float[] p = { xi == 0 ? b[0] : b[3], yi == 0 ? b[1] : b[4], zi == 0 ? b[2] : b[5] };
                        rotate(p, (int) b[6], b[7], b[8], b[9], b[10]);
                        c[i++] = toBody(p, slide, shrink);
                    }
                }
            }
            int rgb = (int) b[11];
            boolean glow = b[12] > 0.5F;
            int argb = 0xFF000000 | rgb;
            int l = glow ? BubbleRenderer.FULL_BRIGHT : light;
            for (int[] f : FACES) {
                float[] a = c[f[0]], bb = c[f[1]], cc = c[f[2]], d = c[f[3]];
                float ux = bb[0] - a[0], uy = bb[1] - a[1], uz = bb[2] - a[2];
                float vx = d[0] - a[0], vy = d[1] - a[1], vz = d[2] - a[2];
                float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
                float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (nl < 1.0E-9F) continue;
                nx /= nl;
                ny /= nl;
                nz /= nl;
                // os dois lados (não importa para que lado a face ficou virada)
                quad(pose, buf, a, bb, cc, d, argb, l, nx, ny, nz);
                quad(pose, buf, d, cc, bb, a, argb, l, -nx, -ny, -nz);
            }
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buf, float[] a, float[] b, float[] c, float[] d, int argb, int light,
                             float nx, float ny, float nz) {
        for (float[] p : new float[][] { a, b, c, d }) {
            buf.addVertex(pose, p[0], p[1], p[2]).setColor(argb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    /** Gira o ponto em volta da origem (rotação do elemento do modelo, em graus). */
    private static void rotate(float[] p, int axis, float deg, float ox, float oy, float oz) {
        if (axis < 0 || deg == 0.0F) return;
        double r = Math.toRadians(deg), cs = Math.cos(r), sn = Math.sin(r);
        double x = p[0] - ox, y = p[1] - oy, z = p[2] - oz, nx = x, ny = y, nz = z;
        if (axis == 0) {
            ny = y * cs - z * sn;
            nz = y * sn + z * cs;
        } else if (axis == 1) {
            nx = x * cs + z * sn;
            nz = -x * sn + z * cs;
        } else {
            nx = x * cs - y * sn;
            ny = x * sn + y * cs;
        }
        p[0] = (float) (nx + ox);
        p[1] = (float) (ny + oy);
        p[2] = (float) (nz + oz);
    }

    /** Onde fica o meio do cabo da katana no corpo (pixels), com a l\u00e2mina {@code slide} para fora da bainha. */
    static float[] gripInBody(float slide) {
        float[] b = toBody(new float[] { KatanaGeometry.CX, -6.0F, KatanaGeometry.CZ }, slide, 1.0F);
        return new float[] { b[0] * 16.0F, b[1] * 16.0F, b[2] * 16.0F };
    }

    /** Unidades da katana -> corpo do jogador (blocos, y para baixo), igual ao hip_map do gerador. */
    private static float[] toBody(float[] p, float slide, float shrink) {
        float[] d = KatanaGeometry.DIR;
        float l = (float) Math.sqrt(d[1] * d[1] + d[2] * d[2]);
        float ex = 0.0F, ey = d[2] / l, ez = -d[1] / l;                       // -X do modelo (o fio) para cima
        float qx = p[0] - KatanaGeometry.CX, qy = p[1] - KatanaGeometry.BASE + slide, qz = p[2] - KatanaGeometry.CZ;
        float s = KatanaGeometry.SCALE * shrink;
        float x = KatanaGeometry.HIP[0] + s * (qx * ex + qy * d[0] + qz);
        float y = KatanaGeometry.HIP[1] + s * (qx * ey + qy * d[1]);
        float z = KatanaGeometry.HIP[2] + s * (qx * ez + qy * d[2]);
        return new float[] { x / 16.0F, y / 16.0F, z / 16.0F };
    }
}
