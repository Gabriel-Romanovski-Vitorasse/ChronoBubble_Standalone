package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.AntimagicConfig;
import com.gabriel.chronobubble.StarConfig;
import com.gabriel.chronobubble.LightConfig;
import com.gabriel.chronobubble.LightningConfig;
import com.gabriel.chronobubble.CoreConfig;
import com.gabriel.chronobubble.AntimagicMagic;
import com.gabriel.chronobubble.CombatSlots;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.LightMagic;
import com.gabriel.chronobubble.LightStored;
import com.gabriel.chronobubble.LightningSpells;
import com.gabriel.chronobubble.Magic;
import com.gabriel.chronobubble.StarMagic;
import com.gabriel.chronobubble.TimeData;
import com.gabriel.chronobubble.TimeMagic;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** O registro das magias do lado do cliente (combat bar, menu e HUD). */
final class ClientMagicSchools {
    private static final Map<String, ClientMagicSchool> SCHOOLS = new HashMap<>();
    private static final ClientMagicSchool TIME = new TimeView();

    static {
        for (ClientMagicSchool s : List.of(TIME, new LightningView(), new TransmutationView(), new LightView(), new StarView(), new AntimagicView())) {
            SCHOOLS.put(s.id(), s);
        }
    }

    private ClientMagicSchools() {
    }

    /** A magia do jogador (sem nenhuma, a do Tempo, que é a padrão do mod). */
    static ClientMagicSchool of(Player p) {
        return p == null ? TIME : SCHOOLS.getOrDefault(TimeMagic.magic(p), TIME);
    }

    // ---------------------------------------------------------------- Tempo

    private static final class TimeView implements ClientMagicSchool {
        public String id() {
            return Magic.TIME;
        }

        public String spellName(int spell) {
            return CombatSlots.nameOf(spell);
        }

        public int[] slots() {
            return CombatSlots.resolve(Config.COMBAT_SLOTS.get());
        }

        public List<SpellsScreen.Entry> entries(int spell) {
            return SpellsScreen.entries(spell);
        }

        public void hud(GuiGraphicsExtractor g, Font font, Player p, TimeData d, int x, int y, int w) {
            Hud.mana(g, font, p, d, x, y, w);
            int max = CoreConfig.MAX_TIME.get();
            Hud.second(g, font, Component.translatable("hud.chrono_bubble.time", d.time(), max), 0xFFFFD98A, d.time() / (float) max, 0xFFE8B23A, x, y, w);
        }
    }

    // ---------------------------------------------------------------- Relâmpago

    private static final class LightningView implements ClientMagicSchool {
        public String id() {
            return Magic.LIGHTNING;
        }

        public String spellName(int spell) {
            return LightningSpells.nameOf(spell);
        }

        public List<SpellsScreen.Entry> entries(int spell) {
            return SpellsScreen.lightningEntries(spell);
        }

        public void hud(GuiGraphicsExtractor g, Font font, Player p, TimeData d, int x, int y, int w) {
            Hud.mana(g, font, p, d, x, y, w);
            int max = LightningConfig.MAX_CHARGE.get();
            Hud.second(g, font, Component.translatable("hud.chrono_bubble.charge", d.charge(), max), 0xFF9FF6FF, d.charge() / (float) max, 0xFF4FE6FF, x, y, w);
        }
    }

    // ---------------------------------------------------------------- Transmutação

    private static final class TransmutationView implements ClientMagicSchool {
        /** Feitiço do Sapo, Disfarce, Tamanho, Alquimia e Golem de Matéria. */
        static final String[] NAMES = { "frog_hex", "disguise", "size", "alchemy", "matter_golem" };

        public String id() {
            return Magic.TRANSMUTATION;
        }

        public String spellName(int spell) {
            return NAMES[Math.min(spell, NAMES.length - 1)];
        }

        public int spellCount() {
            return NAMES.length;
        }

        public List<SpellsScreen.Entry> entries(int spell) {
            return SpellsScreen.frogEntries(spell);
        }

        public void hud(GuiGraphicsExtractor g, Font font, Player p, TimeData d, int x, int y, int w) {
            Hud.mana(g, font, p, d, x, y, w);                                 // só mana
        }
    }

    // ---------------------------------------------------------------- Luz

    private static final class LightView implements ClientMagicSchool {
        public String id() {
            return Magic.LIGHT;
        }

        public String spellName(int spell) {
            return LightMagic.NAMES[Math.min(spell, LightMagic.NAMES.length - 1)];
        }

        public List<SpellsScreen.Entry> entries(int spell) {
            return SpellsScreen.lightEntries(spell);
        }

        public void hud(GuiGraphicsExtractor g, Font font, Player p, TimeData d, int x, int y, int w) {
            Hud.mana(g, font, p, d, x, y, w);
            float r = LightStored.radiance(p);
            float lo = Config.f(LightConfig.RADIANCE_DARK), hi = Config.f(LightConfig.RADIANCE_BRIGHT);
            Hud.second(g, font, Component.translatable("hud.chrono_bubble.radiance", Hud.oneDecimal(r)), 0xFFFFE9A8,
                    hi > lo ? (r - lo) / (hi - lo) : 1.0F, 0xFFFFC93A, x, y, w);
        }
    }

    // ---------------------------------------------------------------- Estrela

    private static final class StarView implements ClientMagicSchool {
        public String id() {
            return Magic.STAR;
        }

        public String spellName(int spell) {
            return StarMagic.NAMES[Math.min(spell, 4)];
        }

        public List<SpellsScreen.Entry> entries(int spell) {
            return SpellsScreen.starEntries(spell);
        }

        public void hud(GuiGraphicsExtractor g, Font font, Player p, TimeData d, int x, int y, int w) {
            Hud.mana(g, font, p, d, x, y, w);
            float b = StarMagic.brilliance(p);
            float lo = Config.f(StarConfig.BRILLIANCE_HIDDEN), hi = Config.f(StarConfig.BRILLIANCE_NIGHT);
            Hud.second(g, font, Component.translatable("hud.chrono_bubble.brilliance", Hud.oneDecimal(b)), 0xFFD9C8FF,
                    hi > lo ? (b - lo) / (hi - lo) : 1.0F, 0xFFA97BFF, x, y, w);
            // embaixo da barra: estrelas no mundo e, com a órbita ligada, as da órbita (o limite vem do servidor; antes
            // do primeiro aviso, a conta local)
            int max = ClientStarFx.hudMax > 0 ? ClientStarFx.hudMax : StarConfig.STAR_MAX.get() + (TimeMagic.leggings(p) ? 2 : 0);
            int orbit = ClientStarFx.orbitOf(p.getId());
            Component stars = Component.translatable("hud.chrono_bubble.stars", ClientStarFx.countOf(p.getId()), max);
            if (orbit >= 0) stars = Component.empty().append(stars).append(Component.translatable("hud.chrono_bubble.orbit", orbit));
            g.text(font, stars, x, y + 34, 0xFFD9C8FF, true);
        }
    }

    // ---------------------------------------------------------------- Antimagia

    private static final class AntimagicView implements ClientMagicSchool {
        public String id() {
            return Magic.ANTIMAGIC;
        }

        public String spellName(int spell) {
            return AntimagicMagic.NAMES[Math.min(spell, 4)];
        }

        public List<SpellsScreen.Entry> entries(int spell) {
            return SpellsScreen.antiEntries(spell);
        }

        public void hud(GuiGraphicsExtractor g, Font font, Player p, TimeData d, int x, int y, int w) {
            int max = AntimagicConfig.ANTI_MAX_ENERGY.get();                            // sem mana: só a Energia Negra
            g.text(font, Component.translatable("hud.chrono_bubble.black_energy"), x, y, 0xFFE07A86, true);
            Hud.bar(g, x, y + 10, w, d.blackEnergy() / (float) max, 0xFF9A1B2C);
            g.text(font, Component.translatable("hud.chrono_bubble.black_energy_value", d.blackEnergy(), max), x, y + 16, 0xFFE07A86, true);
        }
    }
}
