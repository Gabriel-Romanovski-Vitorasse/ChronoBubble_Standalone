package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.LightSword;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * A Espada de Luz em 3D: l\u00e2mina branca com ponta, duas travessas de luz, guarda, punho e pomo dourados, e um brilho
 * dourado em volta. Aponta para onde voa (como uma flecha) e a ponta fica na posi\u00e7\u00e3o da espada, ent\u00e3o ela acerta
 * com a ponta. As medidas s\u00e3o as de tools/models/preview_light_sword.py (em blocos; a l\u00e2mina aponta para +Z).
 */
public class LightSwordRenderer extends EntityRenderer<LightSword, LightSwordRenderer.State> {
    public static final class State extends EntityRenderState {
        float yRot, xRot, scale = 1.0F;
        boolean spear;
    }

    private static final Identifier TEX = ChronoBubble.id("textures/entity/light_sword_3d.png");
    private static final RenderType SOLID = RenderTypes.entityCutout(TEX);
    private static final RenderType GLOW = RenderTypes.entityTranslucentEmissive(TEX);
    private static final int WHITE = 0xFFFFFCEC, GOLD = 0xFFFFCE54;
    /** Caixas: x0, y0, z0, x1, y1, z1 e se \u00e9 dourada (1) ou branca (0). */
    private static final float[][] PARTS = {
            { -0.04F, -0.04F, -0.30F, 0.04F, 0.04F, 0.00F, 1 },        // punho
            { -0.07F, -0.07F, -0.38F, 0.07F, 0.07F, -0.30F, 1 },       // pomo
            { -0.32F, -0.05F, -0.04F, 0.32F, 0.05F, 0.06F, 1 },        // guarda
            { -0.09F, -0.025F, 0.06F, 0.09F, 0.025F, 1.50F, 0 },       // l\u00e2mina
            { -0.17F, -0.03F, 0.50F, 0.17F, 0.03F, 0.56F, 0 },         // travessa de luz 1
            { -0.12F, -0.03F, 1.02F, 0.12F, 0.03F, 1.07F, 0 },         // travessa de luz 2
    };
    private static final float TIP_W = 0.09F, TIP_T = 0.025F, TIP_BASE = 1.50F, TIP_END = 1.82F;
    private static final float[][] GLOWS = { { -0.2F, -0.08F, -0.1F, 0.2F, 0.08F, 1.95F }, { -0.4F, -0.1F, -0.1F, 0.4F, 0.1F, 0.12F } };
    /**
     * Lan\u00e7a de luz (Flecha de Luz): haste fina pontuda nas duas pontas, com espinhos cruzados (em X e em Y) ao longo
     * dela, como uma estrela esticada. Medidas de tools/models/preview_light_spear.py.
     */
    private static final float SPEAR_W = 0.045F, SPEAR_Z0 = -0.95F, SPEAR_Z1 = 1.15F, SPEAR_TIP = 1.55F, SPEAR_TAIL = -1.25F;
    private static final float[][] SPIKES = { { -0.65F, 0.16F }, { -0.38F, 0.30F }, { -0.08F, 0.44F }, { 0.24F, 0.32F }, { 0.52F, 0.22F }, { 0.80F, 0.13F } };

    public LightSwordRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LightSword entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        state.xRot = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        state.scale = entity.scale();
        state.spear = entity.spear();
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(state.yRot));                 // vira para onde voa...
        stack.rotate(Axis.XP.rotationDegrees(-state.xRot));                // ...e inclina para cima/baixo
        stack.rotate(Axis.ZP.rotationDegrees(state.ageInTicks * 6.0F));    // gira devagar em volta da l\u00e2mina
        float grow = Math.min(1.0F, (state.ageInTicks + 1.0F) / 3.0F);
        stack.scale(state.scale * grow, state.scale * grow, state.scale * grow);
        if (state.spear) {
            stack.translate(0.0F, 0.0F, -SPEAR_TIP);                        // a ponta fica na posi\u00e7\u00e3o da lan\u00e7a
            out.submitCustomGeometry(stack, SOLID, (pose, b) -> spear(pose, b));
            int a = 70 + (int) (40 * Math.abs(Math.sin(state.ageInTicks * 0.5D)));
            out.submitCustomGeometry(stack, GLOW, (pose, b) -> {
                int c = (a << 24) | 0xFFE28C;
                box(pose, b, new float[] { -0.12F, -0.12F, -1.3F, 0.12F, 0.12F, 1.6F }, c);
                for (float[] s : SPIKES) {
                    float h = s[1] + 0.08F;
                    box(pose, b, new float[] { -h, -0.08F, s[0] - 0.08F, h, 0.08F, s[0] + 0.08F }, c);
                    box(pose, b, new float[] { -0.08F, -h, s[0] - 0.08F, 0.08F, h, s[0] + 0.08F }, c);
                }
            });
            stack.popPose();
            super.submit(state, stack, out, camera);
            return;
        }
        stack.translate(0.0F, 0.0F, -TIP_END);                              // a ponta fica na posi\u00e7\u00e3o da espada
        out.submitCustomGeometry(stack, SOLID, (pose, b) -> {
            for (float[] p : PARTS) box(pose, b, p, p[6] > 0 ? GOLD : WHITE);
            tip(pose, b);
        });
        int alpha = 60 + (int) (30 * Math.abs(Math.sin(state.ageInTicks * 0.4D)));
        out.submitCustomGeometry(stack, GLOW, (pose, b) -> {
            for (float[] g : GLOWS) box(pose, b, g, (alpha << 24) | 0xFFD66E);
        });
        stack.popPose();
        super.submit(state, stack, out, camera);
    }

    private static void v(VertexConsumer b, PoseStack.Pose pose, float x, float y, float z, float u, float vv, int color,
                          float nx, float ny, float nz) {
        b.addVertex(pose, x, y, z).setColor(color).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    private static void quad(VertexConsumer b, PoseStack.Pose pose, float[] a, float[] c, float[] d, float[] e, int color,
                             float nx, float ny, float nz) {
        v(b, pose, a[0], a[1], a[2], 0, 0, color, nx, ny, nz);
        v(b, pose, c[0], c[1], c[2], 1, 0, color, nx, ny, nz);
        v(b, pose, d[0], d[1], d[2], 1, 1, color, nx, ny, nz);
        v(b, pose, e[0], e[1], e[2], 0, 1, color, nx, ny, nz);
    }

    /** Uma caixa (as 6 faces, dos dois lados para n\u00e3o sumir de nenhum \u00e2ngulo). */
    private static void box(PoseStack.Pose pose, VertexConsumer b, float[] p, int color) {
        float x0 = p[0], y0 = p[1], z0 = p[2], x1 = p[3], y1 = p[4], z1 = p[5];
        float[][] c = { { x0, y0, z0 }, { x1, y0, z0 }, { x1, y1, z0 }, { x0, y1, z0 }, { x0, y0, z1 }, { x1, y0, z1 }, { x1, y1, z1 }, { x0, y1, z1 } };
        int[][] faces = { { 0, 3, 2, 1 }, { 4, 5, 6, 7 }, { 0, 1, 5, 4 }, { 3, 7, 6, 2 }, { 1, 2, 6, 5 }, { 0, 4, 7, 3 } };
        float[][] normals = { { 0, 0, -1 }, { 0, 0, 1 }, { 0, -1, 0 }, { 0, 1, 0 }, { 1, 0, 0 }, { -1, 0, 0 } };
        for (int i = 0; i < 6; i++) {
            int[] f = faces[i];
            float[] n = normals[i];
            quad(b, pose, c[f[0]], c[f[1]], c[f[2]], c[f[3]], color, n[0], n[1], n[2]);
            quad(b, pose, c[f[3]], c[f[2]], c[f[1]], c[f[0]], color, -n[0], -n[1], -n[2]);
        }
    }

    /** A lan\u00e7a: haste, as duas pontas e os espinhos (losangos finos, dos dois lados). */
    private static void spear(PoseStack.Pose pose, VertexConsumer b) {
        float w = SPEAR_W;
        box(pose, b, new float[] { -w, -w, SPEAR_Z0, w, w, SPEAR_Z1 }, WHITE);
        for (float[] ends : new float[][] { { SPEAR_Z1, SPEAR_TIP }, { SPEAR_Z0, SPEAR_TAIL } }) {
            float[][] base = { { -w, -w, ends[0] }, { w, -w, ends[0] }, { w, w, ends[0] }, { -w, w, ends[0] } };
            float[] end = { 0, 0, ends[1] };
            for (int i = 0; i < 4; i++) {
                float[] a = base[i], c = base[(i + 1) % 4];
                quad(b, pose, a, c, end, end, WHITE, 0, 0, 1);
                quad(b, pose, end, end, c, a, WHITE, 0, 0, 1);
            }
        }
        for (float[] s : SPIKES) {
            float z = s[0], h = s[1];
            float[][][] diamonds = {
                    { { -h, 0, z }, { 0, 0.035F, z - 0.045F }, { h, 0, z }, { 0, -0.035F, z + 0.045F } },
                    { { 0, -h, z }, { 0.035F, 0, z - 0.045F }, { 0, h, z }, { -0.035F, 0, z + 0.045F } } };
            for (float[][] d : diamonds) {
                quad(b, pose, d[0], d[1], d[2], d[3], WHITE, 0, 1, 0);
                quad(b, pose, d[3], d[2], d[1], d[0], WHITE, 0, -1, 0);
            }
        }
    }

    /** A ponta: uma pir\u00e2mide fina (cada lado \u00e9 um quadril\u00e1tero com dois cantos na ponta). */
    private static void tip(PoseStack.Pose pose, VertexConsumer b) {
        float[][] base = { { -TIP_W, -TIP_T, TIP_BASE }, { TIP_W, -TIP_T, TIP_BASE }, { TIP_W, TIP_T, TIP_BASE }, { -TIP_W, TIP_T, TIP_BASE } };
        float[] end = { 0, 0, TIP_END };
        for (int i = 0; i < 4; i++) {
            float[] a = base[i], c = base[(i + 1) % 4];
            quad(b, pose, a, c, end, end, WHITE, 0, 0, 1);
            quad(b, pose, end, end, c, a, WHITE, 0, 0, 1);
        }
    }
}
