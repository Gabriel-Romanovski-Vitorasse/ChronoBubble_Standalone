package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.TimeConfig;
import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.TimeData;
import com.gabriel.chronobubble.TimeGrimoire;
import com.gabriel.chronobubble.TimeMagic;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Tudo o que o mod desenha no mundo a cada quadro: bolhas, zona, cacos, grimório, raios, luz e estrelas. */
final class WorldEffects {
    private WorldEffects() {
    }

    /** Zona: fade e faixa da bolha grande; graus por tick que a faixa gira sozinha em volta do jogador. */
    private static final float ZONE_FADE = 0.6F, ZONE_BAND = 0.06F, ZONE_TURN = 0.4F;

    /** Bolhas de todas as entidades congeladas e os cacos das que acabaram. */
    static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        LevelRenderState state = event.getLevelRenderState();
        ClientFrogs.camera = state.cameraRenderState;
        float partial = state.worldPartialTicks;
        Vec3 cam = state.cameraRenderState.pos;
        float camYaw = state.cameraRenderState.yRot;
        PoseStack stack = event.getPoseStack();
        float worldNow = mc.level.getGameTime() + partial;

        for (int id : ClientStasis.frozenIds()) {
            Entity e = mc.level.getEntity(id);
            if (e == null || !ClientStasis.isFrozen(e)) continue;
            float radius = BubbleRenderer.radius(e.getBbWidth(), e.getBbHeight()) * ClientStasis.scale(e, partial);
            if (radius < 0.02F) continue;
            Vec3 pos = e.getPosition(partial);
            float time = e.tickCount + partial;
            stack.pushPose();
            stack.translate(pos.x - cam.x, pos.y + e.getBbHeight() * 0.5D - cam.y, pos.z - cam.z);
            float pulse = 1.0F + 0.015F * (float) Math.sin(time * 0.15F);
            BubbleRenderer.submit(stack, event.getSubmitNodeCollector(), radius * pulse, 1.0F, time, BubbleRenderer.MOB_BAND, id,
                    camYaw, ClientStasis.entryProgress(e, partial), ClientStasis.ripples(e, worldNow), worldNow);
            stack.popPose();
        }
        // zona do tempo: bolha grande e mais apagada em volta de quem a ligou
        for (java.util.Map.Entry<Integer, Long> z : ClientStasis.zones().entrySet()) {
            Entity e = mc.level.getEntity(z.getKey());
            if (e == null) continue;
            float age = mc.level.getGameTime() + partial - z.getValue();
            float entry = com.gabriel.chronobubble.BubbleFx.clamp01(age / com.gabriel.chronobubble.BubbleFx.ENTRY_TICKS);
            float radius = Config.f(TimeConfig.ZONE_RADIUS) * (Config.BUBBLE_ENTRY.get() ? com.gabriel.chronobubble.BubbleFx.easeOutBack(entry) : entry);
            if (radius < 0.05F) continue;
            Vec3 pos = e.getPosition(partial);
            stack.pushPose();
            stack.translate(pos.x - cam.x, pos.y + e.getBbHeight() * 0.5D - cam.y, pos.z - cam.z);
            // a faixa da zona n\u00e3o segue a c\u00e2mera (de dentro, ela ficava sempre cortando a tela): fica presa no mundo
            // e gira sozinha, bem devagar, em volta do jogador
            BubbleRenderer.submit(stack, event.getSubmitNodeCollector(), radius, ZONE_FADE, age, ZONE_BAND, e.getId(),
                    age * ZONE_TURN, Config.BUBBLE_ENTRY.get() ? entry : 1.0F, null, worldNow);
            stack.popPose();
        }
        ClientShatter.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientTimeArts.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientClock.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientSwordDraw.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientUnion.submit(stack, event.getSubmitNodeCollector(), cam, partial);
        GrimoireRenderer.submit(mc, stack, event.getSubmitNodeCollector(), cam, partial);
        ClientLightningFx.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientBolts.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientLightFx.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientStarFx.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientKnightFx.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientContractFx.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientSpatialFx.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
    }
}
