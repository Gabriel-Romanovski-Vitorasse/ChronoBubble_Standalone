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
    /** Mana Method: segurar escreve o círculo de runas que amplia a próxima magia. */
    public static final KeyMapping MANA_KEY = new KeyMapping("key.chrono_bubble.mana_method", InputConstants.Type.KEYBOARD,
            InputConstants.KEY_V, CATEGORY);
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

    public ChronoBubbleClient(IEventBus modBus) {
        TimeGrimoire.openMenu = ChronoBubbleClient::openMenu;
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(COMBAT_KEY);
            e.register(MENU_KEY);
            e.register(MANA_KEY);
            e.register(STASIS_KEY);
            e.register(STEAL_KEY);
            e.register(HOP_KEY);
            e.register(ZONE_KEY);
            e.register(GRIGORA_KEY);
        });
        ClientRenderers.register(modBus);
        modBus.addListener((RegisterGuiLayersEvent e) -> {
            e.registerAboveAll(ChronoBubble.id("time_hud"), Hud::render);
            e.registerAboveAll(ChronoBubble.id("combat_bar"), (g, delta) -> CombatBar.render(g));
            e.registerAboveAll(ChronoBubble.id("mana_method"), (g, delta) -> ClientManaCircles.hud(g, delta.getGameTimeDeltaPartialTick(false)));
        });
        modBus.addListener(ClientPayloads::register);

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
            ClientKnightFx.tick(mc);
            ClientManaCircles.keyTick(mc);
            int mode = castMode(mc);
            while (STASIS_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.STASIS, mode));
            while (STEAL_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.STEAL, mode));
            while (HOP_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.HOP, mode));
            while (ZONE_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.ZONE, mode));
            while (GRIGORA_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.GRIGORA, mode));
        });
        game.addListener(WorldEffects::onSubmitGeometry);
        game.addListener(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre.class, ClientFrogs::onRenderLiving);
        game.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientStasis.clear();
            CombatBar.reset();
            GrimoireRenderer.reset();
            ClientBolts.clear();
            ClientLightningFx.clear();
            ClientLightFx.clear();
            ClientStarFx.clear();
            ClientSpatialFx.clear();
            ClientKnightFx.clear();
            ClientContractFx.clear();
            ClientSpatialOrbs.clear();
            ClientManaCircles.clear();
            ClientHeavenThird.clear();
            ClientTimeArts.clear();
            ClientClock.clear();
            ClientSwordDraw.clear();
            ClientAuras.clear();
            MatterGolemLayer.forgetAll();
            ClientFrogs.clear();
        });
        game.addListener((ClientPlayerNetworkEvent.Clone e) -> {
            ClientStasis.clear();
            ClientHeavenThird.clear();                 // trocou de dimensão (ou renasceu): o servidor reenvia o que ainda vale
            ClientSpatialFx.clearBarriers();
            ClientLightningFx.clear();
            ClientManaCircles.clear();
            ClientKnightFx.clear();
            ClientContractFx.clear();
        });
    }

    private static final net.minecraft.resources.Identifier WIZARD_KING_TEX = ChronoBubble.id("textures/entity/equipment/wizard_king_3d.png");

    /** Troca o modelo e a textura da armadura de uma pe\u00e7a do Rei Mago pelos 3D. */
    static net.neoforged.neoforge.client.extensions.common.IClientItemExtensions wizardKing(String piece) {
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
}
