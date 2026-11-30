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
 * Camada extra do jogador: as asas e a aur\u00e9ola de luz (Forma de Luz), s\u00f3lidas, acesas e pulsando de leve. As asas batem
 * devagar parado e r\u00e1pido no ar; a aur\u00e9ola gira e flutua ({@link WizardKingModel#setupAnim}).
 */
final class LightWingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Este jogador est\u00e1 na Forma de Luz. */
    static final ContextKey<Boolean> ON = new ContextKey<>(ChronoBubble.id("light_form"));
    /** 0 = no ch\u00e3o, 1 = no ar (as asas batem). */
    static final ContextKey<Float> FLAP = new ContextKey<>(ChronoBubble.id("light_flap"));
    // s\u00f3lida (recorte) e sempre acesa: transl\u00facida, uma pena escondia as de tr\u00e1s e o c\u00e9u aparecia no lugar
    private static final RenderType TYPE = RenderTypes.entityCutout(ChronoBubble.id("textures/entity/light_wings.png"));

    LightWingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector out, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !Boolean.TRUE.equals(state.getRenderData(ON))) return;
        WizardKingModel model = WizardKingModel.wings();
        int glow = 215 + (int) (40 * Math.abs(Math.sin(state.ageInTicks * 0.12D)));      // pulsa no brilho
        int color = 0xFF000000 | (glow << 16) | (glow << 8) | Math.max(0, glow - 10);
        out.submitModel(model, state, poseStack, TYPE, BubbleRenderer.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                color, null, state.outlineColor);
    }
}
