package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.client.ClientSpatialFx.Quad;
import com.gabriel.chronobubble.contract.GrimoireDuel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.gabriel.chronobubble.client.ClientSpatialFx.add;
import static com.gabriel.chronobubble.client.ClientSpatialFx.argb;

/**
 * O que a luta do contrato desenha no mundo além dos avisos ({@link ClientKnightFx}): as páginas gigantes em volta da
 * ilha, as espadas da chuva fincadas no chão e a forma pequena entrando no jogador quando a Forma União liga.
 */
final class ClientContractFx {
    /** Quanto dura a forma pequena entrando no jogador. */
    private static final int MERGE = 30;
    private static final int PAGES = 11, INK = 0x2A1A18, RED = 0x8E1C22;
    /** As ilhas ficam de tantos em tantos blocos (GrimoireIsland), com o chão nesta altura. */
    private static final double SPACING = 1024.0D, FLOOR = 64.0D;

    private record Sword(Payloads.KnightFx fx, long born) {
    }

    private record Merge(int player, long born) {
    }

    private static final List<Sword> SWORDS = new ArrayList<>();
    private static final List<Merge> MERGES = new ArrayList<>();

    private ClientContractFx() {
    }

    static void clear() {
        SWORDS.clear();
        MERGES.clear();
    }

    static void clearSwords() {
        SWORDS.clear();
    }

    static void sword(Payloads.KnightFx fx, long now) {
        SWORDS.add(new Sword(fx, now));
    }

    /** A Forma União ligou. Quem acabou de aparecer na vista já estava nela: nada a mostrar. */
    static void union(int player) {
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(player);
        if (e == null || e.tickCount < 40 || ClientAuras.has(player, com.gabriel.chronobubble.AntimagicMagic.AURA_UNION)) return;
        MERGES.add(new Merge(player, mc.level.getGameTime()));
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        SWORDS.removeIf(s -> now - s.born > s.fx.ticks() + s.fx.radius() || now < s.born - 20);
        for (Sword s : SWORDS) {
            float left = s.fx.ticks() - (now - s.born + partial);               // cai nos últimos 4 ticks do aviso
            if (left > 4.0F) continue;
            Vec3 at = s.fx.at().add(0, 1.6D + Math.max(0.0F, left) * 1.1D, 0).subtract(cam);
            stack.pushPose();
            stack.translate(at.x, at.y, at.z);
            stack.rotate(Axis.YP.rotationDegrees(s.fx.width() * 70.0F));
            stack.rotate(Axis.ZP.rotationDegrees(174.0F));
            GrimoireDemonRenderer.sword(stack, out, (int) s.fx.width(), BubbleRenderer.FULL_BRIGHT);
            stack.popPose();
        }
        MERGES.removeIf(m -> now - m.born >= MERGE || now < m.born - 20);
        for (Merge m : MERGES) {
            Entity e = mc.level.getEntity(m.player);
            if (e != null) merge(stack, out, cam, e, Math.max(0.0F, now - m.born + partial), partial);
        }
        if (mc.level.dimension() == GrimoireDuel.INSIDE) pages(stack, out, cam, now + partial);
    }

    /** Aparece à frente e ao lado, ri um pouco e entra no peito. */
    private static void merge(PoseStack stack, SubmitNodeCollector out, Vec3 cam, Entity e, float t, float partial) {
        double yaw = Math.toRadians(e.getViewYRot(partial));
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        float in = Math.clamp((t - 18.0F) / (MERGE - 18.0F), 0.0F, 1.0F), grow = Math.min(1.0F, t / 5.0F) * (1.0F - 0.8F * in);
        in = in * in;
        Vec3 at = e.getPosition(partial).add(fwd.scale(1.5D * (1.0D - in))).add(right.scale(0.8D * (1.0D - in)))
                .add(0, 0.95D + 0.08D * Math.sin(t * 0.4D), 0).subtract(cam);
        float k = grow * GrimoireDemonRenderer.SMALL;
        stack.pushPose();
        stack.translate(at.x, at.y, at.z);
        stack.rotate(Axis.YP.rotationDegrees((float) -Math.toDegrees(yaw)));     // de frente para o jogador
        stack.scale(k, k, k);
        GrimoireDemonRenderer.MODEL.submitSmall(stack, out, GrimoireDemonRenderer.TYPE, BubbleRenderer.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }

    /** Páginas de pé em volta da ilha, girando bem devagar, com linhas de tinta e uma linha vermelha. */
    private static void pages(PoseStack stack, SubmitNodeCollector out, Vec3 cam, float time) {
        Vec3 c = new Vec3(Math.round(cam.x / SPACING) * SPACING + 0.5D, FLOOR, 0.5D);
        if (cam.distanceToSqr(c) > 200.0D * 200.0D) return;
        List<Quad> quads = new ArrayList<>();
        for (int i = 0; i < PAGES; i++) {
            double a = i * Math.PI * 2 / PAGES + time * 0.0006D, r = 34.0D + 5.0D * (i % 3), lift = 4.0D * Math.sin(i * 2.1D) + 0.6D * Math.sin(time * 0.02D + i);
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a)), side = new Vec3(-Math.sin(a), 0.10D * Math.sin(i * 1.7D), Math.cos(a)).normalize();
            Vec3 up = new Vec3(-dir.x * 0.22D, 1.0D, -dir.z * 0.22D).normalize(), mid = c.add(dir.scale(r)).add(0, 9.0D + lift, 0);
            double w = 6.5D, h = 9.5D;
            sheet(quads, mid, side, up, -w, w, -h, h, argb(255, (i & 1) == 0 ? 0xCDB890 : 0xBFA97F), cam);
            Vec3 near = mid.subtract(dir.scale(0.08D));
            for (int l = 0; l < 9; l++) {
                double y = h - 2.2D - l * 1.8D, end = w - 1.2D - 3.0D * ((i * 5 + l * 7) % 4) / 4.0D;
                sheet(quads, near, side, up, -w + 1.2D, end, y - 0.16D, y + 0.16D, argb(220, l == (i * 3) % 9 ? RED : INK), cam);
            }
        }
        ClientSpatialFx.flush(stack, out, cam, quads);
    }

    private static void sheet(List<Quad> quads, Vec3 mid, Vec3 side, Vec3 up, double x0, double x1, double y0, double y1, int color, Vec3 cam) {
        add(quads, mid.add(side.scale(x0)).add(up.scale(y0)), mid.add(side.scale(x1)).add(up.scale(y0)), mid.add(side.scale(x1)).add(up.scale(y1)),
                mid.add(side.scale(x0)).add(up.scale(y1)), color, cam);
    }
}
