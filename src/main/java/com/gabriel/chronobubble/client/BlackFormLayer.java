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
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Forma Negra (Antimagia, tecla 5): por cima da skin, o braço da espada (o direito) fica negro com rachaduras vermelhas,
 * um chifre curvo sai do lado esquerdo da cabeça e o olho desse lado fica vermelho. A aura negra são partículas do
 * servidor. Desenho em caixas (veja tools/models/preview_black_forms.py).
 */
final class BlackFormLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    static final ContextKey<Boolean> ON = new ContextKey<>(ChronoBubble.id("black_form"));
    private static final RenderType TYPE = RenderTypes.entityCutout(ChronoBubble.id("textures/effect/white.png"));
    private static final int BLACK = 0xFF16121A, BLACK_L = 0xFF2C2632, RED = 0xFFE62838, RED_D = 0xFF78101E;
    private static final int[][] FACES = { { 0, 1, 3, 2 }, { 4, 6, 7, 5 }, { 0, 4, 5, 1 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 5, 7, 3 } };

    /** Caixa pronta: 8 cantos (em pixels do modelo), cor e se brilha. */
    private record Box(float[][] c, int argb, boolean glow) {
    }

    private static final List<Box> ARM = new ArrayList<>(), HEAD = new ArrayList<>();

    static {
        // braço direito (o cubo do braço vai de x -3 a 1, y -2 a 10, z -2 a 2): uma "luva" negra por cima
        ARM.add(aabb(-3.3F, -2.3F, -2.3F, 1.3F, 10.3F, 2.3F, BLACK, false));
        ARM.add(aabb(-3.45F, 0.5F, -0.4F, -3.3F, 4.5F, -0.1F, RED, true));            // rachaduras (lado de fora)
        ARM.add(aabb(-3.45F, 5.5F, 0.6F, -3.3F, 9.0F, 0.9F, RED, true));
        ARM.add(aabb(-1.8F, 2.0F, -2.45F, -1.5F, 6.5F, -2.3F, RED, true));             // (frente)
        ARM.add(aabb(-0.6F, 6.8F, -2.45F, -0.3F, 9.5F, -2.3F, RED, true));
        // chifre: três segmentos que sobem e viram para trás, afinando, do lado esquerdo (x positivo) da cabeça
        float[] p = { 3.0F, -7.4F, -1.0F };
        float[][] segs = { { 25, 4.7F, 2.0F }, { 47, 4.2F, 1.5F }, { 69, 3.6F, 1.0F } };
        for (float[] s : segs) {
            double a = Math.toRadians(s[0]);
            Vector3f d = new Vector3f(0.25F, (float) -Math.cos(a), (float) Math.sin(a)).normalize();
            float[] q = { p[0] + d.x * s[1], p[1] + d.y * s[1], p[2] + d.z * s[1] };
            HEAD.add(segment(p, q, s[2], BLACK));
            p = q;
        }
        HEAD.add(aabb(p[0] - 0.35F, p[1] - 0.6F, p[2] - 0.35F, p[0] + 0.35F, p[1] + 0.2F, p[2] + 0.35F, RED_D, false));
        // base do chifre um pouco mais clara (sai da cabeça)
        HEAD.add(aabb(2.2F, -8.2F, -2.0F, 4.1F, -7.2F, 0.0F, BLACK_L, false));
        // olho esquerdo vermelho (a frente da cabeça é z = -4)
        HEAD.add(aabb(1.0F, -4.0F, -4.12F, 3.0F, -3.0F, -4.02F, RED, true));
    }

    BlackFormLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector out, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !Boolean.TRUE.equals(state.getRenderData(ON))) return;
        poseStack.pushPose();
        getParentModel().rightArm.translateAndRotate(poseStack);
        out.submitCustomGeometry(poseStack, TYPE, (pose, buf) -> draw(pose, buf, ARM, lightCoords));
        poseStack.popPose();
        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        out.submitCustomGeometry(poseStack, TYPE, (pose, buf) -> draw(pose, buf, HEAD, lightCoords));
        poseStack.popPose();
    }

    private static Box aabb(float x0, float y0, float z0, float x1, float y1, float z1, int argb, boolean glow) {
        float[][] c = new float[8][];
        int i = 0;
        for (int xi = 0; xi < 2; xi++) {
            for (int yi = 0; yi < 2; yi++) {
                for (int zi = 0; zi < 2; zi++) c[i++] = new float[] { xi == 0 ? x0 : x1, yi == 0 ? y0 : y1, zi == 0 ? z0 : z1 };
            }
        }
        return new Box(c, argb, glow);
    }

    /** Caixa de seção quadrada {@code w} ao longo do segmento a-b. */
    private static Box segment(float[] a, float[] b, float w, int argb) {
        Vector3f d = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]).normalize();
        Vector3f ref = Math.abs(d.x) < 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
        Vector3f v = new Vector3f(d).cross(ref).normalize();
        Vector3f u = new Vector3f(v).cross(d).normalize();
        float h = w / 2.0F;
        float[][] c = new float[8][];
        int i = 0;
        for (int xi = 0; xi < 2; xi++) {
            for (int yi = 0; yi < 2; yi++) {
                for (int zi = 0; zi < 2; zi++) {
                    float[] base = yi == 0 ? a : b;
                    float su = xi == 0 ? -h : h, sv = zi == 0 ? -h : h;
                    c[i++] = new float[] { base[0] + u.x * su + v.x * sv, base[1] + u.y * su + v.y * sv, base[2] + u.z * su + v.z * sv };
                }
            }
        }
        return new Box(c, argb, false);
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buf, List<Box> boxes, int light) {
        for (Box b : boxes) {
            int l = b.glow ? BubbleRenderer.FULL_BRIGHT : light;
            for (int[] f : FACES) {
                float[] a = b.c[f[0]], bb = b.c[f[1]], cc = b.c[f[2]], d = b.c[f[3]];
                float ux = bb[0] - a[0], uy = bb[1] - a[1], uz = bb[2] - a[2];
                float vx = d[0] - a[0], vy = d[1] - a[1], vz = d[2] - a[2];
                float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
                float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (nl < 1.0E-9F) continue;
                nx /= nl;
                ny /= nl;
                nz /= nl;
                quad(pose, buf, a, bb, cc, d, b.argb, l, nx, ny, nz);
                quad(pose, buf, d, cc, bb, a, b.argb, l, -nx, -ny, -nz);
            }
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buf, float[] a, float[] b, float[] c, float[] d, int argb, int light,
                             float nx, float ny, float nz) {
        for (float[] p : new float[][] { a, b, c, d }) {
            buf.addVertex(pose, p[0] / 16.0F, p[1] / 16.0F, p[2] / 16.0F).setColor(argb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(pose, nx, ny, nz);
        }
    }
}
