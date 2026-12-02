package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.AntimagicMagic;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * A espada da Antimagia saindo do Grimório Negro: o livro aparece aberto no chão, na frente do mago, e a espada sobe de
 * dentro dele com o cabo para cima (como se fosse puxada); no fim ela vai para a mão (o servidor entrega no mesmo
 * tick, {@link AntimagicMagic#DRAW_TICKS}) e o livro fecha e some.
 */
final class ClientSwordDraw {
    private static final List<Draw> DRAWS = new ArrayList<>();
    private static final ItemStackRenderState ITEM = new ItemStackRenderState();
    private static final float SCALE = 0.62F;

    private record Draw(int entityId, int sword, long start) {
    }

    private ClientSwordDraw() {
    }

    static void add(int entityId, int sword, long now) {
        DRAWS.removeIf(d -> d.entityId == entityId);
        DRAWS.add(new Draw(entityId, sword, now));
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float total = AntimagicMagic.DRAW_TICKS + 4;
        for (Iterator<Draw> it = DRAWS.iterator(); it.hasNext(); ) {
            Draw d = it.next();
            float age = now - d.start + partial;
            Entity e = mc.level.getEntity(d.entityId);
            if (e == null || age > total || age < -20) {
                it.remove();
                continue;
            }
            Vec3 book = AntimagicMagic.bookPos(e);
            float yaw = e.getYRot();
            stack.pushPose();
            stack.translate(book.x - cam.x, book.y - cam.y, book.z - cam.z);
            stack.rotate(Axis.YP.rotationDegrees(-yaw));
            // o livro: cresce, abre deitado e no fim fecha e encolhe
            float grow = Math.min(1.0F, age / 3.0F) * Math.min(1.0F, (total - age) / 3.0F);
            float open = Math.min(1.0F, age / 4.0F) * Math.min(1.0F, (total - age) / 4.0F);
            if (grow > 0.01F) {
                stack.pushPose();
                stack.translate(0.0F, 0.1F, 0.0F);
                stack.rotate(Axis.YP.rotationDegrees(90.0F));
                stack.rotate(Axis.ZP.rotationDegrees(88.0F));                 // deitado, com as páginas para cima
                stack.scale(0.9F * grow, 0.9F * grow, 0.9F * grow);
                var model = GrimoireRenderer.book(mc);
                var state = net.minecraft.client.model.object.book.BookModel.State.forAnimation(age, 0.3F, 0.7F, open);
                out.submitModel(model, state, stack, GrimoireRenderer.BLACK_BOOK_TYPE, BubbleRenderer.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, -1, null, 0);
                stack.popPose();
            }
            // a espada: sobe de dentro do livro com o cabo para cima, e no fim encolhe indo para a mão
            float rise = Math.min(1.0F, Math.max(0.0F, (age - 2.0F) / (AntimagicMagic.DRAW_TICKS - 4.0F)));
            rise = 1.0F - (1.0F - rise) * (1.0F - rise);
            float leave = Math.max(0.0F, (age - AntimagicMagic.DRAW_TICKS + 2.0F) / 4.0F);
            if (leave < 1.0F) {
                float half = 1.44F * SCALE;                                  // meio comprimento da espada (blocos)
                stack.pushPose();
                stack.translate(0.0F, -half - 0.1F + rise * (2.0F * half + 0.25F) + leave * 0.6F, 0.0F);
                stack.rotate(Axis.ZP.rotationDegrees(180.0F));               // cabo para cima
                float s = SCALE * (1.0F - leave);
                stack.scale(s, s, s);
                ItemStack sword = new ItemStack(swordItem(d.sword));
                mc.getItemModelResolver().updateForTopItem(ITEM, sword, ItemDisplayContext.NONE, mc.level, null, 0);
                ITEM.submit(stack, out, BubbleRenderer.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
                stack.popPose();
            }
            stack.popPose();
        }
    }

    private static net.minecraft.world.item.Item swordItem(int sword) {
        return switch (sword) {
            case AntimagicMagic.SLAYER -> com.gabriel.chronobubble.ChronoBubble.DEMON_SLAYER_SWORD.get();
            case AntimagicMagic.DWELLER -> com.gabriel.chronobubble.ChronoBubble.DEMON_DWELLER_SWORD.get();
            case AntimagicMagic.DESTROYER -> com.gabriel.chronobubble.ChronoBubble.DEMON_DESTROYER_SWORD.get();
            default -> com.gabriel.chronobubble.ChronoBubble.DEMON_SLASHER_KATANA.get();
        };
    }

    static void clear() {
        DRAWS.clear();
    }
}
