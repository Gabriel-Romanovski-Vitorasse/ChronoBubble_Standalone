package com.gabriel.chronobubble.client;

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

/** O que o cliente faz com cada pacote do servidor (efeitos, auras, recargas, sincronizações). */
final class ClientPayloads {
    private ClientPayloads() {
    }

    static void register(RegisterClientPayloadHandlersEvent e) {
            e.register(Payloads.Stasis.TYPE, (p, ctx) -> ClientStasis.set(p.entityId(), p.ticks()));
            e.register(Payloads.Ripple.TYPE, (p, ctx) -> ClientStasis.addRipple(p.entityId(), p.dx(), p.dy(), p.dz()));
            e.register(Payloads.Cooldown.TYPE, (p, ctx) -> CombatBar.cooldown(p.spell(), p.ticks()));
            e.register(Payloads.Sustaining.TYPE, (p, ctx) -> CombatBar.sustaining(p.spell(), p.on()));
            e.register(Payloads.Zone.TYPE, (p, ctx) -> ClientStasis.setZone(p.entityId(), p.on()));
            e.register(Payloads.Aura.TYPE, (p, ctx) -> ClientAuras.set(p.entityId(), p.kind(), p.on(), p.stage()));
            e.register(Payloads.StarFx.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientStarFx.handle(p.kind(), p.id(), p.owner(), p.a(), p.b(), p.color(), p.ticks(), mc.level.getGameTime());
            });
            e.register(Payloads.SpatialFx.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientSpatialFx.handle(p.kind(), p.owner(), p.a(), p.b(), p.ticks(), mc.level.getGameTime());
            });
            e.register(Payloads.ManaCircle.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientManaCircles.handle(p, mc.level.getGameTime());
            });
            e.register(Payloads.ArchivistState.TYPE, (p, ctx) -> ArchivistScreen.receive(p));
            e.register(Payloads.KnightFx.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientKnightFx.handle(p, mc.level.getGameTime());
            });
            e.register(Payloads.SpatialBox.TYPE, (p, ctx) -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (mc.level != null) ClientSpatialFx.handleBox(p.kind(), p.origin(), p.dir(), p.width(), p.height(), p.length(), p.ticks(),
                        mc.level.getGameTime());
            });
            e.register(Payloads.SpatialThird.TYPE, (p, ctx) -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (mc.level != null) ClientHeavenThird.handle(p, mc.level.getGameTime());
            });
            e.register(Payloads.SpatialOrbs.TYPE, (p, ctx) -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (mc.level != null) ClientSpatialOrbs.update(p.swarm(), p.xyz(), mc.level.getGameTime());
            });
            e.register(Payloads.SpatialSeams.TYPE, (p, ctx) -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (mc.level != null) ClientSpatialFx.seams(p.positions(), mc.level.getGameTime());
            });
            e.register(Payloads.SpatialFragments.TYPE, (p, ctx) -> ClientSpatialFx.setFragments(p.entity(), p.count(), p.max()));
            e.register(Payloads.StarSync.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientStarFx.sync(p.ids(), p.placed(), p.max(), p.orbit(), mc.level.getGameTime());
            });
            e.register(Payloads.MatterBlock.TYPE, (p, ctx) -> MatterGolemLayer.remember(p.entityId(), p.block()));
            e.register(Payloads.FrogForm.TYPE, (p, ctx) -> ClientFrogs.set(p.entityId(), p.ticks()));
            e.register(Payloads.Disguise.TYPE, (p, ctx) -> ClientFrogs.setDisguise(p.entityId(), p.mobType()));
            e.register(Payloads.Bolt.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientLightningFx.bolt(p.from(), p.to(), p.seed(), p.width(), mc.level.getGameTime());
            });
            e.register(Payloads.LightningFx.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientLightningFx.handle(p, mc.level.getGameTime());
            });
            e.register(Payloads.LightFx.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientLightFx.add(p.kind(), p.id(), p.at(), p.radius(), p.ticks(), mc.level.getGameTime());
            });
            e.register(Payloads.Ghost.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientShatter.burstAt(p.x(), p.y(), p.z(), p.radius(), mc.level.getGameTime());
            });
            e.register(Payloads.SwordDraw.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientSwordDraw.add(p.entityId(), p.sword(), mc.level.getGameTime());
            });
            e.register(Payloads.Clock.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientClock.add(p.x(), p.y(), p.z(), p.radius(), p.ticks(), p.mode(), p.follow(), mc.level.getGameTime());
            });
            e.register(Payloads.Anastasis.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientTimeArts.anastasis(p.x(), p.y(), p.z(), p.radius(), p.ticks(), mc.level.getGameTime());
            });
    }
}
