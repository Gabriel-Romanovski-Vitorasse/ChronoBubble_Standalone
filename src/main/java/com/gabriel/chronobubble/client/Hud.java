package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.TimeData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.TimeMagic;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

/** Peças comuns do HUD das magias: a barra e a linha de mana. */
final class Hud {
    private Hud() {
    }

    static void bar(GuiGraphicsExtractor g, int x, int y, int w, float fraction, int color) {
        g.fill(x, y, x + w, y + 4, 0x90000000);
        g.fill(x, y, x + Math.round(w * Math.max(0.0F, Math.min(1.0F, fraction))), y + 4, color);
    }

    /** Mana (azul): o texto em cima e a barra embaixo. */
    static void mana(GuiGraphicsExtractor g, Font font, Player p, TimeData d, int x, int y, int w) {
        float max = TimeMagic.maxMana(p);
        g.text(font, Component.translatable("hud.chrono_bubble.mana", Math.round(d.mana()), Math.round(max)), x, y, 0xFF9FD3FF, true);
        bar(g, x, y + 10, w, d.mana() / max, 0xFF4F9BFF);
    }

    /** Segunda linha (o recurso próprio da magia), logo abaixo da mana. */
    static void second(GuiGraphicsExtractor g, Font font, Component text, int textColor, float fraction, int barColor, int x, int y, int w) {
        g.text(font, text, x, y + 18, textColor, true);
        bar(g, x, y + 28, w, fraction, barColor);
    }

    static String oneDecimal(float v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    /** Barras de mana (azul) e Time (dourado) no canto superior direito (ou esquerdo, pela config). */
    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.SHOW_HUD.get() || mc.player == null || !TimeMagic.hasMagic(mc.player)) return;
        TimeData d = mc.player.getData(ChronoBubble.TIME_DATA);
        Font font = mc.font;
        int w = 90, x = 6, y = 6;
        if (!"top_left".equals(Config.HUD_POSITION.get())) {
            x = g.guiWidth() - w - 6;
            y = 6 + effectRows(mc);                                        // abaixo dos \u00edcones de efeito do jogo
        }
        ClientMagicSchools.of(mc.player).hud(g, font, mc.player, d, x, y, w);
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
}
