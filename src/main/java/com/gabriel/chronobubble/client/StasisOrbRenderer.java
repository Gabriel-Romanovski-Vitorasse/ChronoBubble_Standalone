package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.StasisOrb;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** A esfera arremessada é uma bolha pequena com a faixa de numerais girando. */
public class StasisOrbRenderer extends EntityRenderer<StasisOrb, StasisOrbRenderer.State> {
    public static final class State extends EntityRenderState {
        int id;
    }

    public StasisOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StasisOrb entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.id = entity.getId();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector out, CameraRenderState camera) {
        float grow = Math.min(1.0F, state.ageInTicks / 4.0F);
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.15D, 0.0D);
        BubbleRenderer.submit(poseStack, out, 0.35F * grow, 0.9F, state.ageInTicks * 3.0F, 0.25F, state.id, camera.yRot,
                1.0F, null, 0.0F);
        poseStack.popPose();
        super.submit(state, poseStack, out, camera);
    }
}
