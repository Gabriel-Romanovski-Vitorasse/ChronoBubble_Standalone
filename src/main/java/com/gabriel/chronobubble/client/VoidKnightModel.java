package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * O corpo do Cavaleiro do Vazio: um modelo por fase, com as mesmas juntas, e as animações por quadros-chave. Tudo vem de
 * {@code boss/void_knight.json}, escrito por tools/models/make_void_knight.py.
 */
final class VoidKnightModel extends EntityModel<VoidKnightModel.State> {
    static final class State extends LivingEntityRenderState {
        int phase = 1;
        String anim = "GUARD";
        /** Tempo da animação, em ticks. */
        float time;
        boolean walks;
    }

    /** Um quadro: em que tick e, por parte, os três ângulos em radianos (em "root", o deslocamento em pixels). */
    private record Key(float at, Map<String, float[]> pose) {
    }

    private static final float[] ZERO = new float[3];
    private static JsonObject json;
    private static Map<String, List<Key>> anims;

    private final Map<String, ModelPart> parts = new HashMap<>();
    private final ModelPart hips;

    VoidKnightModel(ModelPart root, int phase) {
        super(root);
        for (JsonElement e : groups(phase)) {
            JsonObject g = e.getAsJsonObject();
            String name = g.get("name").getAsString();
            ModelPart up = g.get("parent").isJsonNull() ? root : parts.get(g.get("parent").getAsString());
            parts.put(name, up.getChild(name));
        }
        hips = parts.get("hips");
    }

    static ModelLayerLocation layer(int phase) {
        return new ModelLayerLocation(ChronoBubble.id("void_knight_" + phase), "main");
    }

    private static JsonObject json() {
        if (json == null) {
            try (InputStream in = VoidKnightModel.class.getResourceAsStream("/assets/chrono_bubble/boss/void_knight.json")) {
                if (in == null) throw new IllegalStateException("faltando boss/void_knight.json");
                json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new IllegalStateException("não deu para ler boss/void_knight.json", e);
            }
        }
        return json;
    }

    private static JsonArray groups(int phase) {
        return json().getAsJsonArray("phases").get(phase - 1).getAsJsonArray();
    }

    private static float[] floats(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new float[] { a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat() };
    }

    static LayerDefinition createLayer(int phase) {
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> made = new HashMap<>();
        for (JsonElement e : groups(phase)) {
            JsonObject g = e.getAsJsonObject();
            CubeListBuilder cubes = CubeListBuilder.create();
            List<JsonObject> turned = new ArrayList<>();
            for (JsonElement be : g.getAsJsonArray("boxes")) {
                JsonObject b = be.getAsJsonObject();
                if (b.has("rot")) turned.add(b);
                else box(cubes, b);
            }
            float[] at = floats(g.get("pivot"));
            PartDefinition up = g.get("parent").isJsonNull() ? mesh.getRoot() : made.get(g.get("parent").getAsString());
            PartDefinition part = up.addOrReplaceChild(g.get("name").getAsString(), cubes, PartPose.offset(at[0], at[1], at[2]));
            made.put(g.get("name").getAsString(), part);
            for (int i = 0; i < turned.size(); i++) {
                float[] o = floats(turned.get(i).get("pivot")), r = floats(turned.get(i).get("rot"));
                part.addOrReplaceChild("box_" + i, box(CubeListBuilder.create(), turned.get(i)),
                        PartPose.offsetAndRotation(o[0], o[1], o[2], r[0] * Mth.DEG_TO_RAD, r[1] * Mth.DEG_TO_RAD, r[2] * Mth.DEG_TO_RAD));
            }
        }
        int size = json().get("texture_size").getAsInt();
        return LayerDefinition.create(mesh, size, size);
    }

    private static CubeListBuilder box(CubeListBuilder cubes, JsonObject b) {
        JsonArray uv = b.getAsJsonArray("uv");
        float[] f = floats(b.get("from")), s = floats(b.get("size"));
        return cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).addBox(f[0], f[1], f[2], s[0], s[1], s[2]);
    }

    private static List<Key> anim(String name) {
        if (anims == null) {
            Map<String, List<Key>> all = new HashMap<>();
            for (var e : json().getAsJsonObject("anims").entrySet()) {
                List<Key> keys = new ArrayList<>();
                for (JsonElement ke : e.getValue().getAsJsonArray()) {
                    Map<String, float[]> pose = new HashMap<>();
                    for (var p : ke.getAsJsonObject().entrySet()) {
                        if (p.getKey().equals("t")) continue;
                        float[] v = floats(p.getValue());
                        if (!p.getKey().equals("root")) for (int i = 0; i < 3; i++) v[i] *= Mth.DEG_TO_RAD;
                        pose.put(p.getKey(), v);
                    }
                    keys.add(new Key(ke.getAsJsonObject().get("t").getAsFloat(), pose));
                }
                all.put(e.getKey(), keys);
            }
            anims = all;
        }
        return anims.getOrDefault(name, anims.get("GUARD"));
    }

    @Override
    public void setupAnim(State s) {
        super.setupAnim(s);
        List<Key> keys = anim(s.anim);
        int i = 0;
        while (i + 1 < keys.size() && keys.get(i + 1).at <= s.time) i++;
        Key a = keys.get(i), b = keys.get(Math.min(i + 1, keys.size() - 1));
        float k = b.at > a.at ? Mth.clamp((s.time - a.at) / (b.at - a.at), 0.0F, 1.0F) : 0.0F;
        k = k * k * (3.0F - 2.0F * k);
        for (Map.Entry<String, ModelPart> e : parts.entrySet()) {
            float[] u = a.pose.getOrDefault(e.getKey(), ZERO), v = b.pose.getOrDefault(e.getKey(), ZERO);
            ModelPart p = e.getValue();
            p.xRot = Mth.lerp(k, u[0], v[0]);
            p.yRot = Mth.lerp(k, u[1], v[1]);
            p.zRot = Mth.lerp(k, u[2], v[2]);
        }
        float[] u = a.pose.getOrDefault("root", ZERO), v = b.pose.getOrDefault("root", ZERO);
        hips.x += Mth.lerp(k, u[0], v[0]);
        hips.y += Mth.lerp(k, u[1], v[1]);
        hips.z += Mth.lerp(k, u[2], v[2]);
        float breath = Mth.sin(s.ageInTicks * 0.07F);
        parts.get("torso").xRot += breath * 0.015F;
        parts.get("cape").xRot -= 0.03F + breath * 0.03F;
        parts.get("shards").yRot = s.ageInTicks * 0.03F;
        if (s.walks) {
            float w = s.walkAnimationPos * 0.45F, amount = Math.min(1.0F, s.walkAnimationSpeed * 1.6F);
            parts.get("leg_r").xRot += Mth.cos(w) * 0.55F * amount;
            parts.get("leg_l").xRot -= Mth.cos(w) * 0.55F * amount;
            parts.get("shin_r").xRot += Math.max(0.0F, Mth.sin(w)) * 0.7F * amount;
            parts.get("shin_l").xRot += Math.max(0.0F, -Mth.sin(w)) * 0.7F * amount;
            parts.get("cape").xRot -= 0.25F * amount;
            hips.y += Math.abs(Mth.sin(w)) * 0.8F * amount;
        }
    }
}
