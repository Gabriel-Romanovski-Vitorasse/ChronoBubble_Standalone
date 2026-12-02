package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Raios da magia do relâmpago (Descarga, raio em cadeia, rastro do Passo Relâmpago): uma linha em zigue-zague com
 * miolo branco e brilho ciano, sempre virada para a câmera. Ela "treme" (muda o zigue-zague a cada 2 ticks) e some
 * em {@link #LIFE} ticks.
 */
final class ClientBolts {
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(ChronoBubble.id("textures/effect/white.png"));
    private static final float LIFE = 10.0F, BLACK_LIFE = 5.0F;
    private static final List<Bolt> BOLTS = new ArrayList<>();

    /** Um raio; {@code black}: raio negro da Antimagia (miolo negro com brilho vermelho-escuro) e vida mais curta. */
    private record Bolt(Vec3 from, Vec3 to, int seed, float width, long born, boolean black) {
    }

    private ClientBolts() {
    }

    static void add(Vec3 from, Vec3 to, int seed, float width, long now) {
        BOLTS.add(new Bolt(from, to, seed, width, now, false));
    }

    /** Raio negro (Antimagia): some em poucos ticks, com o zigue-zague trocando de forma. */
    static void addBlack(Vec3 from, Vec3 to, int seed, float width, long now) {
        BOLTS.add(new Bolt(from, to, seed, width, now, true));
    }

    static void clear() {
        BOLTS.clear();
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        if (BOLTS.isEmpty()) return;
        float t = now + partial;
        for (Iterator<Bolt> it = BOLTS.iterator(); it.hasNext(); ) {
            Bolt b = it.next();
            float age = t - b.born;
            if (age > (b.black ? BLACK_LIFE : LIFE)) {
                it.remove();
                continue;
            }
            float fade = 1.0F - age / (b.black ? BLACK_LIFE : LIFE);
            List<Vec3> pts = path(b, (int) (age / 2.0F));
            stack.pushPose();
            if (b.black) {
                AfterWater.submit(out, stack, TYPE, (pose, buf) -> {
                    ribbon(pose, buf, pts, cam, b.width * 2.6F, 150, 14, 30, (int) (120 * fade));     // brilho vermelho-escuro
                    ribbon(pose, buf, pts, cam, b.width, 12, 8, 14, (int) (255 * fade));             // miolo negro
                });
                stack.popPose();
                continue;
            }
            AfterWater.submit(out, stack, TYPE, (pose, buf) -> {
                ribbon(pose, buf, pts, cam, b.width * 3.2F, 70, 230, 255, (int) (110 * fade));   // brilho
                ribbon(pose, buf, pts, cam, b.width, 235, 252, 255, (int) (255 * fade));         // miolo
                // um galho pequeno saindo do meio
                if (pts.size() > 4) {
                    Vec3 a = pts.get(pts.size() / 2);
                    Random r = new Random(b.seed * 31L + (long) (age / 2.0F));
                    Vec3 dir = b.to.subtract(b.from).normalize();
                    Vec3 twig = a.add(dir.scale(0.6D)).add((r.nextDouble() - 0.5D) * 0.9D, (r.nextDouble() - 0.5D) * 0.9D, (r.nextDouble() - 0.5D) * 0.9D);
                    ribbon(pose, buf, List.of(a, twig), cam, b.width * 0.6F, 200, 245, 255, (int) (200 * fade));
                }
            });
            stack.popPose();
        }
    }

    /** O zigue-zague: pontos entre {@code from} e {@code to} com desvios aleatórios (fixos por {@code seed} e quadro). */
    private static List<Vec3> path(Bolt b, int frame) {
        Vec3 d = b.to.subtract(b.from);
        double len = d.length();
        int n = Math.max(3, Math.min(24, (int) (len * 1.6D)));
        Random r = new Random(b.seed * 7919L + frame);
        Vec3 dir = d.normalize();
        Vec3 side = Math.abs(dir.y) > 0.9D ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(dir).normalize();
        double amp = Math.min(0.45D, 0.06D + len * 0.03D);
        List<Vec3> pts = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            double f = i / (double) n;
            Vec3 p = b.from.add(d.scale(f));
            if (i > 0 && i < n) p = p.add(side.scale((r.nextDouble() - 0.5D) * 2 * amp)).add(up.scale((r.nextDouble() - 0.5D) * 2 * amp));
            pts.add(p);
        }
        return pts;
    }

    /** Faixa ao longo dos pontos, virada para a câmera. */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buf, List<Vec3> pts, Vec3 cam, float width, int r, int g, int bl, int a) {
        for (int i = 0; i + 1 < pts.size(); i++) {
            Vec3 p0 = pts.get(i), p1 = pts.get(i + 1);
            Vec3 seg = p1.subtract(p0);
            Vec3 toCam = cam.subtract(p0);
            Vec3 off = seg.cross(toCam);
            if (off.lengthSqr() < 1.0E-8D) continue;
            off = off.normalize().scale(width * 0.5D);
            v(buf, pose, p0.add(off).subtract(cam), r, g, bl, a);              // relativo \u00e0 c\u00e2mera: preciso longe da origem
            v(buf, pose, p0.subtract(off).subtract(cam), r, g, bl, a);
            v(buf, pose, p1.subtract(off).subtract(cam), r, g, bl, a);
            v(buf, pose, p1.add(off).subtract(cam), r, g, bl, a);
        }
    }

    private static void v(VertexConsumer buf, PoseStack.Pose pose, Vec3 p, int r, int g, int bl, int a) {
        buf.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, bl, a).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(BubbleRenderer.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
