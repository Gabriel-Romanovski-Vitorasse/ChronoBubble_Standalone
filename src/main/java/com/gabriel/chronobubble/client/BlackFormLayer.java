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
 * garras e um espinho no ombro; do mesmo lado, um chifre curvo na cabeça, o olho negro com a íris vermelha e veias
 * negras no rosto, e uma asa de demônio nas costas. A aura negra são partículas do servidor. Desenho em caixas (veja tools/models/preview_black_forms.py).
 */
final class BlackFormLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    static final ContextKey<Boolean> ON = new ContextKey<>(ChronoBubble.id("black_form"));
    private static final RenderType TYPE = RenderTypes.entityCutout(ChronoBubble.id("textures/effect/white.png"));
    private static final int BLACK = 0xFF16121A, BLACK_L = 0xFF2C2632, RED = 0xFFE62838, RED_D = 0xFF78101E;
    private static final int[][] FACES = { { 0, 1, 3, 2 }, { 4, 6, 7, 5 }, { 0, 4, 5, 1 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 5, 7, 3 } };

    /** Caixa pronta: 8 cantos (em pixels do modelo), cor e se brilha. */
    record Box(float[][] c, int argb, boolean glow) {
    }

    private static final List<Box> ARM = new ArrayList<>(), HEAD = new ArrayList<>();

    static {
        // braço direito (o cubo do braço vai de x -3 a 1, y -2 a 10, z -2 a 2): uma "luva" negra por cima
        ARM.add(aabb(-3.3F, -2.3F, -2.3F, 1.3F, 10.3F, 2.3F, BLACK, false));
        // rachaduras vermelhas (lado de fora, frente e trás), ramificando
        ARM.add(aabb(-3.45F, 0.5F, -0.4F, -3.3F, 4.5F, -0.1F, RED, true));
        ARM.add(aabb(-3.45F, 3.0F, -1.4F, -3.3F, 3.3F, -0.4F, RED, true));
        ARM.add(aabb(-3.45F, 5.5F, 0.6F, -3.3F, 9.0F, 0.9F, RED, true));
        ARM.add(aabb(-3.45F, 7.0F, 0.9F, -3.3F, 7.3F, 1.9F, RED, true));
        ARM.add(aabb(-1.8F, 2.0F, -2.45F, -1.5F, 6.5F, -2.3F, RED, true));
        ARM.add(aabb(-1.5F, 4.0F, -2.45F, -0.4F, 4.3F, -2.3F, RED, true));
        ARM.add(aabb(-0.6F, 6.8F, -2.45F, -0.3F, 9.5F, -2.3F, RED, true));
        ARM.add(aabb(-2.2F, 1.0F, 2.3F, -1.9F, 7.0F, 2.45F, RED_D, false));
        // espinho no ombro e garras na mão
        ARM.add(segment(new float[] { -3.0F, -2.0F, 0.0F }, new float[] { -5.2F, -4.6F, 0.6F }, 1.1F, BLACK));
        ARM.add(aabb(-5.45F, -5.0F, 0.35F, -4.95F, -4.4F, 0.85F, RED_D, false));
        for (float cz : new float[] { -1.4F, 0.0F, 1.4F }) {
            ARM.add(segment(new float[] { -2.6F, 10.2F, cz }, new float[] { -3.0F, 12.0F, cz - 0.3F }, 0.6F, BLACK));
            ARM.add(aabb(-3.15F, 11.8F, cz - 0.5F, -2.85F, 12.3F, cz - 0.1F, RED, true));
        }
        // chifre: três segmentos que sobem e viram para trás, afinando, do lado DIREITO (o do braço: x negativo)
        float[] p = { -3.0F, -7.4F, -1.0F };
        float[][] segs = { { 25, 4.7F, 2.0F }, { 47, 4.2F, 1.5F }, { 69, 3.6F, 1.0F } };
        for (float[] sg : segs) {
            double a = Math.toRadians(sg[0]);
            Vector3f d = new Vector3f(-0.25F, (float) -Math.cos(a), (float) Math.sin(a)).normalize();
            float[] q = { p[0] + d.x * sg[1], p[1] + d.y * sg[1], p[2] + d.z * sg[1] };
            HEAD.add(segment(p, q, sg[2], BLACK));
            HEAD.add(segment(new float[] { p[0] - 0.05F, p[1], p[2] - sg[2] * 0.5F - 0.02F },
                    new float[] { q[0] - 0.05F, q[1], q[2] - sg[2] * 0.5F - 0.02F }, 0.25F, RED_D));   // fio vermelho na frente
            p = q;
        }
        HEAD.add(aabb(p[0] - 0.35F, p[1] - 0.6F, p[2] - 0.35F, p[0] + 0.35F, p[1] + 0.2F, p[2] + 0.35F, RED, true));
        HEAD.add(aabb(-4.1F, -8.2F, -2.0F, -2.2F, -7.2F, 0.0F, BLACK_L, false));      // base do chifre
        // olho direito (lado do braço; a frente da cabeça é z = -4): branco negro, íris vermelha brilhando, pupila
        HEAD.add(aabb(-3.2F, -4.3F, -4.10F, -0.8F, -2.8F, -4.02F, BLACK, false));
        HEAD.add(aabb(-2.5F, -4.0F, -4.16F, -1.3F, -3.0F, -4.08F, RED, true));
        HEAD.add(aabb(-2.05F, -3.75F, -4.2F, -1.75F, -3.25F, -4.14F, 0xFF080608, false));
        // veias negras saindo do olho pela bochecha e até a têmpora, subindo para o chifre
        HEAD.add(segment(new float[] { -3.0F, -2.9F, -4.06F }, new float[] { -3.7F, -0.8F, -4.06F }, 0.35F, BLACK));
        HEAD.add(segment(new float[] { -1.6F, -2.8F, -4.06F }, new float[] { -1.2F, -1.4F, -4.06F }, 0.3F, BLACK));
        HEAD.add(segment(new float[] { -3.1F, -4.2F, -4.06F }, new float[] { -3.8F, -6.2F, -4.06F }, 0.35F, BLACK));
        HEAD.add(segment(new float[] { -3.8F, -6.2F, -4.06F }, new float[] { -4.06F, -7.2F, -3.0F }, 0.35F, BLACK));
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
        // uma asa só, do lado do braço, batendo devagar
        List<Box> wing = UnionLayer.wings((float) Math.sin(state.ageInTicks * 0.12F) * 10.0F, -1.0F);
        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack);
        out.submitCustomGeometry(poseStack, TYPE, (pose, buf) -> draw(pose, buf, wing, lightCoords));
        poseStack.popPose();
    }

    static Box aabb(float x0, float y0, float z0, float x1, float y1, float z1, int argb, boolean glow) {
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
    static Box segment(float[] a, float[] b, float w, int argb) {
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

    static void draw(PoseStack.Pose pose, VertexConsumer buf, List<Box> boxes, int light) {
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
