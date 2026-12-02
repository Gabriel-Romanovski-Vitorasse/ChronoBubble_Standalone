package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.CombatSlots;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.LightningSpells;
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
 * item da hotbar. Shift e Alt continuam valendo; o sustentado (Alt) fica até desligar a combat bar. A barra é uma coluna
 * na borda direita da tela com o ícone de cada magia, o número da tecla e a recarga.
 */
public final class CombatBar {
    private static boolean active;
    /** Tick do mundo em que a recarga de cada magia termina, e quanto ela durava (para desenhar o "relógio"). */
    private static final long[] COOLDOWN_END = new long[5];
    private static final int[] COOLDOWN_LENGTH = new int[5];
    /** Sustentados ativos (o servidor avisa): o slot fica aceso. */
    private static final boolean[] SUSTAINING = new boolean[5];

    private CombatBar() {
    }

    static boolean isActive() {
        return active;
    }

    static void toggle(Minecraft mc) {
        if (!active && mc.player != null && !TimeMagic.hasMagic(mc.player)) {
            mc.player.sendOverlayMessage(Component.translatable("msg.chrono_bubble.not_awakened").withStyle(ChatFormatting.GRAY));
            return;
        }
        active = !active;
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.translatable(active ? "msg.chrono_bubble.combat_on" : "msg.chrono_bubble.combat_off")
                    .withStyle(active ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }
        if (!active) ClientPacketDistributor.sendToServer(new Payloads.Release(-1));   // desligar solta os sustentados
    }

    static void reset() {
        active = false;
        java.util.Arrays.fill(COOLDOWN_END, 0L);
        java.util.Arrays.fill(SUSTAINING, false);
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
        if (active && !TimeMagic.hasMagic(mc.player)) toggle(mc);          // perdeu a magia (comando forget): desliga
        int[] slots = CombatSlots.resolve(Config.COMBAT_SLOTS.get());
        java.util.List<Integer> casts = new java.util.ArrayList<>();
        for (int i = 0; i < CombatSlots.SLOTS; i++) {
            KeyMapping key = mc.options.keyHotbarSlots[i];
            if (!active) continue;
            while (key.consumeClick()) {
                if (slots[i] >= 0) casts.add(slots[i]);
            }
        }
        for (int spell : casts) ClientPacketDistributor.sendToServer(new Payloads.Cast(spell, mode));
        // soltou a tecla de um slot: avisa (magias de segurar e soltar, como a lan\u00e7a de luz)
        for (int i = 0; i < CombatSlots.SLOTS; i++) {
            boolean down = active && mc.options.keyHotbarSlots[i].isDown();
            if (WAS_DOWN[i] && !down && slots[i] >= 0) ClientPacketDistributor.sendToServer(new Payloads.KeyUp(slots[i]));
            WAS_DOWN[i] = down;
        }
    }

    private static final boolean[] WAS_DOWN = new boolean[CombatSlots.SLOTS];

    static void sustaining(int spell, boolean on) {
        if (spell >= 0 && spell < SUSTAINING.length) SUSTAINING[spell] = on;
    }

    // ---------- desenho ----------

    private static final int SLOT = 22, GAP = 2;
    private static final Identifier[] ICONS = new Identifier[5];
    private static final Identifier[] LIGHTNING_ICONS = new Identifier[5];
    private static final int[] IN_ORDER = { 0, 1, 2, 3, 4 };
    /** Transmuta\u00e7\u00e3o: Feiti\u00e7o do Sapo, Disfarce, Tamanho, Alquimia e Golem de Mat\u00e9ria. */
    static final String[] TRANSMUTATION_NAMES = { "frog_hex", "disguise", "size", "alchemy", "matter_golem" };
    /** Luz: quantas magias j\u00e1 est\u00e3o prontas. */
    static final int LIGHT_READY = 5;
    private static final int[] LIGHT_SLOTS = { 0, 1, 2, 3, 4 };

    static {
        for (int i = 0; i < ICONS.length; i++) {
            ICONS[i] = ChronoBubble.id("textures/gui/spell_" + CombatSlots.nameOf(i) + ".png");
            LIGHTNING_ICONS[i] = ChronoBubble.id("textures/gui/spell_" + LightningSpells.nameOf(i) + ".png");
        }
    }

    /** \u00cdcone de uma magia da magia do jogador (tempo ou rel\u00e2mpago). */
    static Identifier icon(int spell) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && com.gabriel.chronobubble.Magic.TRANSMUTATION.equals(TimeMagic.magic(mc.player))) {
            return ChronoBubble.id("textures/gui/spell_" + TRANSMUTATION_NAMES[Math.min(spell, TRANSMUTATION_NAMES.length - 1)] + ".png");
        }
        if (mc.player != null && TimeMagic.antimagic(mc.player)) {
            return ChronoBubble.id("textures/gui/spell_" + com.gabriel.chronobubble.AntimagicMagic.NAMES[Math.min(spell, 4)] + ".png");
        }
        if (mc.player != null && com.gabriel.chronobubble.StarMagic.starMagic(mc.player)) {
            return ChronoBubble.id("textures/gui/spell_" + com.gabriel.chronobubble.StarMagic.NAMES[Math.min(spell, 4)] + ".png");
        }
        if (mc.player != null && TimeMagic.light(mc.player)) {
            return ChronoBubble.id("textures/gui/spell_" + com.gabriel.chronobubble.LightMagic.NAMES[Math.min(spell, LIGHT_READY - 1)] + ".png");
        }
        return mc.player != null && TimeMagic.lightning(mc.player) ? LIGHTNING_ICONS[spell] : ICONS[spell];
    }

    /** Magia de cada slot: a ordem da config (tempo) ou a ordem fixa (rel\u00e2mpago). */
    static int[] slots(Minecraft mc) {
        if (mc.player != null && com.gabriel.chronobubble.Magic.TRANSMUTATION.equals(TimeMagic.magic(mc.player))) return IN_ORDER;
        if (mc.player != null && TimeMagic.light(mc.player)) return LIGHT_SLOTS;
        if (mc.player != null && com.gabriel.chronobubble.StarMagic.starMagic(mc.player)) return IN_ORDER;
        if (mc.player != null && TimeMagic.antimagic(mc.player)) return IN_ORDER;
        return mc.player != null && TimeMagic.lightning(mc.player) ? IN_ORDER : CombatSlots.resolve(Config.COMBAT_SLOTS.get());
    }

    /** Coluna de 5 slots na borda da tela (direita, por padr\u00e3o), centralizada na altura. */
    static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.player == null || mc.level == null) return;
        int[] slots = slots(mc);
        boolean bolt = !TimeMagic.awakened(mc.player);                      // rel\u00e2mpago ou transmuta\u00e7\u00e3o
        int total = CombatSlots.SLOTS * SLOT + (CombatSlots.SLOTS - 1) * GAP;
        int x = "left".equals(Config.COMBAT_BAR_POSITION.get()) ? 4 : g.guiWidth() - SLOT - 4;
        int y0 = g.guiHeight() / 2 - total / 2;
        long now = mc.level.getGameTime();
        boolean zoneOn = !bolt && ClientStasis.zones().containsKey(mc.player.getId());
        for (int i = 0; i < CombatSlots.SLOTS; i++) {
            int y = y0 + i * (SLOT + GAP), spell = slots[i];
            boolean lit = spell == Payloads.ZONE && zoneOn || spell >= 0 && SUSTAINING[spell];
            g.fill(x - 1, y - 1, x + SLOT + 1, y + SLOT + 1, lit ? 0xFF7FD4FF : bolt ? 0xFF2F5F6A : 0xFF2A3A55);
            g.fill(x, y, x + SLOT, y + SLOT, 0xC0101826);
            if (spell >= 0) {
                g.blit(icon(spell), x + 3, y + 3, x + 19, y + 19, 0.0F, 1.0F, 0.0F, 1.0F);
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
