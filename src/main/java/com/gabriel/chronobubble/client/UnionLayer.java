package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.context.ContextKey;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Forma União (Antimagia, Shift + 5, depois do contrato): por cima da skin, o corpo, os braços e as pernas ficam
 * negros, com um X de veias vermelhas no peito e linhas nas pernas; dois chifres curvos, os dois olhos vermelhos, asas
 * de demônio que batem devagar (mais rápido voando) e uma capa rasgada. Desenho em caixas
 * (veja tools/models/preview_black_forms.py).
 */
final class UnionLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    static final ContextKey<Boolean> ON = new ContextKey<>(ChronoBubble.id("union_form"));
    /** Batida das asas: 0 parado no chão, 1 voando. */
    static final ContextKey<Float> FLAP = new ContextKey<>(ChronoBubble.id("union_flap"));
    private static final RenderType TYPE = RenderTypes.entityCutout(ChronoBubble.id("textures/effect/white.png"));
    private static final int BLACK = 0xFF16121A, BLACK_L = 0xFF2C2632, MEMBRANE = 0xFF1E1622, RED = 0xFFE62838, RED_D = 0xFF78101E;

    private static final List<BlackFormLayer.Box> BODY = new ArrayList<>(), HEAD = new ArrayList<>(), ARM_R = new ArrayList<>(),
            ARM_L = new ArrayList<>(), LEG = new ArrayList<>(), CAPE = new ArrayList<>();

    static {
        BODY.add(BlackFormLayer.aabb(-4.3F, -0.3F, -2.3F, 4.3F, 12.3F, 2.3F, BLACK, false));
        for (float sgn : new float[] { 1, -1 }) {                                 // X de veias vermelhas no peito
            BODY.add(BlackFormLayer.segment(new float[] { -3.0F * sgn, 1.0F, -2.42F }, new float[] { 3.0F * sgn, 9.5F, -2.42F }, 0.45F, RED));
        }
        ARM_R.add(BlackFormLayer.aabb(-3.3F, -2.3F, -2.3F, 1.3F, 10.3F, 2.3F, BLACK, false));
        ARM_R.add(BlackFormLayer.aabb(-3.45F, 1.0F, -0.3F, -3.3F, 8.0F, 0.0F, RED_D, false));
        ARM_L.add(BlackFormLayer.aabb(-1.3F, -2.3F, -2.3F, 3.3F, 10.3F, 2.3F, BLACK, false));
        ARM_L.add(BlackFormLayer.aabb(3.3F, 1.0F, -0.3F, 3.45F, 8.0F, 0.0F, RED_D, false));
        LEG.add(BlackFormLayer.aabb(-2.3F, -0.3F, -2.3F, 2.3F, 12.3F, 2.3F, BLACK, false));
        LEG.add(BlackFormLayer.aabb(-0.2F, 2.0F, -2.42F, 0.2F, 10.0F, -2.3F, RED_D, false));
        // dois chifres (um de cada lado) e os dois olhos vermelhos
        for (float side : new float[] { 1, -1 }) {
            float[] p = { 3.0F * side, -7.4F, -1.0F };
            float[][] segs = { { 25, 5.0F, 2.0F }, { 47, 4.4F, 1.5F }, { 69, 3.8F, 1.0F } };
            for (float[] s : segs) {
                double a = Math.toRadians(s[0]);
                Vector3f d = new Vector3f(0.25F * side, (float) -Math.cos(a), (float) Math.sin(a)).normalize();
                float[] q = { p[0] + d.x * s[1], p[1] + d.y * s[1], p[2] + d.z * s[1] };
                HEAD.add(BlackFormLayer.segment(p, q, s[2], BLACK));
                p = q;
            }
            HEAD.add(BlackFormLayer.aabb(p[0] - 0.35F, p[1] - 0.6F, p[2] - 0.35F, p[0] + 0.35F, p[1] + 0.2F, p[2] + 0.35F, RED_D, false));
            float ex = side > 0 ? 1.0F : -3.0F;
            HEAD.add(BlackFormLayer.aabb(ex, -4.0F, -4.12F, ex + 2.0F, -3.0F, -4.02F, RED, true));
        }
        // capa rasgada nas costas (tiras de comprimentos diferentes)
        CAPE.add(BlackFormLayer.aabb(-4.5F, -0.5F, 2.3F, 4.5F, 1.0F, 3.0F, BLACK, false));
        for (int i = 0; i < 6; i++) {
            float x0 = -4.5F + i * 1.5F, low = 18.0F + (i * 7) % 5;
            CAPE.add(BlackFormLayer.aabb(x0, 1.0F, 2.4F, x0 + 1.5F, low, 2.9F, BLACK, false));
            CAPE.add(BlackFormLayer.aabb(x0, low, 2.4F, x0 + 1.5F, low + 0.6F, 2.9F, RED_D, false));
        }
    }

    UnionLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !Boolean.TRUE.equals(state.getRenderData(ON))) return;
        PlayerModel m = getParentModel();
        part(poseStack, out, m.body, BODY, light);
        part(poseStack, out, m.head, HEAD, light);
        part(poseStack, out, m.rightArm, ARM_R, light);
        part(poseStack, out, m.leftArm, ARM_L, light);
        part(poseStack, out, m.rightLeg, LEG, light);
        part(poseStack, out, m.leftLeg, LEG, light);
        part(poseStack, out, m.body, CAPE, light);
        Float f = state.getRenderData(FLAP);
        float flying = f == null ? 0.0F : f;
        float beat = (float) Math.sin(state.ageInTicks * (0.12F + 0.25F * flying)) * (12.0F + 18.0F * flying);
        part(poseStack, out, m.body, wings(beat, 1.0F, -1.0F), light);
    }

    private static void part(PoseStack poseStack, SubmitNodeCollector out, ModelPart part, List<BlackFormLayer.Box> boxes, int light) {
        poseStack.pushPose();
        part.translateAndRotate(poseStack);
        out.submitCustomGeometry(poseStack, TYPE, (pose, buf) -> BlackFormLayer.draw(pose, buf, boxes, light));
        poseStack.popPose();
    }

    /**
     * As duas asas, no espaço do corpo (y para baixo, costas em z positivo): um osso que sobe e abre para o lado, três
     * dedos que descem da ponta e a membrana em placas finas com a borda vermelha. {@code beat} gira cada asa em volta
     * da raiz (graus), abrindo e fechando.
     */
    static List<BlackFormLayer.Box> wings(float beat, float... sides) {
        List<BlackFormLayer.Box> out = new ArrayList<>();
        for (float s : sides) {
            float[] root = { 2.0F * s, 2.0F, 2.6F };
            double a = Math.toRadians(-beat * s);                                  // gira em volta do eixo y na raiz
            float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
            java.util.function.UnaryOperator<float[]> turn = q -> {
                float dx = q[0] - root[0], dz = q[2] - root[2];
                return new float[] { root[0] + dx * cs + dz * sn, q[1], root[2] - dx * sn + dz * cs };
            };
            float[] tip = turn.apply(new float[] { root[0] + 14.0F * s, root[1] - 7.5F, root[2] + 0.4F });
            out.add(BlackFormLayer.segment(root, tip, 1.3F, BLACK));
            float[][] ends = { { 16.0F, 9.0F }, { 11.0F, 13.0F }, { 6.0F, 12.0F } };
            for (float[] e : ends) {
                float[] end = turn.apply(new float[] { root[0] + e[0] * s, root[1] + e[1], root[2] + 0.6F });
                out.add(BlackFormLayer.segment(tip, end, 0.8F, BLACK_L));
            }
            for (int j = 0; j < 8; j++) {                                          // membrana
                float t = j / 8.0F;
                float x = root[0] + s * (1.0F + 14.0F * t);
                float top = root[1] - 7.5F * t + 0.5F;
                float len = 9.0F + 9.0F * (float) Math.sin(t * Math.PI);
                float[] a0 = turn.apply(new float[] { x, top, root[2] + 0.6F }), a1 = turn.apply(new float[] { x + 1.9F * s, top, root[2] + 0.6F });
                float x0 = Math.min(a0[0], a1[0]), x1 = Math.max(a0[0], a1[0]), z0 = Math.min(a0[2], a1[2]), z1 = Math.max(a0[2], a1[2]) + 0.3F;
                out.add(BlackFormLayer.aabb(x0, top, z0, x1, top + len, z1, MEMBRANE, false));
                out.add(BlackFormLayer.aabb(x0, top + len, z0, x1, top + len + 0.6F, z1, RED_D, false));
            }
        }
        return out;
    }
}
