package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.CombatSlots;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.TimeMagic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Combat bar: com o modo de combate ligado (tecla R), as teclas 1 a 5 lançam as magias dos slots em vez de trocar o
 * item da hotbar. Shift e Alt continuam valendo; segurar a tecla do slot mantém o sustentado. A barra é uma coluna
 * na borda direita da tela com o ícone de cada magia, o número da tecla e a recarga.
 */
public final class CombatBar {
    private static boolean active;
    /** Tick do mundo em que a recarga de cada magia termina, e quanto ela durava (para desenhar o "relógio"). */
    private static final long[] COOLDOWN_END = new long[5];
    private static final int[] COOLDOWN_LENGTH = new int[5];
    private static final boolean[] HELD = new boolean[5];

    private CombatBar() {
    }

    static boolean isActive() {
        return active;
    }

    static void toggle(Minecraft mc) {
        if (!active && mc.player != null && !TimeMagic.awakened(mc.player)) {
            mc.player.sendOverlayMessage(Component.translatable("msg.chrono_bubble.not_awakened").withStyle(ChatFormatting.GRAY));
            return;
        }
        active = !active;
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.translatable(active ? "msg.chrono_bubble.combat_on" : "msg.chrono_bubble.combat_off")
                    .withStyle(active ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }
        if (!active) releaseAll();
    }

    static void reset() {
        active = false;
        java.util.Arrays.fill(COOLDOWN_END, 0L);
        java.util.Arrays.fill(HELD, false);
    }

    static void cooldown(int spell, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || spell < 0 || spell >= COOLDOWN_END.length) return;
        COOLDOWN_END[spell] = mc.level.getGameTime() + ticks;
        COOLDOWN_LENGTH[spell] = ticks;
    }

    /**
     * Antes de o jogo tratar as teclas: com o modo de combate ligado, as teclas da hotbar 1 a 5 viram magias (o clique
     * é "consumido" aqui, então o item da mão não troca).
     */
    static void beforeTick(Minecraft mc, int mode) {
        if (active && !TimeMagic.awakened(mc.player)) toggle(mc);          // perdeu a magia (comando forget): desliga
        int[] slots = CombatSlots.resolve(Config.COMBAT_SLOTS.get());
        boolean screen = mc.gui.screen() != null;
        boolean[] held = new boolean[5];
        java.util.List<Integer> casts = new java.util.ArrayList<>();
        for (int i = 0; i < CombatSlots.SLOTS; i++) {
            KeyMapping key = mc.options.keyHotbarSlots[i];
            if (!active) continue;
            while (key.consumeClick()) {
                if (slots[i] >= 0) casts.add(slots[i]);
            }
            if (slots[i] >= 0 && !screen && key.isDown()) held[slots[i]] = true;
        }
        // primeiro "tecla segurada", depois a magia: o servidor precisa saber que est\u00e1 segurando quando o sustentado come\u00e7a
        for (int spell : new int[] { Payloads.STASIS, Payloads.GRIGORA }) setHeld(spell, held[spell]);
        for (int spell : casts) ClientPacketDistributor.sendToServer(new Payloads.Cast(spell, mode));
    }

    private static void setHeld(int spell, boolean down) {
        if (HELD[spell] == down) return;
        HELD[spell] = down;
        ChronoBubbleClient.reportHold(spell, CombatBar.class);
    }

    static boolean held(int spell) {
        return HELD[spell];
    }

    private static void releaseAll() {
        for (int s = 0; s < HELD.length; s++) setHeld(s, false);
    }

    // ---------- desenho ----------

    private static final int SLOT = 22, GAP = 2;
    private static final Identifier[] ICONS = new Identifier[5];

    static {
        for (int i = 0; i < ICONS.length; i++) ICONS[i] = ChronoBubble.id("textures/gui/spell_" + CombatSlots.nameOf(i) + ".png");
    }

    static Identifier icon(int spell) {
        return ICONS[spell];
    }

    /** Coluna de 5 slots na borda da tela (direita, por padr\u00e3o), centralizada na altura. */
    static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.player == null || mc.level == null) return;
        int[] slots = CombatSlots.resolve(Config.COMBAT_SLOTS.get());
        int total = CombatSlots.SLOTS * SLOT + (CombatSlots.SLOTS - 1) * GAP;
        int x = "left".equals(Config.COMBAT_BAR_POSITION.get()) ? 4 : g.guiWidth() - SLOT - 4;
        int y0 = g.guiHeight() / 2 - total / 2;
        long now = mc.level.getGameTime();
        boolean zoneOn = ClientStasis.zones().containsKey(mc.player.getId());
        for (int i = 0; i < CombatSlots.SLOTS; i++) {
            int y = y0 + i * (SLOT + GAP), spell = slots[i];
            boolean lit = spell == Payloads.ZONE && zoneOn || spell >= 0 && HELD[spell];
            g.fill(x - 1, y - 1, x + SLOT + 1, y + SLOT + 1, lit ? 0xFF7FD4FF : 0xFF2A3A55);
            g.fill(x, y, x + SLOT, y + SLOT, 0xC0101826);
            if (spell >= 0) {
                g.blit(ICONS[spell], x + 3, y + 3, x + 19, y + 19, 0.0F, 1.0F, 0.0F, 1.0F);
                long left = COOLDOWN_END[spell] - now;
                if (left > 0 && COOLDOWN_LENGTH[spell] > 0) {
                    int h = Math.round(SLOT * left / (float) COOLDOWN_LENGTH[spell]);
                    g.fill(x, y + SLOT - h, x + SLOT, y + SLOT, 0xA0000000);   // escurece de cima para baixo
                }
            }
            g.text(mc.font, String.valueOf(i + 1), x + SLOT - 6, y + SLOT - 9, 0xFFE8EEF8, true);
        }
    }
}
