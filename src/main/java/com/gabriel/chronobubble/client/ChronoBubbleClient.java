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
    private static boolean holdStasis, holdGrigora;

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
                e.registerEntityRenderer(ChronoBubble.STASIS_ORB.get(), StasisOrbRenderer::new));
        modBus.addListener((RegisterGuiLayersEvent e) -> {
            e.registerAboveAll(ChronoBubble.id("time_hud"), ChronoBubbleClient::renderHud);
            e.registerAboveAll(ChronoBubble.id("combat_bar"), (g, delta) -> CombatBar.render(g));
        });
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> {
            e.register(Payloads.Stasis.TYPE, (p, ctx) -> ClientStasis.set(p.entityId(), p.ticks()));
            e.register(Payloads.Ripple.TYPE, (p, ctx) -> ClientStasis.addRipple(p.entityId(), p.dx(), p.dy(), p.dz()));
            e.register(Payloads.Cooldown.TYPE, (p, ctx) -> CombatBar.cooldown(p.spell(), p.ticks()));
            e.register(Payloads.Zone.TYPE, (p, ctx) -> ClientStasis.setZone(p.entityId(), p.on()));
            e.register(Payloads.Ghost.TYPE, (p, ctx) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) ClientShatter.burstAt(p.x(), p.y(), p.z(), p.radius(), mc.level.getGameTime());
            });
        });

        IEventBus game = NeoForge.EVENT_BUS;
        // antes do jogo: o modo de combate "pega" as teclas 1 a 5 para as magias
        game.addListener((ClientTickEvent.Pre e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            while (COMBAT_KEY.consumeClick()) CombatBar.toggle(mc);
            while (MENU_KEY.consumeClick()) openMenu();
            CombatBar.beforeTick(mc, castMode(mc));
            GrimoireRenderer.tick(mc);
        });
        game.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            int mode = castMode(mc);
            // sustentado: o servidor precisa saber enquanto a tecla est\u00e1 segurada (com uma tela aberta, conta como solta).
            // Vai antes da magia, para o sustentado j\u00e1 come\u00e7ar "segurado".
            boolean s = mc.gui.screen() == null && STASIS_KEY.isDown(), g = mc.gui.screen() == null && GRIGORA_KEY.isDown();
            if (s != holdStasis) { holdStasis = s; reportHold(Payloads.STASIS, ChronoBubbleClient.class); }
            if (g != holdGrigora) { holdGrigora = g; reportHold(Payloads.GRIGORA, ChronoBubbleClient.class); }
            while (STASIS_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.STASIS, mode));
            while (STEAL_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.STEAL, mode));
            while (HOP_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.HOP, mode));
            while (ZONE_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.ZONE, mode));
            while (GRIGORA_KEY.consumeClick()) ClientPacketDistributor.sendToServer(new Payloads.Cast(Payloads.GRIGORA, mode));
        });
        game.addListener(ChronoBubbleClient::onSubmitGeometry);
        game.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientStasis.clear();
            CombatBar.reset();
            GrimoireRenderer.reset();
        });
        game.addListener((ClientPlayerNetworkEvent.Clone e) -> ClientStasis.clear());
    }

    /** Abre o menu das magias (s\u00f3 depois de despertar a magia com o grim\u00f3rio). */
    static void openMenu() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!TimeMagic.awakened(mc.player)) {
            mc.player.sendOverlayMessage(Component.translatable("msg.chrono_bubble.not_awakened").withStyle(net.minecraft.ChatFormatting.GRAY));
            return;
        }
        mc.gui.setScreen(new SpellsScreen());
    }

    private static int castMode(Minecraft mc) {
        return mc.hasAltDown() ? Payloads.ALT : (mc.player.isShiftKeyDown() ? Payloads.SHIFT : Payloads.NORMAL);
    }

    private static final boolean[] LAST_HOLD = new boolean[5];

    /**
     * A magia est\u00e1 "segurada" se a tecla direta OU a tecla do slot na combat bar estiver apertada; avisa o servidor
     * s\u00f3 quando o resultado muda.
     */
    static void reportHold(int spell, Object from) {
        boolean direct = spell == Payloads.STASIS ? holdStasis : spell == Payloads.GRIGORA && holdGrigora;
        boolean now = direct || CombatBar.held(spell);
        if (LAST_HOLD[spell] == now) return;
        LAST_HOLD[spell] = now;
        ClientPacketDistributor.sendToServer(new Payloads.Hold(spell, now));
    }

    /** Bolhas de todas as entidades congeladas e os cacos das que acabaram. */
    private static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        LevelRenderState state = event.getLevelRenderState();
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
        GrimoireRenderer.submit(mc, stack, event.getSubmitNodeCollector(), cam, partial);
    }

    /** Barras de mana (azul) e Time (dourado) no canto superior direito (ou esquerdo, pela config). */
    private static void renderHud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.SHOW_HUD.get() || mc.player == null || !TimeMagic.awakened(mc.player)) return;
        TimeData d = mc.player.getData(ChronoBubble.TIME_DATA);
        Font font = mc.font;
        int w = 90, x = 6, y = 6;
        if (!"top_left".equals(Config.HUD_POSITION.get())) {
            x = g.guiWidth() - w - 6;
            y = 6 + effectRows(mc);                                        // abaixo dos \u00edcones de efeito do jogo
        }
        float maxMana = Config.f(Config.MAX_MANA);
        int maxTime = Config.MAX_TIME.get();
        g.text(font, Component.translatable("hud.chrono_bubble.mana", Math.round(d.mana()), Math.round(maxMana)), x, y, 0xFF9FD3FF, true);
        bar(g, x, y + 10, w, d.mana() / maxMana, 0xFF4F9BFF);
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
