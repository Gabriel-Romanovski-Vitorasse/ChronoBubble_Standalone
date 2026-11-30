package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.vertex.PoseStack;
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
 * Camada extra do jogador: as garras e grevas de energia do Manto de Raios, translúcidas e brilhando (pulsam de leve).
 * Usam as mesmas poses do corpo do jogador, então acompanham braços e pernas.
 */
final class MantleLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Marca no estado de desenho: este jogador está com o Manto ligado. */
    static final ContextKey<Boolean> ON = new ContextKey<>(ChronoBubble.id("lightning_mantle"));
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/entity/lightning_mantle.png"));

    MantleLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector out, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !Boolean.TRUE.equals(state.getRenderData(ON))) return;
        WizardKingModel model = WizardKingModel.mantle();
        int alpha = 175 + (int) (60 * Math.abs(Math.sin(state.ageInTicks * 0.3D)));
        out.submitModel(model, state, poseStack, TYPE, BubbleRenderer.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                (alpha << 24) | 0xFFFFFF, null, state.outlineColor);
    }
}
