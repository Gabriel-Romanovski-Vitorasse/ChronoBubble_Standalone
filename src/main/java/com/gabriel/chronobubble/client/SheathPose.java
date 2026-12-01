package com.gabriel.chronobubble.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * Pose do braço ao guardar a Katana de Luz (uma pose nova do jogo, criada por extensão de enum: veja
 * META-INF/enumextensions.json). O movimento tem três partes, contadas pelo progresso {@code k} de 0 a 1:
 * <ol>
 *   <li>{@code 0 -> GRAB}: o braço direito leva a katana da frente até a boca da bainha, na cintura esquerda;</li>
 *   <li>{@code GRAB -> SLID}: a lâmina entra deslizando e a mão acompanha o cabo (a katana da mão some e a da
 *   {@link SheathLayer} aparece no mesmo lugar);</li>
 *   <li>{@code SLID -> 1}: clique; o braço volta ao normal e a bainha some num brilho.</li>
 * </ol>
 * O braço "aponta" para o cabo com uma conta simples de cinemática inversa (ombro -> cabo).
 */
public final class SheathPose {
    public static final EnumProxy<HumanoidModel.ArmPose> PROXY = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false,
            (IArmPoseTransformer) SheathPose::apply);
    static final float GRAB = 0.4F, SLID = 0.7F, SHRINK = 0.82F;
    /** Quanto da lâmina ainda está fora quando a mão chega na bainha (unidades do modelo da katana). */
    static final float START_SLIDE = -10.0F;
    /** Ombro direito do jogador (pixels do modelo, y para baixo). */
    private static final float SX = -5.0F, SY = 2.0F, SZ = 0.0F;

    private SheathPose() {
    }

    /** Progresso da animação de guardar (0 a 1), ou -1 se o jogador não está guardando. */
    static float progress(EntityRenderState state) {
        Integer since = state.getRenderData(SheathLayer.SHEATHING);
        if (since == null || since < 0) return -1.0F;
        float frac = state.ageInTicks - (float) Math.floor(state.ageInTicks);
        return Math.min(1.0F, (since + frac) / SheathLayer.SHEATH_TICKS);
    }

    static float ease(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        return t < 0.5F ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    }

    /** Quanto a katana da bainha está para fora no progresso k (só vale de GRAB em diante). */
    static float slide(float k) {
        return START_SLIDE * (1.0F - ease((k - GRAB) / (SLID - GRAB)));
    }

    private static void apply(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        if (arm != HumanoidArm.RIGHT) return;
        ModelPart a = model.rightArm;
        float k = progress(state);
        if (k < 0) return;
        // pose de descanso (segurando o item normalmente, com o balanço do passo)
        float restX = a.xRot * 0.5F - (float) Math.PI / 10.0F, restY = 0.0F, restZ = a.zRot;
        float[] grab = aim(START_SLIDE), done = aim(0.0F);
        float x, z;
        if (k < GRAB) {                                                     // leva a katana até a bainha
            float t = ease(k / GRAB);
            x = lerp(restX, grab[0], t);
            z = lerp(restZ, grab[1], t);
        } else if (k < SLID) {                                              // empurra junto com o cabo
            float[] now = aim(slide(k));
            x = now[0];
            z = now[1];
        } else {                                                            // solta e volta
            float t = ease((k - SLID) / (1.0F - SLID));
            x = lerp(done[0], restX, t);
            z = lerp(done[1], restZ, t);
        }
        a.xRot = x;
        a.yRot = lerp(0.0F, restY, k);
        a.zRot = z;
    }

    /** Rotações (x, z) para o braço direito apontar para o cabo da katana com a lâmina {@code slide} para fora. */
    private static float[] aim(float slide) {
        float[] g = SheathLayer.gripInBody(slide);                         // em pixels
        float vx = g[0] - SX, vy = g[1] - SY, vz = g[2] - SZ;
        float len = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        float xr = (float) Math.asin(Math.max(-1.0F, Math.min(1.0F, vz / len)));
        float zr = (float) Math.atan2(-vx, vy);
        return new float[] { xr, zr };
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
