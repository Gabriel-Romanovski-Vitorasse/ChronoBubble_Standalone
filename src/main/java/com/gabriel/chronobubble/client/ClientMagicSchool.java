package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.TimeData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * Uma magia do mod vista pelo cliente: o nome de cada habilidade (ícone e textos), a ordem dos slots da combat bar, as
 * entradas do menu das magias e o HUD do recurso. A combat bar, o menu e o HUD só perguntam à magia do jogador
 * ({@link ClientMagicSchools}), sem saber qual é.
 */
interface ClientMagicSchool {
    int[] IN_ORDER = { 0, 1, 2, 3, 4 };

    /** O id da magia ({@link com.gabriel.chronobubble.Magic}). */
    String id();

    /** A chave da habilidade no slot lógico {@code spell} ({@code spell.chrono_bubble.<nome>.*} e o ícone). */
    String spellName(int spell);

    /** Quantas habilidades a magia tem (as abas do menu). */
    default int spellCount() {
        return 5;
    }

    /** Qual habilidade fica em cada slot da combat bar, de cima para baixo. */
    default int[] slots() {
        return IN_ORDER;
    }

    /** O ícone da habilidade (combat bar e menu). */
    default Identifier icon(int spell) {
        return ChronoBubble.id("textures/gui/spell_" + spellName(spell) + ".png");
    }

    /** As entradas do menu da habilidade {@code spell} (descrição, tecla, Shift, Alt, recurso). */
    List<SpellsScreen.Entry> entries(int spell);

    /** Desenha o HUD do recurso a partir do canto ({@code x}, {@code y}), com largura {@code w}. */
    void hud(GuiGraphicsExtractor g, Font font, Player p, TimeData d, int x, int y, int w);
}
