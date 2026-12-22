package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.dungeon.Archivist;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.Map;

/** Desenha o Arquivista: ele acompanha quem chega com a cabeça, escreve com a pena, e os livros giram em volta. */
final class ArchivistRenderer extends MobRenderer<Archivist, LivingEntityRenderState, ArchivistRenderer.Model> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ChronoBubble.id("archivist"), "main");
    private static final Identifier TEX = ChronoBubble.id("textures/entity/dungeon/archivist.png");
    private static final RenderType GLOW = RenderTypes.eyes(ChronoBubble.id("textures/entity/dungeon/archivist_glow.png"));
    private static JsonObject json;

    static final class Model extends EntityModel<LivingEntityRenderState> {
        private final ModelPart head, right, left, books;

        Model(ModelPart root) {
            super(root);
            Map<String, ModelPart> parts = BoxModels.parts(root, json().getAsJsonArray("parts"));
            head = parts.get("head");
            right = parts.get("arm_r");
            left = parts.get("arm_l");
            books = parts.get("books");
        }

        @Override
        public void setupAnim(LivingEntityRenderState s) {
            super.setupAnim(s);
            float t = s.ageInTicks;
            head.yRot = Mth.clamp(s.yRot, -50.0F, 50.0F) * Mth.DEG_TO_RAD;
            head.xRot = Mth.clamp(s.xRot, -20.0F, 20.0F) * Mth.DEG_TO_RAD;
            right.xRot = Mth.sin(t * 0.35F) * 0.03F;                            // a pena risca a página
            right.yRot = Mth.sin(t * 0.11F) * 0.08F;
            left.xRot = Mth.sin(t * 0.05F) * 0.03F;
            books.yRot = t * 0.015F;
            books.y += Mth.sin(t * 0.06F) * 1.2F;
        }
    }

    ArchivistRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.5F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack stack, SubmitNodeCollector out, int light, LivingEntityRenderState s, float yRot, float xRot) {
                if (!s.isInvisible) out.order(1).submitModel(getParentModel(), s, stack, GLOW, light, OverlayTexture.NO_OVERLAY, s.outlineColor);
            }
        });
    }

    private static JsonObject json() {
        if (json == null) json = BoxModels.read("archivist");
        return json;
    }

    static LayerDefinition createLayer() {
        return BoxModels.layer(json().getAsJsonArray("parts"), json().get("texture_size").getAsInt());
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return TEX;
    }
}
