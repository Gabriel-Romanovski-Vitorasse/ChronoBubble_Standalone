package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Modelo 3D de uma peça do conjunto do Rei Mago (estrela, manto, vestes ou botas). As caixas vêm de
 * {@code assets/chrono_bubble/armor/wizard_king.json} (gerado por tools/models/make_wizard_king.py) e ficam presas nas
 * partes do corpo, então andam, batem e agacham junto com o jogador. A capa do manto ainda levanta quando ele anda.
 */
public final class WizardKingModel extends HumanoidModel<HumanoidRenderState> {
    public static final String[] PIECES = { "star", "robe", "legs", "boots" };
    private static final String JSON = "/assets/chrono_bubble/armor/wizard_king.json";
    /** Garras e grevas de energia do Manto de Raios (mesmo formato; pe\u00e7a "mantle"). */
    static final String MANTLE_JSON = "/assets/chrono_bubble/armor/lightning_mantle.json";
    /** Asas e aur\u00e9ola de luz (pe\u00e7a "light"). */
    static final String WINGS_JSON = "/assets/chrono_bubble/armor/light_wings.json";
    private static final Map<String, WizardKingModel> BAKED = new HashMap<>();
    private static final Map<String, JsonObject> DATA = new HashMap<>();

    private final ModelPart cape;
    /** Asas e aur\u00e9ola (s\u00f3 no modelo das asas de luz). */
    private final ModelPart wingRight, wingLeft, halo;

    private WizardKingModel(ModelPart root) {
        super(root);
        ModelPart body = root.getChild("body");
        this.cape = body.hasChild("cape") ? body.getChild("cape") : null;
        this.wingRight = body.hasChild("wing_right") ? body.getChild("wing_right") : null;
        this.wingLeft = body.hasChild("wing_left") ? body.getChild("wing_left") : null;
        ModelPart head = root.getChild("head");
        this.halo = head.hasChild("halo") ? head.getChild("halo") : null;
    }

    @Override
    public void setupAnim(HumanoidRenderState state) {
        super.setupAnim(state);
        if (wingRight != null && wingLeft != null) {
            // parado: as asas "respiram" devagar; no ar: batem r\u00e1pido e mais abertas
            Float air = state.getRenderData(LightWingsLayer.FLAP);
            float flying = air == null ? 0.0F : air;
            float t = state.ageInTicks;
            float swing = (1.0F - flying) * (0.08F * Mth.sin(t * 0.1F)) + flying * (0.45F * Mth.sin(t * 0.55F));
            float open = 0.12F + flying * 0.15F;
            wingRight.yRot = -(open + swing);
            wingLeft.yRot = open + swing;
            wingRight.zRot = flying * 0.1F * Mth.sin(t * 0.55F);
            wingLeft.zRot = -wingRight.zRot;
        }
        if (halo != null) {
            halo.yRot = state.ageInTicks * 0.04F;                              // gira devagar
            halo.y += 0.4F * Mth.sin(state.ageInTicks * 0.08F);                 // e flutua
        }
        if (cape != null) {
            // levanta pouco ao andar (no m\u00e1ximo ~20\u00b0), balan\u00e7a de leve com os passos e com o tempo, e afasta das
            // pernas ao agachar
            float walk = Math.min(1.0F, state.walkAnimationSpeed);
            cape.xRot += walk * 0.35F
                    + Mth.sin(state.walkAnimationPos * 0.6662F) * 0.06F * walk
                    + Mth.sin(state.ageInTicks * 0.08F) * 0.02F
                    + (state.isCrouching ? 0.25F : 0.0F);
            cape.zRot = Mth.sin(state.walkAnimationPos * 0.3331F) * 0.04F * walk;
        }
    }

    static ModelLayerLocation layer(String piece) {
        return new ModelLayerLocation(ChronoBubble.id("wizard_king"), piece);
    }

    static final ModelLayerLocation MANTLE_LAYER = new ModelLayerLocation(ChronoBubble.id("lightning_mantle"), "main");
    static final ModelLayerLocation WINGS_LAYER = new ModelLayerLocation(ChronoBubble.id("light_wings"), "main");

    /** O modelo das asas e da aur\u00e9ola de luz (montado na primeira vez). */
    static WizardKingModel wings() {
        return BAKED.computeIfAbsent("#wings", p -> new WizardKingModel(Minecraft.getInstance().getEntityModels().bakeLayer(WINGS_LAYER)));
    }

    /** O modelo do Manto de Raios (montado na primeira vez). */
    static WizardKingModel mantle() {
        return BAKED.computeIfAbsent("#mantle", p -> new WizardKingModel(Minecraft.getInstance().getEntityModels().bakeLayer(MANTLE_LAYER)));
    }

    /** O modelo pronto de uma peça (montado uma vez, na primeira vez que alguém a veste). */
    static WizardKingModel get(String piece) {
        return BAKED.computeIfAbsent(piece, p -> new WizardKingModel(Minecraft.getInstance().getEntityModels().bakeLayer(layer(p))));
    }

    static void clearCache() {
        BAKED.clear();
    }

    private static JsonObject data(String path) {
        return DATA.computeIfAbsent(path, p -> {
            try (InputStream in = WizardKingModel.class.getResourceAsStream(p)) {
                if (in == null) throw new IllegalStateException("faltando " + p);
                return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new IllegalStateException("não deu para ler " + p, e);
            }
        });
    }

    private static float f(JsonArray a, int i) {
        return a.get(i).getAsFloat();
    }

    /** Monta a definição do modelo de uma peça a partir do JSON. */
    static LayerDefinition createLayer(String piece) {
        return createLayer(JSON, piece);
    }

    /** Monta a defini\u00e7\u00e3o de uma pe\u00e7a de qualquer JSON nesse formato. */
    static LayerDefinition createLayer(String path, String piece) {
        JsonObject json = data(path);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, PartDefinition> parts = new HashMap<>();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        parts.put("head", head);
        parts.put("body", root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO));
        parts.put("right_arm", root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F)));
        parts.put("left_arm", root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F)));
        parts.put("right_leg", root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F)));
        parts.put("left_leg", root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F)));

        JsonArray groups = json.getAsJsonObject("pieces").getAsJsonArray(piece);
        int index = 0;
        for (JsonElement ge : groups) {
            JsonObject g = ge.getAsJsonObject();
            CubeListBuilder cubes = CubeListBuilder.create();
            for (JsonElement be : g.getAsJsonArray("boxes")) {
                JsonObject b = be.getAsJsonObject();
                JsonArray uv = b.getAsJsonArray("uv"), from = b.getAsJsonArray("from"), size = b.getAsJsonArray("size");
                cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt())
                        .mirror(b.get("mirror").getAsBoolean())
                        .addBox(f(from, 0), f(from, 1), f(from, 2), f(size, 0), f(size, 1), f(size, 2),
                                new CubeDeformation(b.get("inflate").getAsFloat()));
            }
            JsonArray pivot = g.getAsJsonArray("pivot"), rot = g.getAsJsonArray("rotation");
            String name = g.has("name") && !g.get("name").isJsonNull() ? g.get("name").getAsString() : "part_" + index;
            PartDefinition child = parts.get(g.get("parent").getAsString()).addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(
                    f(pivot, 0), f(pivot, 1), f(pivot, 2),
                    f(rot, 0) * Mth.DEG_TO_RAD, f(rot, 1) * Mth.DEG_TO_RAD, f(rot, 2) * Mth.DEG_TO_RAD));
            parts.putIfAbsent(name, child);                                // um grupo com nome pode segurar os pr\u00f3ximos
            index++;
        }
        JsonArray tex = json.getAsJsonArray("texture_size");
        return LayerDefinition.create(mesh, tex.get(0).getAsInt(), tex.get(1).getAsInt());
    }
}
