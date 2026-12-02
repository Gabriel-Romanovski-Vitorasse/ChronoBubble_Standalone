package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.CombatSlots;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.LightningSpells;
import com.gabriel.chronobubble.TimeMagic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Menu das magias (tecla M ou o Grimório do Tempo na mão): à esquerda, as 5 magias; à direita, o que a escolhida
 * faz, como usar (tecla, Shift, Alt) e quanto custa. Os números vêm da config do servidor, então batem com o jogo.
 */
public final class SpellsScreen extends Screen {
    private static final int LIST_W = 112, PAD = 8, LINE = 10;
    private static int selected;
    private int px, py, pw, ph, scroll, contentHeight;
    private final List<Button> tabs = new ArrayList<>();

    /** A magia do jogador quando o menu abriu (tempo ou rel\u00e2mpago): muda a lista, os \u00edcones e os textos. */
    private final boolean bolt;

    public SpellsScreen() {
        super(Component.translatable("menu.chrono_bubble.title_" + TimeMagic.magic(net.minecraft.client.Minecraft.getInstance().player)));
        this.bolt = lightningPlayer();
        this.frog = com.gabriel.chronobubble.Magic.TRANSMUTATION.equals(TimeMagic.magic(net.minecraft.client.Minecraft.getInstance().player));
        this.light = TimeMagic.light(net.minecraft.client.Minecraft.getInstance().player);
        this.star = com.gabriel.chronobubble.StarMagic.starMagic(net.minecraft.client.Minecraft.getInstance().player);
        this.anti = TimeMagic.antimagic(net.minecraft.client.Minecraft.getInstance().player);
    }

    /** Magia da Estrela. */
    private final boolean star;
    /** Antimagia (Grim\u00f3rio Negro). */
    private final boolean anti;

    /** Magia da transmuta\u00e7\u00e3o (por enquanto, s\u00f3 o Feiti\u00e7o do Sapo). */
    private final boolean frog;
    /** Magia da luz. */
    private final boolean light;

    /** Quantas abas (magias) mostrar. */
    private int tabCount() {
        return frog ? CombatBar.TRANSMUTATION_NAMES.length : light ? CombatBar.LIGHT_READY : 5;
    }

    private static boolean lightningPlayer() {
        return TimeMagic.lightning(net.minecraft.client.Minecraft.getInstance().player);
    }

    /** Nome (chave) da magia no slot l\u00f3gico {@code spell}, da magia do jogador. */
    private String spellName(int spell) {
        if (frog) return CombatBar.TRANSMUTATION_NAMES[Math.min(spell, CombatBar.TRANSMUTATION_NAMES.length - 1)];
        if (light) return com.gabriel.chronobubble.LightMagic.NAMES[spell];
        if (star) return com.gabriel.chronobubble.StarMagic.NAMES[spell];
        if (anti) return com.gabriel.chronobubble.AntimagicMagic.NAMES[spell];
        return bolt ? LightningSpells.nameOf(spell) : CombatSlots.nameOf(spell);
    }

    @Override
    protected void init() {
        pw = Math.min(380, width - 16);
        ph = Math.min(230, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        tabs.clear();
        for (int i = 0; i < tabCount(); i++) {
            int spell = i;
            Button b = Button.builder(Component.translatable("spell.chrono_bubble." + spellName(i) + ".name"), btn -> select(spell))
                    .bounds(px + PAD, py + 26 + i * 24, LIST_W - PAD, 20).build();
            tabs.add(addRenderableWidget(b));
        }
        select(Math.min(selected, tabCount() - 1));
    }

    private void select(int spell) {
        selected = spell;
        scroll = 0;
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).active = i != spell;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int visible = ph - 26 - PAD;
        scroll = (int) Math.max(0, Math.min(Math.max(0, contentHeight - visible), scroll - scrollY * LINE * 2));
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF7FD4FF);
        g.fill(px, py, px + pw, py + ph, 0xE60C1422);
        g.fill(px + LIST_W + 3, py + 24, px + LIST_W + 4, py + ph - PAD, 0xFF2A3A55);
        g.text(font, title, px + PAD, py + 8, 0xFF9FE6FF, true);
        int hy = py + 26 + 5 * 24 + 4;
        for (FormattedCharSequence line : font.split(Component.translatable("menu.chrono_bubble.combat_hint",
                ChronoBubbleClient.COMBAT_KEY.getTranslatedKeyMessage()), LIST_W - PAD)) {
            if (hy + LINE > py + ph) break;
            g.text(font, line, px + PAD, hy, 0xFF8090A8, false);
            hy += LINE;
        }
        super.extractRenderState(g, mouseX, mouseY, a);
        details(g);
    }

    /** Lado direito: ícone, nome, tecla na combat bar e as linhas de "como usar". */
    private void details(GuiGraphicsExtractor g) {
        int x = px + LIST_W + 12, top = py + 24, w = px + pw - PAD - x, bottom = py + ph - PAD;
        String name = spellName(selected);
        g.enableScissor(x, top, x + w, bottom);
        int y = top - scroll;
        g.fill(x, y, x + 26, y + 26, 0xFF2A3A55);
        g.blit(CombatBar.icon(selected), x + 1, y + 1, x + 25, y + 25, 0.0F, 1.0F, 0.0F, 1.0F);
        g.text(font, Component.translatable("spell.chrono_bubble." + name + ".name").withStyle(ChatFormatting.BOLD), x + 32, y + 3, 0xFF9FE6FF, true);
        g.text(font, slotLine(), x + 32, y + 15, 0xFFB8C4D8, false);
        y += 32;
        for (Entry e : anti ? antiEntries(selected) : frog ? frogEntries(selected) : light ? lightEntries(selected) : star ? starEntries(selected) : bolt ? lightningEntries(selected) : entries(selected)) {
            if (e.header != null) {
                y += 3;
                g.text(font, e.header, x, y, 0xFFFFD98A, true);
                y += LINE + 1;
            }
            for (FormattedCharSequence line : font.split(e.text, w)) {
                g.text(font, line, x, y, 0xFFE8EEF8, false);
                y += LINE;
            }
        }
        contentHeight = y + scroll - top;
        g.disableScissor();
        if (contentHeight > bottom - top) g.text(font, scroll > 0 ? "▲" : "▼", px + pw - 12, bottom - 9, 0xFF7FD4FF, false);
    }

    private Component slotLine() {
        int[] slots = CombatBar.slots(net.minecraft.client.Minecraft.getInstance());
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == selected) return Component.translatable("menu.chrono_bubble.slot", i + 1);
        }
        return Component.translatable("menu.chrono_bubble.no_slot");
    }

    private record Entry(Component header, Component text) {
    }

    private static String n(ModConfigSpec.DoubleValue v) {
        double d = v.get();
        return d == Math.rint(d) ? String.valueOf((long) d) : String.format(Locale.ROOT, "%.1f", d);
    }

    private static String n(ModConfigSpec.IntValue v) {
        return String.valueOf(v.get());
    }

    private static net.minecraft.world.entity.player.Player minecraftPlayer() {
        return net.minecraft.client.Minecraft.getInstance().player;
    }

    private static String fmt(float v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }

    private static String sec(ModConfigSpec.IntValue ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks.get() / 20.0D);
    }

    private static String pct(ModConfigSpec.DoubleValue v) {
        return Math.round(v.get() * 100.0D) + "%";
    }

    private static MutableComponent t(String key, Object... args) {
        return Component.translatable(key, args);
    }

    /**
     * Magias do rel\u00e2mpago: descri\u00e7\u00e3o e como usar. Os n\u00fameros (custo, dano, recarga) entram quando cada magia
     * ficar pronta; por enquanto o menu avisa que ela chega na pr\u00f3xima etapa.
     */
    private static List<Entry> frogEntries(int spell) {
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        switch (spell) {
            case 1 -> {
                list.add(new Entry(null, t("spell.chrono_bubble.disguise.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.disguise.normal_n", n(Config.HEX_RANGE), n(Config.DISGUISE_SECONDS),
                        n(Config.DISGUISE_MANA), sec(Config.DISGUISE_COOLDOWN))));
                list.add(new Entry(shift, t("spell.chrono_bubble.disguise.shift_n")));
                list.add(new Entry(alt, t("spell.chrono_bubble.disguise.alt_n")));
                list.add(new Entry(t("menu.chrono_bubble.disguise_powers"), t("menu.chrono_bubble.disguise_powers_text")));
            }
            case 2 -> {
                list.add(new Entry(null, t("spell.chrono_bubble.size.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.size.normal_n", n(Config.SIZE_SECONDS), n(Config.SIZE_MANA), sec(Config.SIZE_COOLDOWN))));
                list.add(new Entry(shift, t("spell.chrono_bubble.size.shift_n", n(Config.SIZE_SECONDS), n(Config.SIZE_MANA))));
                list.add(new Entry(alt, t("spell.chrono_bubble.size.alt_n", n(Config.SHRINK_SECONDS), n(Config.SHRINK_MANA))));
            }
            case 3 -> {
                list.add(new Entry(null, t("spell.chrono_bubble.alchemy.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.alchemy.normal_n", n(Config.ALCHEMY_RADIUS), n(Config.ALCHEMY_SECONDS),
                        n(Config.ALCHEMY_MANA), sec(Config.ALCHEMY_COOLDOWN))));
                list.add(new Entry(shift, t("spell.chrono_bubble.alchemy.shift_n", n(Config.BRIDGE_LENGTH), n(Config.BRIDGE_MANA))));
                list.add(new Entry(alt, t("spell.chrono_bubble.alchemy.alt_n", n(Config.WALL_MANA))));
                list.add(new Entry(t("menu.chrono_bubble.alchemy_rules"), t("menu.chrono_bubble.alchemy_rules_text")));
            }
            case 4 -> {
                list.add(new Entry(null, t("spell.chrono_bubble.matter_golem.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.matter_golem.normal_n", n(Config.GOLEM_SECONDS), n(Config.GOLEM_MANA),
                        sec(Config.GOLEM_COOLDOWN))));
                list.add(new Entry(shift, t("spell.chrono_bubble.matter_golem.shift_n")));
                list.add(new Entry(alt, t("spell.chrono_bubble.matter_golem.alt_n")));
                list.add(new Entry(t("menu.chrono_bubble.golem_kinds"), t("menu.chrono_bubble.golem_kinds_text")));
            }
            default -> {
                list.add(new Entry(null, t("spell.chrono_bubble.frog_hex.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.frog_hex.normal_n", n(Config.HEX_RANGE), n(Config.HEX_MOB_SECONDS),
                        n(Config.HEX_PLAYER_SECONDS), n(Config.HEX_MANA), sec(Config.HEX_COOLDOWN))));
                list.add(new Entry(t("menu.chrono_bubble.frog_form"), t("menu.chrono_bubble.frog_form_text")));
            }
        }
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_transmutation",
                fmt(TimeMagic.maxMana(minecraftPlayer())), fmt(TimeMagic.manaRegen(minecraftPlayer())))));
        return list;
    }

    /** Magias da luz: descri\u00e7\u00e3o, como usar e a Radi\u00e2ncia. */
    private static List<Entry> lightEntries(int spell) {
        String k = "spell.chrono_bubble." + com.gabriel.chronobubble.LightMagic.NAMES[spell] + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        if (spell == com.gabriel.chronobubble.LightMagic.ARROW) {
            list.add(new Entry(key, t(k + "normal_n", n(Config.HELD_SPEAR_MIN_DAMAGE), n(Config.HELD_SPEAR_DAMAGE), n(Config.LIGHT_ARROW_RANGE),
                    n(Config.LIGHT_ARROW_MANA), sec(Config.LIGHT_ARROW_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(Config.SPEAR_COUNT), n(Config.LIGHT_ARROW_DAMAGE), n(Config.VOLLEY_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.BLADE_SECONDS), n(Config.BLADE_DAMAGE), n(Config.RADIANCE_DARK),
                    n(Config.RADIANCE_BRIGHT), n(Config.BLADE_MANA), sec(Config.BLADE_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.LightMagic.STEP) {
            list.add(new Entry(key, t(k + "normal_n", n(Config.LIGHT_STEP_RANGE), n(Config.LIGHT_STEP_MANA), sec(Config.LIGHT_STEP_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(Config.BEHIND_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.REFLEX_SECONDS), n(Config.REFLEX_DODGES), n(Config.REFLEX_MANA), sec(Config.REFLEX_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.LightMagic.SWORDS) {
            list.add(new Entry(key, t(k + "normal_n", n(Config.SWORDS_COUNT), n(Config.SWORDS_RANGE), n(Config.SWORDS_DAMAGE),
                    n(Config.SWORDS_SECONDS), n(Config.SWORDS_MANA), sec(Config.SWORDS_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(Config.RAIN_COUNT), n(Config.SWORDS_DAMAGE), n(Config.RAIN_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.SHIELD_SECONDS), n(Config.SHIELD_MANA))));
        } else if (spell == com.gabriel.chronobubble.LightMagic.HEAL) {
            list.add(new Entry(key, t(k + "normal_n", n(Config.HEAL_AMOUNT), n(Config.HEAL_MANA), sec(Config.HEAL_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(Config.HEAL_RADIUS), n(Config.HEAL_AROUND_AMOUNT), n(Config.HEAL_AROUND_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.HEAL_RADIUS), n(Config.PURIFY_DAMAGE), n(Config.PURIFY_MANA), sec(Config.PURIFY_COOLDOWN))));
        } else {
            list.add(new Entry(key, t(k + "normal_n", n(Config.FORM_START_MANA), n(Config.FORM_MANA), n(Config.SOLAR_RADIUS),
                    n(Config.SOLAR_DAMAGE), n(Config.SOLAR_DAMAGE_PER_FULGOR), n(Config.SOLAR_HEAL), n(Config.SOLAR_HEAL_PER_FULGOR),
                    sec(Config.FORM_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(Config.BELL_SECONDS), n(Config.BELL_HP), n(Config.BELL_BURST_DAMAGE),
                    n(Config.FLASH_RADIUS), n(Config.FLASH_SECONDS), n(Config.BELL_MANA), sec(Config.BELL_COOLDOWN))));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.PILLAR_DAMAGE), n(Config.PILLAR_RADIUS), n(Config.PILLAR_MANA), sec(Config.PILLAR_COOLDOWN))));
        }
        list.add(new Entry(t("menu.chrono_bubble.light_form"), t("menu.chrono_bubble.light_form_text", pct(Config.FULGOR_DAMAGE), pct(Config.FULGOR_COOLDOWN))));
        list.add(new Entry(t("menu.chrono_bubble.light_time"), t("menu.chrono_bubble.light_time_text", n(Config.STORED_LIGHT_CAP))));
        var p = minecraftPlayer();
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_light",
                fmt(TimeMagic.maxMana(p)), fmt(TimeMagic.manaRegen(p)), n(Config.RADIANCE_DARK), n(Config.RADIANCE_BRIGHT))));
        return list;
    }

    /** Magias da Estrela: descri\u00e7\u00e3o, como usar e o Brilho Estelar. */
    private static List<Entry> antiEntries(int spell) {
        String k = "spell.chrono_bubble." + com.gabriel.chronobubble.AntimagicMagic.NAMES[spell] + ".";
        Component key = t("menu.chrono_bubble.key");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        if (spell == com.gabriel.chronobubble.AntimagicMagic.BLACK_FORM) {
            list.add(new Entry(key, t(k + "normal", n(Config.BLACK_FORM_MIN), n(Config.BLACK_FORM_STRENGTH), n(Config.BLACK_FORM_SPEED),
                    n(Config.BLACK_FORM_COST), String.valueOf(Math.round(Config.COMBO_BONUS.get() * 100)))));
            list.add(new Entry(t("menu.chrono_bubble.shift"), t(k + "shift", n(Config.UNION_MIN), n(Config.UNION_STRENGTH), n(Config.UNION_SPEED),
                    n(Config.UNION_COST), n(Config.UNION_ORBIT_RANGE))));
        } else {
            Component shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
            list.add(new Entry(key, t(k + "normal")));
            switch (spell) {
                case com.gabriel.chronobubble.AntimagicMagic.SLAYER -> {
                    list.add(new Entry(shift, t(k + "shift", n(Config.GUARD_SECONDS), n(Config.GUARD_COST))));
                    list.add(new Entry(alt, t(k + "alt", n(Config.SLAM_RADIUS), n(Config.SLAM_DAMAGE), n(Config.SLAM_COST), sec(Config.SLAM_COOLDOWN))));
                }
                case com.gabriel.chronobubble.AntimagicMagic.DWELLER -> {
                    list.add(new Entry(shift, t(k + "shift", n(Config.ABSORB_SECONDS), n(Config.ABSORB_CAP), n(Config.ABSORB_COST))));
                    list.add(new Entry(alt, t(k + "alt", n(Config.RELEASE_MULTIPLIER), n(Config.RELEASE_RANGE), n(Config.RELEASE_COST), sec(Config.RELEASE_COOLDOWN))));
                }
                case com.gabriel.chronobubble.AntimagicMagic.DESTROYER -> {
                    list.add(new Entry(shift, t(k + "shift", n(Config.CUT_RANGE), n(Config.CUT_COST), sec(Config.CUT_COOLDOWN))));
                    list.add(new Entry(alt, t(k + "alt", n(Config.FAN_RADIUS), n(Config.FAN_DAMAGE), n(Config.FAN_COST), sec(Config.FAN_COOLDOWN))));
                }
                default -> {
                    list.add(new Entry(shift, t(k + "shift", n(Config.WAVE_DAMAGE), n(Config.WAVE_RANGE), n(Config.WAVE_COST), sec(Config.WAVE_COOLDOWN))));
                    list.add(new Entry(alt, t(k + "alt", n(Config.DRAW_DISTANCE), n(Config.DRAW_DAMAGE), n(Config.DRAW_COST), sec(Config.DRAW_COOLDOWN))));
                }
            }
            list.add(new Entry(t("menu.chrono_bubble.antimagic_negate"), t("menu.chrono_bubble.antimagic_negate_text", n(Config.ANTI_NEGATE_GAIN))));
        }
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_antimagic", n(Config.ANTI_MAX_ENERGY),
                n(Config.ANTI_HIT_GAIN), n(Config.ANTI_HURT_GAIN), n(Config.ANTI_REGEN),
                n(Config.ANTI_DEMON_MULTIPLIER), n(Config.ANTI_BOSS_MULTIPLIER))));
        return list;
    }

    private static List<Entry> starEntries(int spell) {
        String k = "spell.chrono_bubble." + com.gabriel.chronobubble.StarMagic.NAMES[spell] + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        if (spell == com.gabriel.chronobubble.StarMagic.STAR) {
            list.add(new Entry(key, t(k + "normal_n", n(Config.STAR_RANGE), n(Config.STAR_SECONDS), n(Config.STAR_MAX), n(Config.STAR_SHOT_RANGE),
                    n(Config.STAR_DAMAGE), sec(Config.STAR_SHOT_TICKS), n(Config.STAR_MANA))));
            list.add(new Entry(shift, t(k + "shift_n", n(Config.CONSTELLATION_MANA), n(Config.ORBIT_MANA), sec(Config.ORBIT_REGEN), n(Config.FLIGHT_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.FALLING_DAMAGE), n(Config.FALLING_RADIUS), n(Config.FALLING_MANA), sec(Config.FALLING_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.StarMagic.CONJUNCTION) {
            list.add(new Entry(key, t(k + "normal_n", n(Config.CONJUNCTION_RANGE), n(Config.CONJUNCTION_MANA), sec(Config.CONJUNCTION_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n")));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.GARDEN_RADIUS), n(Config.GARDEN_SECONDS), n(Config.GARDEN_MANA), sec(Config.GARDEN_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.StarMagic.HASTA) {
            list.add(new Entry(key, t(k + "normal_n", n(Config.HASTA_DAMAGE), n(Config.HASTA_RANGE), n(Config.HASTA_MANA), sec(Config.HASTA_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(Config.HASTA_SPLIT_DAMAGE))));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.HASTA_MAJOR_MANA), sec(Config.HASTA_MAJOR_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.StarMagic.FLAGELLUM) {
            list.add(new Entry(key, t(k + "normal_n", n(Config.WHIP_RADIUS), n(Config.WHIP_DAMAGE), n(Config.WHIP_MANA), sec(Config.WHIP_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n")));
            list.add(new Entry(alt, t(k + "alt_n", n(Config.LASSO_RANGE), n(Config.LASSO_SECONDS))));
        } else {
            list.add(new Entry(key, t(k + "normal_n", n(Config.SCUTUM_HP), n(Config.SCUTUM_SECONDS), n(Config.SCUTUM_MANA), sec(Config.SCUTUM_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n")));
            list.add(new Entry(alt, t(k + "alt_n")));
        }
        if (spell >= com.gabriel.chronobubble.StarMagic.HASTA && spell <= com.gabriel.chronobubble.StarMagic.SCUTUM) {
            list.add(new Entry(t("menu.chrono_bubble.quartile"), t("menu.chrono_bubble.quartile_text", n(Config.QUARTILE_RANGE))));
        }
        var p = minecraftPlayer();
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_star",
                fmt(TimeMagic.maxMana(p)), fmt(TimeMagic.manaRegen(p)), n(Config.BRILLIANCE_NIGHT), n(Config.BRILLIANCE_DAY), n(Config.BRILLIANCE_HIDDEN))));
        return list;
    }

    private static List<Entry> lightningEntries(int spell) {
        String k = "spell.chrono_bubble." + LightningSpells.nameOf(spell) + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        switch (spell) {
            case LightningSpells.DISCHARGE -> {
                list.add(new Entry(key, t(k + "normal_n", n(Config.BOLT_RANGE), n(Config.BOLT_DAMAGE), n(Config.BOLT_MANA), n(Config.BOLT_CHARGE), sec(Config.BOLT_COOLDOWN))));
                list.add(new Entry(shift, t(k + "shift_n", n(Config.TENJOLIA_DAMAGE), n(Config.TENJOLIA_RANGE), n(Config.TENJOLIA_MANA), n(Config.TENJOLIA_CHARGE), sec(Config.TENJOLIA_COOLDOWN))));
                list.add(new Entry(alt, t(k + "alt_n", sec(Config.SKY_WARN_TICKS), n(Config.SKY_RANGE), n(Config.SKY_DAMAGE), n(Config.SKY_RADIUS), n(Config.SKY_MANA), n(Config.SKY_CHARGE), sec(Config.SKY_COOLDOWN))));
            }
            case LightningSpells.FLASH_STEP -> {
                list.add(new Entry(key, t(k + "normal_n", n(Config.DASH_DISTANCE), n(Config.DASH_MANA), n(Config.DASH_CHARGE), sec(Config.DASH_COOLDOWN))));
                list.add(new Entry(shift, t(k + "shift_n", sec(Config.DOUBLE_DASH_WINDOW))));
                list.add(new Entry(alt, t(k + "alt_n", n(Config.PIERCE_DAMAGE), n(Config.PIERCE_MANA), n(Config.PIERCE_CHARGE), sec(Config.PIERCE_COOLDOWN),
                        n(Config.KERAUNOS_DAMAGE), n(Config.KERAUNOS_CHARGE))));
            }
            case LightningSpells.MANTLE -> {
                list.add(new Entry(key, t(k + "normal_n", pct(Config.MANTLE_SPEED), pct(Config.MANTLE_ATTACK_SPEED),
                        n(Config.MANTLE_PUNCH_DAMAGE), n(Config.MANTLE_MANA), n(Config.MANTLE_CHARGE))));
                list.add(new Entry(shift, t(k + "shift_n", n(Config.ORB_DAMAGE), n(Config.ORB_PULL_RADIUS), n(Config.ORB_MANA), n(Config.ORB_CHARGE), sec(Config.ORB_COOLDOWN))));
                list.add(new Entry(alt, t(k + "alt_n", n(Config.BARRAGE_COUNT), n(Config.BARRAGE_CHARGE), sec(Config.BARRAGE_COOLDOWN))));
            }
            case LightningSpells.STATIC_FIELD -> {
                list.add(new Entry(key, t(k + "normal_n", n(Config.FIELD_RADIUS), n(Config.FIELD_DAMAGE), n(Config.FIELD_MANA), n(Config.FIELD_CHARGE))));
                list.add(new Entry(shift, t(k + "shift_n")));
                list.add(new Entry(alt, t(k + "alt_n", sec(Config.SALIM_CHARGE_TICKS), n(Config.SALIM_MIN_DAMAGE), n(Config.SALIM_MAX_DAMAGE), n(Config.SALIM_RADIUS),
                        n(Config.SALIM_MANA), n(Config.SALIM_CHARGE), sec(Config.SALIM_COOLDOWN))));
            }
            case LightningSpells.STORM -> {
                list.add(new Entry(key, t(k + "normal_n", n(Config.STORM_BOLTS), n(Config.STORM_RADIUS), n(Config.STORM_DAMAGE),
                        n(Config.STORM_MANA), n(Config.STORM_CHARGE), sec(Config.STORM_COOLDOWN))));
                list.add(new Entry(shift, t(k + "shift_n", n(Config.NADARAS_CIRCLES), n(Config.NADARAS_DAMAGE), n(Config.NADARAS_MANA), n(Config.NADARAS_CHARGE), sec(Config.NADARAS_COOLDOWN))));
                list.add(new Entry(alt, t(k + "alt_n", n(Config.STORM_SUSTAIN_CHARGE), sec(Config.STORM_SUSTAIN_COOLDOWN))));
            }
            default -> {
            }
        }
        if (spell != LightningSpells.MANTLE) {
            list.add(new Entry(t("menu.chrono_bubble.wet"), t("menu.chrono_bubble.wet_text", n(Config.WET_MULTIPLIER), n(Config.CHARGE_PER_HIT))));
        }
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_lightning",
                fmt(TimeMagic.maxMana(minecraftPlayer())), fmt(TimeMagic.manaRegen(minecraftPlayer())), n(Config.MAX_CHARGE),
                sec(Config.CHARGE_REGEN_TICKS), n(Config.CHARGE_RAIN_MULTIPLIER))));
        return list;
    }

    /** O texto de cada magia, com os valores da config. */
    private static List<Entry> entries(int spell) {
        String k = "spell.chrono_bubble." + CombatSlots.nameOf(spell) + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        switch (spell) {
            case Payloads.STASIS -> {
                list.add(new Entry(key, t(k + "normal", n(Config.PUNCH_ARMED_SECONDS), n(Config.STASIS_SECONDS), n(Config.PUNCH_MANA), n(Config.PUNCH_TIME))));
                list.add(new Entry(shift, t(k + "shift", n(Config.THROW_MANA), n(Config.THROW_TIME), sec(Config.THROW_COOLDOWN_TICKS))));
                list.add(new Entry(alt, t(k + "alt", n(Config.SUSTAIN_MANA_PER_SECOND), n(Config.SUSTAIN_RANGE))));
                if (Config.AGING_ENABLED.get()) list.add(new Entry(t("menu.chrono_bubble.aging"), t(k + "aging", n(Config.AGING_TIME_PER_HP))));
            }
            case Payloads.STEAL -> {
                list.add(new Entry(key, t(k + "normal", n(Config.STEAL_PUNCH_DAMAGE), n(Config.STEAL_PUNCH_TIME), n(Config.STEAL_PUNCH_MANA))));
                list.add(new Entry(shift, t(k + "shift", pct(Config.STEAL_THROW_FRACTION), n(Config.STEAL_THROW_CAP), n(Config.STEAL_TIME_PER_HP), n(Config.STEAL_THROW_MANA), sec(Config.THROW_COOLDOWN_TICKS))));
                list.add(new Entry(alt, t(k + "alt", n(Config.ROT_REACH), n(Config.ROT_DAMAGE), n(Config.ROT_SECONDS), n(Config.ROT_TIME), n(Config.ROT_MANA), sec(Config.ROT_COOLDOWN_TICKS))));
            }
            case Payloads.HOP -> {
                list.add(new Entry(key, t(k + "normal", n(Config.HOP_DISTANCE), n(Config.HOP_MANA), n(Config.HOP_TIME), sec(Config.HOP_COOLDOWN_TICKS))));
                list.add(new Entry(shift, t(k + "shift", n(Config.ACCEL_SECONDS), n(Config.ACCEL_LEVEL), n(Config.ACCEL_MANA), n(Config.ACCEL_TIME), sec(Config.ACCEL_COOLDOWN_TICKS))));
                list.add(new Entry(alt, t(k + "alt", n(Config.DECAY_REACH), n(Config.DECAY_DAMAGE), n(Config.DECAY_SECONDS), n(Config.DECAY_GROW_RADIUS), n(Config.DECAY_MANA), n(Config.DECAY_TIME), sec(Config.DECAY_COOLDOWN_TICKS))));
            }
            case Payloads.ZONE -> {
                list.add(new Entry(key, t(k + "normal", n(Config.ZONE_RADIUS), sec(Config.ZONE_DISSOLVE_TICKS), n(Config.ZONE_MANA_PER_SECOND))));
                list.add(new Entry(shift, t(k + "shift", n(Config.REVERSAL_REACH), n(Config.REVERSAL_WINDOW_SECONDS), n(Config.REVERSAL_CAP), n(Config.REVERSAL_MANA), n(Config.REVERSAL_TIME), sec(Config.REVERSAL_COOLDOWN_TICKS))));
            }
            case Payloads.GRIGORA -> {
                list.add(new Entry(key, t(k + "normal", n(Config.GRIGORA_RADIUS), n(Config.STASIS_SECONDS), n(Config.GRIGORA_MANA), n(Config.GRIGORA_TIME), sec(Config.GRIGORA_COOLDOWN_TICKS))));
                list.add(new Entry(shift, t(k + "shift", n(Config.SUSTAIN_MANA_PER_SECOND))));
                list.add(new Entry(alt, t(k + "alt", n(Config.ANASTASIS_RADIUS), n(Config.ANASTASIS_MEMORY_SECONDS), n(Config.REVERSAL_WINDOW_SECONDS), n(Config.REVERSAL_CAP), n(Config.ANASTASIS_MANA), n(Config.ANASTASIS_TIME), sec(Config.ANASTASIS_COOLDOWN_TICKS))));
            }
            default -> {
            }
        }
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_text",
                fmt(TimeMagic.maxMana(minecraftPlayer())), fmt(TimeMagic.manaRegen(minecraftPlayer())), n(Config.MAX_TIME), sec(Config.TIME_REGEN_TICKS))));
        return list;
    }
}
