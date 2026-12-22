package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.dungeon.KnightAttack;
import com.gabriel.chronobubble.dungeon.VoidKnight;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** Desenha o Cavaleiro do Vazio: o corpo da fase em que está, a pose do golpe em curso e as fendas brilhando no escuro. */
final class VoidKnightRenderer extends MobRenderer<VoidKnight, VoidKnightModel.State, VoidKnightModel> {
    private static final Identifier[] TEX = new Identifier[3];
    private static final RenderType[] GLOW = new RenderType[3];

    static {
        for (int i = 0; i < 3; i++) {
            TEX[i] = ChronoBubble.id("textures/entity/dungeon/void_knight_" + (i + 1) + ".png");
            GLOW[i] = RenderTypes.eyes(ChronoBubble.id("textures/entity/dungeon/void_knight_" + (i + 1) + "_glow.png"));
        }
    }

    private final VoidKnightModel[] bodies = new VoidKnightModel[3];

    VoidKnightRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new VoidKnightModel(ctx.bakeLayer(VoidKnightModel.layer(1)), 1), 0.9F);
        bodies[0] = model;
        for (int i = 1; i < 3; i++) bodies[i] = new VoidKnightModel(ctx.bakeLayer(VoidKnightModel.layer(i + 1)), i + 1);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack stack, SubmitNodeCollector out, int light, VoidKnightModel.State s, float yRot, float xRot) {
                if (!s.isInvisible) out.order(1).submitModel(getParentModel(), s, stack, GLOW[s.phase - 1], light, OverlayTexture.NO_OVERLAY, s.outlineColor);
            }
        });
    }

    @Override
    public VoidKnightModel.State createRenderState() {
        return new VoidKnightModel.State();
    }

    @Override
    public void extractRenderState(VoidKnight e, VoidKnightModel.State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.phase = Math.clamp(e.phase(), 1, 3);
        KnightAttack a = e.attack();
        s.walks = false;
        if (e.deathTime > 0) {
            s.anim = "DEATH";
            s.time = e.deathTime + partial;
        } else if (e.state() == VoidKnight.SLEEP || e.state() == VoidKnight.WAKE) {
            s.anim = e.state() == VoidKnight.SLEEP ? "SLEEP" : "WAKE";
            s.time = e.stateTime(partial);
        } else if (e.state() == VoidKnight.CHANGE) {
            s.anim = "CHANGE";
            s.time = e.stateTime(partial);
        } else if (a != null) {
            float t = e.attackTime(partial);
            s.anim = a.name();
            s.time = s.phase == 3 && t > a.hit ? a.hit + (t - a.hit) * 4.0F / 3.0F : t;         // na última fase ele se recompõe mais rápido
            if (a == KnightAttack.STEP && t >= 2.0F && t < VoidKnight.VANISH) s.isInvisible = s.isInvisibleToPlayer = true;
        } else {
            s.anim = "GUARD";
            s.time = 0.0F;
            s.walks = true;
        }
        s.deathTime = 0.0F;                                                    // ajoelha, não tomba de lado
    }

    @Override
    public void submit(VoidKnightModel.State s, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        model = bodies[s.phase - 1];
        super.submit(s, stack, out, camera);
    }

    @Override
    public Identifier getTextureLocation(VoidKnightModel.State s) {
        return TEX[s.phase - 1];
    }

    @Override
    protected AABB getBoundingBoxForCulling(VoidKnight e, float partial) {
        return super.getBoundingBoxForCulling(e, partial).inflate(2.5D);
    }
}
