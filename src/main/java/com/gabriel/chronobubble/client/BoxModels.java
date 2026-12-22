package com.gabriel.chronobubble.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lê os modelos de caixas com juntas que os scripts de tools/models exportam em {@code assets/chrono_bubble/boss}. */
final class BoxModels {
    private BoxModels() {
    }

    static JsonObject read(String name) {
        try (InputStream in = BoxModels.class.getResourceAsStream("/assets/chrono_bubble/boss/" + name + ".json")) {
            if (in == null) throw new IllegalStateException("faltando boss/" + name + ".json");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException("não deu para ler boss/" + name + ".json", e);
        }
    }

    static float[] floats(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new float[] { a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat() };
    }

    /** As partes pelo nome (cada uma vem depois da parte de cima dela). */
    static Map<String, ModelPart> parts(ModelPart root, JsonArray groups) {
        Map<String, ModelPart> parts = new HashMap<>();
        for (JsonElement e : groups) {
            JsonObject g = e.getAsJsonObject();
            String name = g.get("name").getAsString();
            ModelPart up = g.get("parent").isJsonNull() ? root : parts.get(g.get("parent").getAsString());
            parts.put(name, up.getChild(name));
        }
        return parts;
    }

    static LayerDefinition layer(JsonArray groups, int size) {
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> made = new HashMap<>();
        for (JsonElement e : groups) {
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
        return LayerDefinition.create(mesh, size, size);
    }

    private static CubeListBuilder box(CubeListBuilder cubes, JsonObject b) {
        JsonArray uv = b.getAsJsonArray("uv");
        float[] f = floats(b.get("from")), s = floats(b.get("size"));
        return cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).addBox(f[0], f[1], f[2], s[0], s[1], s[2]);
    }
}
