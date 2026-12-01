package com.gabriel.chronobubble.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.neoforged.neoforge.client.submit.RenderPhaseKeys;

/**
 * Desenha geometria translúcida na fase "depois do terreno" (a mesma das partículas): depois da água, do vidro e das
 * nuvens. Na fase normal dos efeitos de entidade a água e as nuvens eram desenhadas por cima e "cortavam" o brilho das
 * estrelas e da luz (só o modo de gráficos Fabulosa resolvia, e ele pesa muito). Com a transparência avançada ligada,
 * essa fase cai na transparência independente de ordem do jogo, então funciona nos dois modos.
 */
final class AfterWater {
    private AfterWater() {
    }

    static void submit(SubmitNodeCollector out, PoseStack stack, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
        out.submitSpecial(RenderPhaseKeys.AFTER_TERRAIN, new CustomFeatureRenderer.Submit(stack.last().copy(), type, renderer));
    }
}
