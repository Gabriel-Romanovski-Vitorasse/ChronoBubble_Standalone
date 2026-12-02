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

/** Entrada do cliente: tecla do Chrono Stasis, HUD de mana e Time, desenho das bolhas e pacotes do servidor. */
@Mod(value = ChronoBubble.MODID, dist = Dist.CLIENT)
public final class ChronoBubbleClient {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(ChronoBubble.id("main"));
    /** Liga e desliga o modo de combate: com ele, as teclas 1 a 5 lan\u00e7am as magias da combat bar. */
    public static final KeyMapping COMBAT_KEY = new KeyMapping("key.chrono_bubble.combat", InputConstants.Type.KEYBOARD,
            InputConstants.KEY_R, CATEGORY);
    /** Abre o menu das magias (descri\u00e7\u00e3o e funcionamento de cada uma). */
    public static final KeyMapping MENU_KEY = new KeyMapping("key.chrono_bubble.menu", InputConstants.Type.KEYBOARD,
            InputConstants.KEY_M, CATEGORY);
    /** Atalhos diretos para cada magia (sem tecla por padr\u00e3o; a combat bar j\u00e1 cobre tudo). */
    /** Chrono Stasis: aperta para armar o soco; com Shift, arremessa a esfera. */
    public static final KeyMapping STASIS_KEY = new KeyMapping("key.chrono_bubble.stasis", InputConstants.Type.KEYBOARD,
            InputConstants.UNKNOWN.getValue(), CATEGORY);

    /** Time Steal: aperta para armar o soco; Shift arremessa a esfera; Alt apodrece o alvo na mira. */
    public static final KeyMapping STEAL_KEY = new KeyMapping("key.chrono_bubble.steal", InputConstants.Type.KEYBOARD,
            InputConstants.UNKNOWN.getValue(), CATEGORY);

    public static final KeyMapping HOP_KEY = new KeyMapping("key.chrono_bubble.hop", InputConstants.Type.KEYBOARD,
            InputConstants.UNKNOWN.getValue(), CATEGORY);
    public static final KeyMapping ZONE_KEY = new KeyMapping("key.chrono_bubble.zone", InputConstants.Type.KEYBOARD,
            InputConstants.UNKNOWN.getValue(), CATEGORY);
    public static final KeyMapping GRIGORA_KEY = new KeyMapping("key.chrono_bubble.grigora", InputConstants.Type.KEYBOARD,
            InputConstants.UNKNOWN.getValue(), CATEGORY);
    /** Zona: raio desenhado (o mesmo da regra do servidor, que vem sincronizado). Fade e faixa da bolha grande. */
    private static final float ZONE_FADE = 0.6F, ZONE_BAND = 0.06F;
    /** Graus por tick que a faixa da zona gira sozinha em volta do jogador. */
    private static final float ZONE_TURN = 0.4F;

    public ChronoBubbleClient(IEventBus modBus) {
        TimeGrimoire.openMenu = ChronoBubbleClient::openMenu;
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(COMBAT_KEY);
            e.register(MENU_KEY);
            e.register(STASIS_KEY);
            e.register(STEAL_KEY);
            e.register(HOP_KEY);
            e.register(ZONE_KEY);
            e.register(GRIGORA_KEY);
        });
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                {
                    e.registerEntityRenderer(ChronoBubble.STASIS_ORB.get(), StasisOrbRenderer::new);
                    e.registerEntityRenderer(ChronoBubble.LIGHT_SWORD_ENTITY.get(), LightSwordRenderer::new);
                    DungeonRenderers.register(e);
                });
        // conjunto do Rei Mago em 3D: um modelo pr\u00f3prio para cada pe\u00e7a, no lugar do modelo normal de armadura
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> {
            for (String piece : WizardKingModel.PIECES) e.registerLayerDefinition(WizardKingModel.layer(piece), () -> WizardKingModel.createLayer(piece));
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
            e.registerItem(wizardKing("star"), ChronoBubble.WIZARD_KING_STAR.get());
            e.registerItem(wizardKing("robe"), ChronoBubble.WIZARD_KING_ROBE.get());
            e.registerItem(wizardKing("legs"), ChronoBubble.WIZARD_KING_LEGGINGS.get());
            e.registerItem(wizardKing("boots"), ChronoBubble.WIZARD_KING_BOOTS.get());
        });
        modBus.addListener((RegisterGuiLayersEvent e) -> {
            e.registerAboveAll(ChronoBubble.id("time_hud"), ChronoBubbleClient::renderHud);
            e.registerAboveAll(ChronoBubble.id("combat_bar"), (g, delta) -> CombatBar.render(g));
        });
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> {
            e.register(Payloads.Stasis.TYPE, (p, ctx) -> ClientStasis.set(p.entityId(), p.ticks()));
            e.register(Payloads.Ripple.TYPE, (p, ctx) -> ClientStasis.addRipple(p.entityId(), p.dx(), p.dy(), p.dz()));
            e.register(Payloads.Cooldown.TYPE, (p, ctx) -> CombatBar.cooldown(p.spell(), p.ticks()));
            e.register(Payloads.Sustaining.TYPE, (p, ctx) -> CombatBar.sustaining(p.spell(), p.on()));
            e.register(Payloads.Zone.TYPE, (p, ctx) -> ClientStasis.setZone(p.entityId(), p.on()));
            e.register(Payloads.Aura.TYPE, (p, ctx) -> ClientAuras.set(p.entityId(), p.kind(), p.on()));
            e.register(Payloads.StarFx.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientStarFx.handle(p.kind(), p.id(), p.owner(), p.a(), p.b(), p.color(), p.ticks(), mc.level.getGameTime());
            });
            e.register(Payloads.StarSync.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientStarFx.sync(p.ids(), p.placed(), p.max(), p.orbit(), mc.level.getGameTime());
            });
            e.register(Payloads.MatterBlock.TYPE, (p, ctx) -> MatterGolemLayer.remember(p.entityId(), p.block()));
            e.register(Payloads.FrogForm.TYPE, (p, ctx) -> ClientFrogs.set(p.entityId(), p.ticks()));
            e.register(Payloads.Disguise.TYPE, (p, ctx) -> ClientFrogs.setDisguise(p.entityId(), p.mobType()));
            e.register(Payloads.Bolt.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientBolts.add(p.from(), p.to(), p.seed(), p.width(), mc.level.getGameTime());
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
        });

        IEventBus game = NeoForge.EVENT_BUS;
        // antes do jogo: o modo de combate "pega" as teclas 1 a 5 para as magias
        // primeira pessoa: quando a m\u00e3o chega na bainha, a katana (e a m\u00e3o) saem da tela
        game.addListener((net.neoforged.neoforge.client.event.RenderHandEvent e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
            int since = ClientAuras.has(mc.player.getId(), 4) ? ClientAuras.sheathing(mc.player.getId()) : -1;
            if (since >= 0 && (since + e.getPartialTick()) / SheathLayer.SHEATH_TICKS >= SheathPose.GRAB
                    && mc.player.getMainHandItem().is(ChronoBubble.LIGHT_BLADE.get())) e.setCanceled(true);
        });
        // um golem que saiu da tela: esquece de que bloco ele era (o n\u00famero dele pode ir para outro golem)
        game.addListener((net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) -> {
            if (e.getLevel().isClientSide()) MatterGolemLayer.forget(e.getEntity().getId());
        });
        game.addListener((ClientTickEvent.Pre e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            while (COMBAT_KEY.consumeClick()) CombatBar.toggle(mc);
            while (MENU_KEY.consumeClick()) openMenu();
            CombatBar.beforeTick(mc, castMode(mc));
            GrimoireRenderer.tick(mc);
            ClientAuras.tick(mc);
            ClientAuras.flight(mc);
            ClientLightFx.slashTick(mc);
            ClientFrogs.tick(mc);
        });
        game.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            int mode = castMode(mc);
            while (STASIS_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.STASIS, mode));
            while (STEAL_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.STEAL, mode));
            while (HOP_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.HOP, mode));
            while (ZONE_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.ZONE, mode));
            while (GRIGORA_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.GRIGORA, mode));
        });
        game.addListener(ChronoBubbleClient::onSubmitGeometry);
        game.addListener(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre.class, ClientFrogs::onRenderLiving);
        game.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientStasis.clear();
            CombatBar.reset();
            GrimoireRenderer.reset();
            ClientBolts.clear();
            ClientLightFx.clear();
            ClientStarFx.clear();
            ClientTimeArts.clear();
            ClientClock.clear();
            ClientSwordDraw.clear();
            ClientAuras.clear();
            MatterGolemLayer.forgetAll();
            ClientFrogs.clear();
        });
        game.addListener((ClientPlayerNetworkEvent.Clone e) -> ClientStasis.clear());
    }

    private static final net.minecraft.resources.Identifier WIZARD_KING_TEX = ChronoBubble.id("textures/entity/equipment/wizard_king_3d.png");

    /** Troca o modelo e a textura da armadura de uma pe\u00e7a do Rei Mago pelos 3D. */
    private static net.neoforged.neoforge.client.extensions.common.IClientItemExtensions wizardKing(String piece) {
        return new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.Model getHumanoidArmorModel(net.minecraft.world.item.ItemStack stack,
                    net.minecraft.client.resources.model.EquipmentClientInfo.LayerType type, net.minecraft.client.model.Model original) {
                if (type == net.minecraft.client.resources.model.EquipmentClientInfo.LayerType.HUMANOID_BABY) return original;
                return WizardKingModel.get(piece);
            }

            @Override
            public net.minecraft.resources.Identifier getArmorTexture(net.minecraft.world.item.ItemStack stack,
                    net.minecraft.client.resources.model.EquipmentClientInfo.LayerType type,
                    net.minecraft.client.resources.model.EquipmentClientInfo.Layer layer, net.minecraft.resources.Identifier fallback) {
                return type == net.minecraft.client.resources.model.EquipmentClientInfo.LayerType.HUMANOID_BABY ? fallback : WIZARD_KING_TEX;
            }
        };
    }

    /** Abre o menu das magias (s\u00f3 depois de despertar a magia com o grim\u00f3rio). */
    static void openMenu() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!TimeMagic.hasMagic(mc.player)) {
            mc.player.sendOverlayMessage(Component.translatable("msg.chrono_bubble.not_awakened").withStyle(net.minecraft.ChatFormatting.GRAY));
            return;
        }
        mc.gui.setScreen(new SpellsScreen());
    }

    private static int castMode(Minecraft mc) {
        return mc.hasAltDown() ? Payloads.ALT : (mc.player.isShiftKeyDown() ? Payloads.SHIFT : Payloads.NORMAL);
    }

    /** Bolhas de todas as entidades congeladas e os cacos das que acabaram. */
    private static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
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
            float radius = Config.f(Config.ZONE_RADIUS) * (Config.BUBBLE_ENTRY.get() ? com.gabriel.chronobubble.BubbleFx.easeOutBack(entry) : entry);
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
        ClientBolts.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientLightFx.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
        ClientStarFx.submit(stack, event.getSubmitNodeCollector(), cam, mc.level.getGameTime(), partial);
    }

    /** Barras de mana (azul) e Time (dourado) no canto superior direito (ou esquerdo, pela config). */
    private static void renderHud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.SHOW_HUD.get() || mc.player == null || !TimeMagic.hasMagic(mc.player)) return;
        TimeData d = mc.player.getData(ChronoBubble.TIME_DATA);
        Font font = mc.font;
        int w = 90, x = 6, y = 6;
        if (!"top_left".equals(Config.HUD_POSITION.get())) {
            x = g.guiWidth() - w - 6;
            y = 6 + effectRows(mc);                                        // abaixo dos \u00edcones de efeito do jogo
        }
        if (TimeMagic.antimagic(mc.player)) {                                // Antimagia: sem mana, s\u00f3 a Energia Negra
            int max = Config.ANTI_MAX_ENERGY.get();
            g.text(font, Component.translatable("hud.chrono_bubble.black_energy"), x, y, 0xFFE07A86, true);
            bar(g, x, y + 10, w, d.charge() / (float) max, 0xFF9A1B2C);
            g.text(font, Component.translatable("hud.chrono_bubble.black_energy_value", d.charge(), max), x, y + 16, 0xFFE07A86, true);
            return;
        }
        float maxMana = TimeMagic.maxMana(mc.player);
        int maxTime = Config.MAX_TIME.get();
        g.text(font, Component.translatable("hud.chrono_bubble.mana", Math.round(d.mana()), Math.round(maxMana)), x, y, 0xFF9FD3FF, true);
        bar(g, x, y + 10, w, d.mana() / maxMana, 0xFF4F9BFF);
        if (com.gabriel.chronobubble.Magic.TRANSMUTATION.equals(TimeMagic.magic(mc.player))) return;   // s\u00f3 mana
        if (TimeMagic.light(mc.player)) {                                    // Radi\u00e2ncia (luz), em dourado
            float r = com.gabriel.chronobubble.LightMagic.radiance(mc.player);
            float lo = Config.f(Config.RADIANCE_DARK), hi = Config.f(Config.RADIANCE_BRIGHT);
            g.text(font, Component.translatable("hud.chrono_bubble.radiance", String.format(java.util.Locale.ROOT, "%.1f", r)), x, y + 18, 0xFFFFE9A8, true);
            bar(g, x, y + 28, w, hi > lo ? (r - lo) / (hi - lo) : 1.0F, 0xFFFFC93A);
            return;
        }
        if (com.gabriel.chronobubble.StarMagic.starMagic(mc.player)) {      // Brilho Estelar e estrelas no ar, em lil\u00e1s
            float b = com.gabriel.chronobubble.StarMagic.brilliance(mc.player);
            float lo = Config.f(Config.BRILLIANCE_HIDDEN), hi = Config.f(Config.BRILLIANCE_NIGHT);
            // os n\u00fameros v\u00eam do servidor (sincronizados a cada 2 s); antes do primeiro aviso, a conta local
            int max = ClientStarFx.hudMax > 0 ? ClientStarFx.hudMax : Config.STAR_MAX.get() + (TimeMagic.leggings(mc.player) ? 2 : 0);
            // a contagem \u00e9 a local (na hora), j\u00e1 limpa das estrelas fantasma pela sincroniza\u00e7\u00e3o
            int orbit = ClientStarFx.orbitOf(mc.player.getId());
            int placed = ClientStarFx.countOf(mc.player.getId());
            g.text(font, Component.translatable("hud.chrono_bubble.brilliance", String.format(java.util.Locale.ROOT, "%.1f", b)), x, y + 18, 0xFFD9C8FF, true);
            bar(g, x, y + 28, w, hi > lo ? (b - lo) / (hi - lo) : 1.0F, 0xFFA97BFF);
            // embaixo da barra: estrelas no mundo e, com a \u00f3rbita ligada, as da \u00f3rbita
            Component stars = Component.translatable("hud.chrono_bubble.stars", placed, max);
            if (orbit >= 0) stars = Component.empty().append(stars).append(Component.translatable("hud.chrono_bubble.orbit", orbit));
            g.text(font, stars, x, y + 34, 0xFFD9C8FF, true);
            return;
        }
        if (TimeMagic.lightning(mc.player)) {                                // Carga (rel\u00e2mpago), em ciano
            int maxCharge = Config.MAX_CHARGE.get();
            g.text(font, Component.translatable("hud.chrono_bubble.charge", d.charge(), maxCharge), x, y + 18, 0xFF9FF6FF, true);
            bar(g, x, y + 28, w, d.charge() / (float) maxCharge, 0xFF4FE6FF);
            return;
        }
        g.text(font, Component.translatable("hud.chrono_bubble.time", d.time(), maxTime), x, y + 18, 0xFFFFD98A, true);
        bar(g, x, y + 28, w, d.time() / (float) maxTime, 0xFFE8B23A);
    }

    /** Altura ocupada pelos \u00edcones de efeito no canto superior direito (uma linha de bons, outra de ruins). */
    private static int effectRows(Minecraft mc) {
        boolean good = false, bad = false;
        for (net.minecraft.world.effect.MobEffectInstance e : mc.player.getActiveEffects()) {
            if (!e.showIcon()) continue;
            if (e.getEffect().value().isBeneficial()) good = true;
            else bad = true;
        }
        return bad ? 52 : good ? 26 : 0;
    }

    private static void bar(GuiGraphicsExtractor g, int x, int y, int w, float fraction, int color) {
        g.fill(x, y, x + w, y + 4, 0x90000000);
        g.fill(x, y, x + Math.round(w * Math.max(0.0F, Math.min(1.0F, fraction))), y + 4, color);
    }
}
