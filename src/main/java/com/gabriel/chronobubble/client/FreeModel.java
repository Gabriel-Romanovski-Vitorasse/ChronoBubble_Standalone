package com.gabriel.chronobubble.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Modelo de peças livres (8 cantos cada, que afinam e curvam) com juntas e poses-chave, exportado por
 * tools/models/make_grimoire_demon.py. Não usa ModelPart, que só faz caixas. Medidas em pixels, y para cima, frente
 * para -z.
 */
final class FreeModel {
    /** Uma face: os 4 cantos, a normal, a cor e se brilha. */
    private record Face(float[] p, float nx, float ny, float nz, int argb, boolean glow) {
    }

    private static final class Joint {
        final float[] at;
        final List<Face> faces;
        final List<String> children = new ArrayList<>();

        Joint(float[] at, List<Face> faces) {
            this.at = at;
            this.faces = faces;
        }
    }

    record Key(int tick, Map<String, float[]> pose) {
    }

    /** Desenha o que o jogador segura, já no lugar da junta. */
    interface Held {
        void submit(PoseStack stack);
    }

    private static final int[][] SIDES = { { 0, 1, 3, 2 }, { 4, 6, 7, 5 }, { 0, 4, 5, 1 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 5, 7, 3 } };
    private static final float[] REST = { 0, 0, 0 };

    private final Map<String, Joint> joints = new LinkedHashMap<>();
    private final List<String> roots = new ArrayList<>();
    private final Map<String, List<Key>> anims = new HashMap<>();
    private final List<Face> small;

    FreeModel(String name) {
        JsonObject data = BoxModels.read(name), pieces = data.getAsJsonObject("pieces");
        for (JsonElement e : data.getAsJsonArray("joints")) {
            JsonArray j = e.getAsJsonArray();
            String id = j.get(0).getAsString(), up = j.get(2).getAsString();
            joints.put(id, new Joint(BoxModels.floats(j.get(1)), pieces.has(id) ? faces(pieces.getAsJsonArray(id)) : List.of()));
            if (up.isEmpty()) roots.add(id);
            else joints.get(up).children.add(id);
        }
        small = faces(data.getAsJsonArray("small"));
        for (var a : data.getAsJsonObject("anims").entrySet()) {
            List<Key> keys = new ArrayList<>();
            for (JsonElement e : a.getValue().getAsJsonArray()) {
                Map<String, float[]> pose = new HashMap<>();
                for (var q : e.getAsJsonArray().get(1).getAsJsonObject().entrySet()) pose.put(q.getKey(), BoxModels.floats(q.getValue()));
                keys.add(new Key(e.getAsJsonArray().get(0).getAsInt(), pose));
            }
            anims.put(a.getKey(), keys);
        }
    }

    private static List<Face> faces(JsonArray pieces) {
        List<Face> out = new ArrayList<>();
        for (JsonElement e : pieces) {
            JsonArray a = e.getAsJsonArray();
            float[][] c = new float[8][3];
            float[] mid = new float[3];
            for (int i = 0; i < 24; i++) {
                c[i / 3][i % 3] = a.get(i).getAsFloat();
                mid[i % 3] += c[i / 3][i % 3] / 8.0F;
            }
            int argb = 0xFF000000 | Integer.parseInt(a.get(24).getAsString(), 16);
            for (int[] s : SIDES) face(out, c[s[0]], c[s[1]], c[s[2]], c[s[3]], mid, argb, a.get(25).getAsInt() == 1);
        }
        return out;
    }

    /** Uma face virada para fora da peça. As que não têm área (as pontas) ficam de fora. */
    private static void face(List<Face> out, float[] a, float[] b, float[] c, float[] d, float[] mid, int argb, boolean glow) {
        float ux = c[0] - a[0], uy = c[1] - a[1], uz = c[2] - a[2], vx = d[0] - b[0], vy = d[1] - b[1], vz = d[2] - b[2];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, n = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (n < 1.0E-4F) return;
        boolean out1 = nx * (a[0] + c[0] - 2 * mid[0]) + ny * (a[1] + c[1] - 2 * mid[1]) + nz * (a[2] + c[2] - 2 * mid[2]) >= 0;
        float k = out1 ? 1.0F / n : -1.0F / n;
        float[] p = new float[12];
        float[][] order = out1 ? new float[][] { a, b, c, d } : new float[][] { d, c, b, a };
        for (int i = 0; i < 12; i++) p[i] = order[i / 3][i % 3] / 16.0F;
        out.add(new Face(p, nx * k, ny * k, nz * k, argb, glow));
    }

    // ---------------------------------------------------------------- poses

    /** A pose da animação no tick {@code t}, com a mesma suavização da prévia. */
    Map<String, float[]> pose(String anim, float t) {
        List<Key> keys = anims.get(anim);
        int i = 0;
        while (i + 1 < keys.size() && keys.get(i + 1).tick <= t) i++;
        Key a = keys.get(i), b = keys.get(Math.min(i + 1, keys.size() - 1));
        float f = b.tick > a.tick ? Math.clamp((t - a.tick) / (b.tick - a.tick), 0.0F, 1.0F) : 0.0F;
        return mix(a.pose, b.pose, f * f * (3.0F - 2.0F * f));
    }

    int length(String anim) {
        return anims.get(anim).getLast().tick;
    }

    static Map<String, float[]> mix(Map<String, float[]> a, Map<String, float[]> b, float f) {
        Map<String, float[]> out = new HashMap<>();
        for (var e : a.entrySet()) out.put(e.getKey(), mix(e.getValue(), b.getOrDefault(e.getKey(), REST), f));
        for (var e : b.entrySet()) if (!a.containsKey(e.getKey())) out.put(e.getKey(), mix(REST, e.getValue(), f));
        return out;
    }

    private static float[] mix(float[] a, float[] b, float f) {
        return new float[] { a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f };
    }

    static void turn(Map<String, float[]> pose, String joint, float x, float y, float z) {
        float[] v = pose.getOrDefault(joint, REST);
        pose.put(joint, new float[] { v[0] + x, v[1] + y, v[2] + z });
    }

    // ---------------------------------------------------------------- desenho

    void submit(PoseStack stack, SubmitNodeCollector out, RenderType type, Map<String, float[]> pose, int light, int overlay, Held held) {
        float[] root = pose.getOrDefault("root", REST);
        stack.pushPose();
        stack.translate(root[0] / 16.0F, root[1] / 16.0F, root[2] / 16.0F);
        for (String r : roots) joint(stack, out, type, r, pose, light, overlay, held);
        stack.popPose();
    }

    private void joint(PoseStack stack, SubmitNodeCollector out, RenderType type, String name, Map<String, float[]> pose, int light, int overlay, Held held) {
        Joint j = joints.get(name);
        float[] r = pose.get(name);
        stack.pushPose();
        if (r != null) {
            stack.translate(j.at[0] / 16.0F, j.at[1] / 16.0F, j.at[2] / 16.0F);
            stack.rotate(Axis.ZP.rotationDegrees(r[2]));
            stack.rotate(Axis.YP.rotationDegrees(r[1]));
            stack.rotate(Axis.XP.rotationDegrees(r[0]));
            stack.translate(-j.at[0] / 16.0F, -j.at[1] / 16.0F, -j.at[2] / 16.0F);
        }
        if (!j.faces.isEmpty()) out.submitCustomGeometry(stack, type, (p, buf) -> draw(p, buf, j.faces, light, overlay));
        if (name.equals("weapon") && held != null) {
            stack.pushPose();
            stack.translate(j.at[0] / 16.0F, j.at[1] / 16.0F, j.at[2] / 16.0F);
            held.submit(stack);
            stack.popPose();
        }
        for (String c : j.children) joint(stack, out, type, c, pose, light, overlay, held);
        stack.popPose();
    }

    /** A forma pequena, de depois do contrato (uma peça só, sem juntas). */
    void submitSmall(PoseStack stack, SubmitNodeCollector out, RenderType type, int light, int overlay) {
        out.submitCustomGeometry(stack, type, (p, buf) -> draw(p, buf, small, light, overlay));
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buf, List<Face> faces, int light, int overlay) {
        for (Face f : faces) {
            for (int i = 0; i < 12; i += 3) {
                buf.addVertex(pose, f.p[i], f.p[i + 1], f.p[i + 2]).setColor(f.argb).setUv(0.5F, 0.5F).setOverlay(overlay)
                        .setLight(f.glow ? BubbleRenderer.FULL_BRIGHT : light).setNormal(pose, f.nx, f.ny, f.nz);
            }
        }
    }
}
