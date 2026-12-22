package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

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

    private final Map<String, ModelPart> parts;
    private final ModelPart hips;

    VoidKnightModel(ModelPart root, int phase) {
        super(root);
        parts = BoxModels.parts(root, groups(phase));
        hips = parts.get("hips");
    }

    static ModelLayerLocation layer(int phase) {
        return new ModelLayerLocation(ChronoBubble.id("void_knight_" + phase), "main");
    }

    private static JsonObject json() {
        if (json == null) json = BoxModels.read("void_knight");
        return json;
    }

    private static JsonArray groups(int phase) {
        return json().getAsJsonArray("phases").get(phase - 1).getAsJsonArray();
    }

    static LayerDefinition createLayer(int phase) {
        return BoxModels.layer(groups(phase), json().get("texture_size").getAsInt());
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
                        float[] v = BoxModels.floats(p.getValue());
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
