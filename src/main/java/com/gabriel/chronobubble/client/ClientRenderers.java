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

/** Renderizadores, camadas do jogador, modelos do conjunto do Rei Mago e estados de desenho. */
final class ClientRenderers {
    private ClientRenderers() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                {
                    // o raio do jogo que a magia chama (som, clarão, para-raios) não aparece: o nosso é desenhado no lugar
                    e.registerEntityRenderer(net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT, c -> new net.minecraft.client.renderer.entity.LightningBoltRenderer(c) {
                        @Override
                        public boolean shouldRender(net.minecraft.world.entity.LightningBolt b, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z, float partial) {
                            return !ClientLightningFx.drew(b.position()) && super.shouldRender(b, f, x, y, z, partial);
                        }
                    });
                    e.registerEntityRenderer(ChronoBubble.STASIS_ORB.get(), StasisOrbRenderer::new);
                    e.registerEntityRenderer(ChronoBubble.LIGHT_SWORD_ENTITY.get(), LightSwordRenderer::new);
                    DungeonRenderers.register(e);
                    e.registerEntityRenderer(com.gabriel.chronobubble.dungeon.DungeonContent.VOID_KNIGHT.get(), VoidKnightRenderer::new);
                    e.registerEntityRenderer(com.gabriel.chronobubble.dungeon.DungeonContent.ARCHIVIST.get(), ArchivistRenderer::new);
                    e.registerEntityRenderer(com.gabriel.chronobubble.contract.ContractContent.GRIMOIRE_DEMON.get(), GrimoireDemonRenderer::new);
                });
        // conjunto do Rei Mago em 3D: um modelo pr\u00f3prio para cada pe\u00e7a, no lugar do modelo normal de armadura
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> {
            for (String piece : WizardKingModel.PIECES) e.registerLayerDefinition(WizardKingModel.layer(piece), () -> WizardKingModel.createLayer(piece));
            e.registerLayerDefinition(ArchivistRenderer.LAYER, ArchivistRenderer::createLayer);
            for (int i = 1; i <= 3; i++) {
                int phase = i;
                e.registerLayerDefinition(VoidKnightModel.layer(phase), () -> VoidKnightModel.createLayer(phase));
            }
            e.registerLayerDefinition(WizardKingModel.MANTLE_LAYER, () -> WizardKingModel.createLayer(WizardKingModel.MANTLE_JSON, "mantle"));
            e.registerLayerDefinition(WizardKingModel.WINGS_LAYER, () -> WizardKingModel.createLayer(WizardKingModel.WINGS_JSON, "light"));
        });
        // Manto de Raios: uma camada a mais no desenho do jogador, e a marca de "ligado" no estado de desenho dele
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> {
            // golem de ferro (o do jogo ou o de outro mod): uma camada pinta o Golem de Mat\u00e9ria com a textura do bloco
            if (e.getRenderer(net.minecraft.world.entity.EntityTypes.IRON_GOLEM) instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?, ?> golem) {
                @SuppressWarnings({"unchecked", "rawtypes"})
                net.minecraft.client.renderer.entity.LivingEntityRenderer raw = golem;
                raw.addLayer(new MatterGolemLayer(raw));
                ChronoBubble.LOGGER.info("[golem] camada adicionada ao desenho do golem de ferro ({})", golem.getClass().getName());
            } else {
                ChronoBubble.LOGGER.warn("[golem] o desenho do golem de ferro n\u00e3o \u00e9 de entidade viva: {}",
                        e.getRenderer(net.minecraft.world.entity.EntityTypes.IRON_GOLEM));
            }
            for (var skin : e.getSkins()) {
                net.minecraft.client.renderer.entity.player.AvatarRenderer<net.minecraft.client.player.AbstractClientPlayer> r = e.getPlayerRenderer(skin);
                if (r != null) {
                    r.addLayer(new MantleLayer(r));
                    r.addLayer(new LightWingsLayer(r));
                    r.addLayer(new SheathLayer(r));
                    r.addLayer(new BlackFormLayer(r));
                    r.addLayer(new UnionLayer(r));
                }
            }
        });
        // Golem de Mat\u00e9ria: de que bloco ele \u00e9 (vale para qualquer desenho de entidade viva, inclusive o de outro mod)
        modBus.addListener((net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent e) ->
                e.registerEntityModifier(new com.google.common.reflect.TypeToken<net.minecraft.client.renderer.entity.LivingEntityRenderer<
                        net.minecraft.world.entity.LivingEntity, net.minecraft.client.renderer.entity.state.LivingEntityRenderState, ?>>() {
                }, (entity, state) -> {
                    if (entity instanceof net.minecraft.world.entity.animal.golem.IronGolem golem) {
                        state.setRenderData(MatterGolemLayer.BLOCK, MatterGolemLayer.blockOf(golem));
                    }
                }));
        modBus.addListener((net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent e) ->
                e.registerAvatarEntityModifier(new net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier() {
                    @Override
                    public <T extends net.minecraft.world.entity.Avatar & net.minecraft.client.entity.ClientAvatarEntity> void accept(T avatar,
                            net.minecraft.client.renderer.entity.state.AvatarRenderState state) {
                        state.setRenderData(MantleLayer.ON, ClientAuras.has(avatar.getId(), 0));
                        boolean wings = ClientAuras.has(avatar.getId(), 2);
                        state.setRenderData(LightWingsLayer.ON, wings);
                        state.setRenderData(LightWingsLayer.FLAP, wings && !avatar.onGround() ? 1.0F : 0.0F);
                        state.setRenderData(SheathLayer.SCABBARD, ClientAuras.has(avatar.getId(), 3));
                        state.setRenderData(BlackFormLayer.ON, ClientAuras.has(avatar.getId(), com.gabriel.chronobubble.AntimagicMagic.AURA_BLACK_FORM));
                        boolean union = ClientAuras.has(avatar.getId(), com.gabriel.chronobubble.AntimagicMagic.AURA_UNION);
                        state.setRenderData(UnionLayer.ON, union);
                        state.setRenderData(UnionLayer.FLAP, union && !avatar.onGround() ? 1.0F : 0.0F);
                        state.setRenderData(SheathLayer.SHEATHING, ClientAuras.has(avatar.getId(), 4) ? ClientAuras.sheathing(avatar.getId()) : -1);
                        float sheath = SheathPose.progress(state);
                        if (sheath >= 0 && state.mainArm == net.minecraft.world.entity.HumanoidArm.RIGHT) {   // gesto de guardar a katana
                            state.rightArmPose = SheathPose.PROXY.getValue();
                            if (sheath >= SheathPose.GRAB && state.rightHandItemStack.is(ChronoBubble.LIGHT_BLADE.get())) {
                                state.rightHandItemState.clear();                     // agora ela est\u00e1 na bainha
                            }
                        }
                        state.setRenderData(ClientFrogs.FROG, ClientFrogs.isFrog(avatar.getId()) ? avatar.getId() : null);
                    }
                }));
        modBus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> {
            e.registerItem(ChronoBubbleClient.wizardKing("star"), ChronoBubble.WIZARD_KING_STAR.get());
            e.registerItem(ChronoBubbleClient.wizardKing("robe"), ChronoBubble.WIZARD_KING_ROBE.get());
            e.registerItem(ChronoBubbleClient.wizardKing("legs"), ChronoBubble.WIZARD_KING_LEGGINGS.get());
            e.registerItem(ChronoBubbleClient.wizardKing("boots"), ChronoBubble.WIZARD_KING_BOOTS.get());
        });
    }
}
