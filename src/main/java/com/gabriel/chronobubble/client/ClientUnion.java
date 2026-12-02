package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.AntimagicMagic;
import com.gabriel.chronobubble.AntimagicSwordItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Forma União: as duas espadas que não estão nas mãos giram em volta do mago, em pé, na altura do peito. */
final class ClientUnion {
    private static final ItemStackRenderState ITEM = new ItemStackRenderState();

    private ClientUnion() {
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.isInvisible() || !ClientAuras.has(p.getId(), AntimagicMagic.AURA_UNION)) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;   // em 1ª pessoa tamparia a tela
            Vec3 pos = p.getPosition(partial);
            float time = p.tickCount + partial;
            int i = 0;
            for (AntimagicSwordItem sw : AntimagicMagic.orbiting(p)) {
                double a = time * 0.06D + i * Math.PI;
                i++;
                stack.pushPose();
                stack.translate(pos.x - cam.x + Math.cos(a) * 1.3D, pos.y - cam.y + 1.1D + Math.sin(time * 0.1D + i) * 0.08D,
                        pos.z - cam.z + Math.sin(a) * 1.3D);
                stack.rotate(Axis.YP.rotationDegrees((float) Math.toDegrees(-a)));
                stack.rotate(Axis.ZP.rotationDegrees(180.0F));                         // ponta para baixo, como guardadas
                stack.scale(0.4F, 0.4F, 0.4F);
                mc.getItemModelResolver().updateForTopItem(ITEM, new ItemStack(sw), ItemDisplayContext.NONE, mc.level, null, 0);
                ITEM.submit(stack, out, BubbleRenderer.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
                stack.popPose();
            }
        }
    }
}
