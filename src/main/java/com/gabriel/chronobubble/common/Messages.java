package com.gabriel.chronobubble.common;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/** Mensagens das magias na barra de ação (acima da hotbar). As chaves ficam em {@code msg.chrono_bubble.*}. */
public final class Messages {
    private Messages() {
    }

    /** Mostra {@code msg.chrono_bubble.<key>} na barra de ação, com a cor dada. */
    public static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    /** Segundos com uma casa decimal (ponto como separador), para as mensagens de recarga. */
    public static String seconds(double s) {
        return String.format(Locale.ROOT, "%.1f", s);
    }
}
