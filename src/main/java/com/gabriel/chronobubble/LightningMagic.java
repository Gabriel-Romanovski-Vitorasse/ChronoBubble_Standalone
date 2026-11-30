package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Magia do relâmpago (recurso: Carga). As cinco magias da combat bar são Descarga, Passo Relâmpago, Manto de Raios,
 * Campo Estático e Tempestade ({@link LightningSpells}). Esta etapa traz o grimório, a Carga e o menu; as magias em
 * si chegam nas próximas etapas.
 */
public final class LightningMagic {
    private LightningMagic() {
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble.lightning_soon",
                Component.translatable("spell.chrono_bubble." + LightningSpells.nameOf(spell) + ".name")).withStyle(ChatFormatting.YELLOW));
    }
}
