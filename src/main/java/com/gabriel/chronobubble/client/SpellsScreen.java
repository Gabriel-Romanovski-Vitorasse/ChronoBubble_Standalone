package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.AntimagicConfig;
import com.gabriel.chronobubble.TimeConfig;
import com.gabriel.chronobubble.ManaMethodConfig;
import com.gabriel.chronobubble.ManaMethodRules;
import com.gabriel.chronobubble.SpatialConfig;
import com.gabriel.chronobubble.StarConfig;
import com.gabriel.chronobubble.LightConfig;
import com.gabriel.chronobubble.TransmutationConfig;
import com.gabriel.chronobubble.LightningAmp;
import com.gabriel.chronobubble.LightningConfig;
import com.gabriel.chronobubble.CoreConfig;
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

    /** A magia do jogador quando o menu abriu: dá as abas, os ícones e os textos. */
    private final ClientMagicSchool school;

    public SpellsScreen() {
        super(Component.translatable("menu.chrono_bubble.title_" + TimeMagic.magic(net.minecraft.client.Minecraft.getInstance().player)));
        this.school = ClientMagicSchools.of(net.minecraft.client.Minecraft.getInstance().player);
    }

    /** Quantas abas (habilidades) mostrar. */
    private int tabCount() {
        return school.spellCount();
    }

    /** Nome (chave) da habilidade no slot lógico {@code spell}. */
    private String spellName(int spell) {
        return school.spellName(spell);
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
        if (com.gabriel.chronobubble.Magic.SPATIAL.equals(TimeMagic.magic(minecraftPlayer())))
            addRenderableWidget(Button.builder(Component.translatable("menu.chrono_bubble.marks_open"), btn -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new SpatialMarksScreen(this)))
                    .bounds(px + pw - PAD - 110, py + 4, 110, 16).build());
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
        for (Entry e : school.entries(selected)) {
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

    record Entry(Component header, Component text) {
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
    static List<Entry> frogEntries(int spell) {
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        switch (spell) {
            case 1 -> {
                list.add(new Entry(null, t("spell.chrono_bubble.disguise.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.disguise.normal_n", n(TransmutationConfig.HEX_RANGE), n(TransmutationConfig.DISGUISE_SECONDS),
                        n(TransmutationConfig.DISGUISE_MANA), sec(TransmutationConfig.DISGUISE_COOLDOWN))));
                list.add(new Entry(shift, t("spell.chrono_bubble.disguise.shift_n")));
                list.add(new Entry(alt, t("spell.chrono_bubble.disguise.alt_n")));
                list.add(new Entry(t("menu.chrono_bubble.disguise_powers"), t("menu.chrono_bubble.disguise_powers_text")));
            }
            case 2 -> {
                list.add(new Entry(null, t("spell.chrono_bubble.size.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.size.normal_n", n(TransmutationConfig.SIZE_SECONDS), n(TransmutationConfig.SIZE_MANA), sec(TransmutationConfig.SIZE_COOLDOWN))));
                list.add(new Entry(shift, t("spell.chrono_bubble.size.shift_n", n(TransmutationConfig.SIZE_SECONDS), n(TransmutationConfig.SIZE_MANA))));
                list.add(new Entry(alt, t("spell.chrono_bubble.size.alt_n", n(TransmutationConfig.SHRINK_SECONDS), n(TransmutationConfig.SHRINK_MANA))));
            }
            case 3 -> {
                list.add(new Entry(null, t("spell.chrono_bubble.alchemy.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.alchemy.normal_n", n(TransmutationConfig.ALCHEMY_RADIUS), n(TransmutationConfig.ALCHEMY_SECONDS),
                        n(TransmutationConfig.ALCHEMY_MANA), sec(TransmutationConfig.ALCHEMY_COOLDOWN))));
                list.add(new Entry(shift, t("spell.chrono_bubble.alchemy.shift_n", n(TransmutationConfig.BRIDGE_LENGTH), n(TransmutationConfig.BRIDGE_MANA))));
                list.add(new Entry(alt, t("spell.chrono_bubble.alchemy.alt_n", n(TransmutationConfig.WALL_MANA))));
                list.add(new Entry(t("menu.chrono_bubble.alchemy_rules"), t("menu.chrono_bubble.alchemy_rules_text")));
            }
            case 4 -> {
                list.add(new Entry(null, t("spell.chrono_bubble.matter_golem.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.matter_golem.normal_n", n(TransmutationConfig.GOLEM_SECONDS), n(TransmutationConfig.GOLEM_MANA),
                        sec(TransmutationConfig.GOLEM_COOLDOWN))));
                list.add(new Entry(shift, t("spell.chrono_bubble.matter_golem.shift_n")));
                list.add(new Entry(alt, t("spell.chrono_bubble.matter_golem.alt_n")));
                list.add(new Entry(t("menu.chrono_bubble.golem_kinds"), t("menu.chrono_bubble.golem_kinds_text")));
            }
            default -> {
                list.add(new Entry(null, t("spell.chrono_bubble.frog_hex.desc")));
                list.add(new Entry(key, t("spell.chrono_bubble.frog_hex.normal_n", n(TransmutationConfig.HEX_RANGE), n(TransmutationConfig.HEX_MOB_SECONDS),
                        n(TransmutationConfig.HEX_PLAYER_SECONDS), n(TransmutationConfig.HEX_MANA), sec(TransmutationConfig.HEX_COOLDOWN))));
                list.add(new Entry(t("menu.chrono_bubble.frog_form"), t("menu.chrono_bubble.frog_form_text")));
            }
        }
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_transmutation",
                fmt(TimeMagic.maxMana(minecraftPlayer())), fmt(TimeMagic.manaRegen(minecraftPlayer())))));
        return list;
    }

    /** Magias da luz: descri\u00e7\u00e3o, como usar e a Radi\u00e2ncia. */
    static List<Entry> lightEntries(int spell) {
        String k = "spell.chrono_bubble." + com.gabriel.chronobubble.LightMagic.NAMES[spell] + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        if (spell == com.gabriel.chronobubble.LightMagic.ARROW) {
            list.add(new Entry(key, t(k + "normal_n", n(LightConfig.HELD_SPEAR_MIN_DAMAGE), n(LightConfig.HELD_SPEAR_DAMAGE), n(LightConfig.LIGHT_ARROW_RANGE),
                    n(LightConfig.LIGHT_ARROW_MANA), sec(LightConfig.LIGHT_ARROW_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(LightConfig.SPEAR_COUNT), n(LightConfig.LIGHT_ARROW_DAMAGE), n(LightConfig.VOLLEY_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(LightConfig.BLADE_SECONDS), n(LightConfig.BLADE_DAMAGE), n(LightConfig.RADIANCE_DARK),
                    n(LightConfig.RADIANCE_BRIGHT), n(LightConfig.BLADE_MANA), sec(LightConfig.BLADE_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.LightMagic.STEP) {
            list.add(new Entry(key, t(k + "normal_n", n(LightConfig.LIGHT_STEP_RANGE), n(LightConfig.LIGHT_STEP_MANA), sec(LightConfig.LIGHT_STEP_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(LightConfig.BEHIND_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(LightConfig.REFLEX_SECONDS), n(LightConfig.REFLEX_DODGES), n(LightConfig.REFLEX_MANA), sec(LightConfig.REFLEX_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.LightMagic.SWORDS) {
            list.add(new Entry(key, t(k + "normal_n", n(LightConfig.SWORDS_COUNT), n(LightConfig.SWORDS_RANGE), n(LightConfig.SWORDS_DAMAGE),
                    n(LightConfig.SWORDS_SECONDS), n(LightConfig.SWORDS_MANA), sec(LightConfig.SWORDS_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(LightConfig.RAIN_COUNT), n(LightConfig.SWORDS_DAMAGE), n(LightConfig.RAIN_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(LightConfig.SHIELD_SECONDS), n(LightConfig.SHIELD_MANA))));
        } else if (spell == com.gabriel.chronobubble.LightMagic.HEAL) {
            list.add(new Entry(key, t(k + "normal_n", n(LightConfig.HEAL_AMOUNT), n(LightConfig.HEAL_MANA), sec(LightConfig.HEAL_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(LightConfig.HEAL_RADIUS), n(LightConfig.HEAL_AROUND_AMOUNT), n(LightConfig.HEAL_AROUND_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(LightConfig.HEAL_RADIUS), n(LightConfig.PURIFY_DAMAGE), n(LightConfig.PURIFY_MANA), sec(LightConfig.PURIFY_COOLDOWN))));
        } else {
            list.add(new Entry(key, t(k + "normal_n", n(LightConfig.FORM_START_MANA), n(LightConfig.FORM_MANA), n(LightConfig.SOLAR_RADIUS),
                    n(LightConfig.SOLAR_DAMAGE), n(LightConfig.SOLAR_DAMAGE_PER_FULGOR), n(LightConfig.SOLAR_HEAL), n(LightConfig.SOLAR_HEAL_PER_FULGOR),
                    sec(LightConfig.FORM_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(LightConfig.BELL_SECONDS), n(LightConfig.BELL_HP), n(LightConfig.BELL_BURST_DAMAGE),
                    n(LightConfig.FLASH_RADIUS), n(LightConfig.FLASH_SECONDS), n(LightConfig.BELL_MANA), sec(LightConfig.BELL_COOLDOWN))));
            list.add(new Entry(alt, t(k + "alt_n", n(LightConfig.PILLAR_DAMAGE), n(LightConfig.PILLAR_RADIUS), n(LightConfig.PILLAR_MANA), sec(LightConfig.PILLAR_COOLDOWN))));
        }
        list.add(new Entry(t("menu.chrono_bubble.light_form"), t("menu.chrono_bubble.light_form_text", pct(LightConfig.FULGOR_DAMAGE), pct(LightConfig.FULGOR_COOLDOWN))));
        list.add(new Entry(t("menu.chrono_bubble.light_time"), t("menu.chrono_bubble.light_time_text", n(LightConfig.STORED_LIGHT_CAP))));
        var p = minecraftPlayer();
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_light",
                fmt(TimeMagic.maxMana(p)), fmt(TimeMagic.manaRegen(p)), n(LightConfig.RADIANCE_DARK), n(LightConfig.RADIANCE_BRIGHT))));
        return list;
    }

    /** Magias da Estrela: descri\u00e7\u00e3o, como usar e o Brilho Estelar. */
    static List<Entry> antiEntries(int spell) {
        String k = "spell.chrono_bubble." + com.gabriel.chronobubble.AntimagicMagic.NAMES[spell] + ".";
        Component key = t("menu.chrono_bubble.key");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        if (spell == com.gabriel.chronobubble.AntimagicMagic.BLACK_FORM) {
            list.add(new Entry(key, t(k + "normal", n(AntimagicConfig.BLACK_FORM_MIN), n(AntimagicConfig.BLACK_FORM_STRENGTH), n(AntimagicConfig.BLACK_FORM_SPEED),
                    n(AntimagicConfig.BLACK_FORM_COST), String.valueOf(Math.round(AntimagicConfig.COMBO_BONUS.get() * 100)))));
            list.add(new Entry(t("menu.chrono_bubble.shift"), t(k + "shift", n(AntimagicConfig.UNION_MIN), n(AntimagicConfig.UNION_STRENGTH), n(AntimagicConfig.UNION_SPEED),
                    n(AntimagicConfig.UNION_COST), n(AntimagicConfig.UNION_ORBIT_RANGE))));
        } else {
            Component shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
            list.add(new Entry(key, t(k + "normal")));
            switch (spell) {
                case com.gabriel.chronobubble.AntimagicMagic.SLAYER -> {
                    list.add(new Entry(shift, t(k + "shift", n(AntimagicConfig.GUARD_SECONDS), n(AntimagicConfig.GUARD_COST))));
                    list.add(new Entry(alt, t(k + "alt", n(AntimagicConfig.SLAM_RADIUS), n(AntimagicConfig.SLAM_DAMAGE), n(AntimagicConfig.SLAM_COST), sec(AntimagicConfig.SLAM_COOLDOWN))));
                }
                case com.gabriel.chronobubble.AntimagicMagic.DWELLER -> {
                    list.add(new Entry(shift, t(k + "shift", n(AntimagicConfig.ABSORB_SECONDS), n(AntimagicConfig.ABSORB_CAP), n(AntimagicConfig.ABSORB_COST))));
                    list.add(new Entry(alt, t(k + "alt", n(AntimagicConfig.RELEASE_MULTIPLIER), n(AntimagicConfig.RELEASE_RANGE), n(AntimagicConfig.RELEASE_COST), sec(AntimagicConfig.RELEASE_COOLDOWN))));
                }
                case com.gabriel.chronobubble.AntimagicMagic.DESTROYER -> {
                    list.add(new Entry(shift, t(k + "shift", n(AntimagicConfig.CUT_RANGE), n(AntimagicConfig.CUT_COST), sec(AntimagicConfig.CUT_COOLDOWN))));
                    list.add(new Entry(alt, t(k + "alt", n(AntimagicConfig.FAN_RADIUS), n(AntimagicConfig.FAN_DAMAGE), n(AntimagicConfig.FAN_COST), sec(AntimagicConfig.FAN_COOLDOWN))));
                }
                default -> {
                    list.add(new Entry(shift, t(k + "shift", n(AntimagicConfig.WAVE_DAMAGE), n(AntimagicConfig.WAVE_RANGE), n(AntimagicConfig.WAVE_COST), sec(AntimagicConfig.WAVE_COOLDOWN))));
                    list.add(new Entry(alt, t(k + "alt", n(AntimagicConfig.DRAW_DISTANCE), n(AntimagicConfig.DRAW_DAMAGE), n(AntimagicConfig.DRAW_COST), sec(AntimagicConfig.DRAW_COOLDOWN))));
                }
            }
            list.add(new Entry(t("menu.chrono_bubble.antimagic_negate"), t("menu.chrono_bubble.antimagic_negate_text", n(AntimagicConfig.ANTI_NEGATE_GAIN))));
        }
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_antimagic", n(AntimagicConfig.ANTI_MAX_ENERGY),
                n(AntimagicConfig.ANTI_HIT_GAIN), n(AntimagicConfig.ANTI_HURT_GAIN), n(AntimagicConfig.ANTI_REGEN),
                n(AntimagicConfig.ANTI_DEMON_MULTIPLIER), n(AntimagicConfig.ANTI_BOSS_MULTIPLIER))));
        return list;
    }

    private static String prismSize(int stage) {
        double[] s = ManaMethodRules.prism(stage, SpatialConfig.PRISM_WIDTH.get(), SpatialConfig.PRISM_HEIGHT.get(), SpatialConfig.PRISM_LENGTH.get());
        return fmt((float) s[0]) + "×" + fmt((float) s[1]) + "×" + fmt((float) s[2]);
    }

    private static String cubeSize(int stage) {
        return String.valueOf(ManaMethodRules.cube(stage, SpatialConfig.BIG_CUBE_SIZE.get() | 1));
    }

    /** O que o Mana Method dá à magia, nos três estágios. */
    private static Component amplified(int spell) {
        return switch (spell) {
            case com.gabriel.chronobubble.SpatialMagic.CUT -> t("menu.chrono_bubble.mana_method_cut", stages(s -> ManaMethodRules.cutRange(s, SpatialConfig.CUT_RANGE.get()),
                    s -> ManaMethodRules.cutDamage(s, SpatialConfig.CUT_DAMAGE.get()), s -> ManaMethodRules.step(s, SpatialConfig.STEP_RANGE.get())));
            case com.gabriel.chronobubble.SpatialMagic.ORBS -> t("menu.chrono_bubble.mana_method_orbs", stages(s -> ManaMethodRules.orbs(s, SpatialConfig.ORBS_COUNT.get())));
            case com.gabriel.chronobubble.SpatialMagic.DOMINION -> t("menu.chrono_bubble.mana_method_dominion", stages(s -> ManaMethodRules.barrier(s, SpatialConfig.BARRIER_RADIUS.get()),
                    s -> ManaMethodRules.hold(s, SpatialConfig.BARRIER_HOLD.get()), s -> ManaMethodRules.dissipate(s, SpatialConfig.DISSIPATE_SIZE.get()),
                    s -> ManaMethodRules.portal(s, SpatialConfig.PORTAL_OPEN_TICKS.get()) / 20.0D));
            default -> t("menu.chrono_bubble.mana_method_third", stages(s -> ManaMethodRules.third(s, SpatialConfig.THIRD_RADIUS.get()),
                    s -> ManaMethodRules.punch(s, SpatialConfig.THIRD_BLADE_INTERVAL.get()) / 20.0D));
        };
    }

    /** O mesmo, para as cinco magias do Relâmpago. */
    private static Component amplifiedLightning(int spell) {
        return t("menu.chrono_bubble.mana_method_lightning_" + spell, switch (spell) {
            case LightningSpells.DISCHARGE -> stages(s -> LightningAmp.boltRange(s, LightningConfig.BOLT_RANGE.get()), s -> LightningAmp.boltDamage(s, LightningConfig.BOLT_DAMAGE.get()),
                    LightningAmp::homing, s -> LightningAmp.skyDamage(s, LightningConfig.SKY_DAMAGE.get()), s -> LightningAmp.skyRadius(s, LightningConfig.SKY_RADIUS.get()));
            case LightningSpells.MANTLE -> stages(s -> LightningAmp.punch(s, LightningConfig.MANTLE_PUNCH_DAMAGE.get()), s -> LightningAmp.pull(s, LightningConfig.ORB_PULL_RADIUS.get()),
                    s -> LightningAmp.barrage(s, LightningConfig.BARRAGE_COUNT.get()));
            case LightningSpells.STATIC_FIELD -> stages(s -> LightningAmp.field(s, LightningConfig.FIELD_RADIUS.get()), s -> LightningAmp.salimDamage(s, LightningConfig.SALIM_MAX_DAMAGE.get()),
                    s -> LightningAmp.salimRadius(s, LightningConfig.SALIM_RADIUS.get()));
            case LightningSpells.STORM -> stages(s -> LightningAmp.stormBolts(s, LightningConfig.STORM_BOLTS.get()), s -> LightningAmp.stormRadius(s, LightningConfig.STORM_RADIUS.get()),
                    s -> LightningAmp.circles(s, LightningConfig.NADARAS_CIRCLES.get()));
            default -> new Object[0];                                        // o Passo não tem números da config
        });
    }

    /** Os números de cada conta nos estágios 1, 2 e 3, em ordem. */
    private static Object[] stages(java.util.function.IntToDoubleFunction... rules) {
        Object[] out = new Object[rules.length * 3];
        for (int i = 0; i < out.length; i++) out[i] = fmt((float) rules[i / 3].applyAsDouble(i % 3 + 1));
        return out;
    }

    /** As cinco magias espaciais, com os números da config. */
    static List<Entry> spatialEntries(int spell) {
        String k = "spell.chrono_bubble." + com.gabriel.chronobubble.SpatialMagic.NAMES[spell] + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        if (spell == com.gabriel.chronobubble.SpatialMagic.CUT) {
            list.add(new Entry(key, t(k + "normal_n", n(SpatialConfig.CUT_DAMAGE), n(SpatialConfig.CUT_RANGE),
                    Math.round(SpatialConfig.CUT_PIERCE.get() * 100), n(SpatialConfig.CUT_MANA), sec(SpatialConfig.CUT_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(SpatialConfig.STEP_RANGE), n(SpatialConfig.STEP_MANA), sec(SpatialConfig.STEP_COOLDOWN))));
            list.add(new Entry(alt, t(k + "alt_n", n(SpatialConfig.SEQUENCE_BASE), n(SpatialConfig.SEQUENCE_MAX_EXTRA),
                    n(SpatialConfig.SEQUENCE_MANA), sec(SpatialConfig.SEQUENCE_COOLDOWN))));
            list.add(new Entry(t("menu.chrono_bubble.spatial_fragments"), t("menu.chrono_bubble.spatial_fragments_text",
                    n(SpatialConfig.FRAGMENTS_MAX), n(SpatialConfig.SEQUENCE_MAX_EXTRA), n(SpatialConfig.ERASE_RETURN_SECONDS))));
        } else if (spell == com.gabriel.chronobubble.SpatialMagic.ORBS) {
            list.add(new Entry(key, t(k + "normal_n", n(SpatialConfig.ORBS_COUNT), n(SpatialConfig.ORBS_RANGE), n(SpatialConfig.ORBS_DAMAGE),
                    Math.round(SpatialConfig.CUT_PIERCE.get() * 100), n(SpatialConfig.ORBS_MANA), sec(SpatialConfig.ORBS_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", sec(SpatialConfig.GUARD_TICKS), n(SpatialConfig.GUARD_RADIUS), n(SpatialConfig.GUARD_MANA),
                    sec(SpatialConfig.GUARD_COOLDOWN))));
            list.add(new Entry(alt, t(k + "alt_n", n(SpatialConfig.ORBS_COUNT), n(SpatialConfig.FOCUS_RANGE), n(SpatialConfig.FOCUS_MANA),
                    sec(SpatialConfig.FOCUS_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.SpatialMagic.CUBE) {
            list.add(new Entry(key, t(k + "normal_n", n(SpatialConfig.PRISM_WIDTH), n(SpatialConfig.PRISM_HEIGHT), n(SpatialConfig.PRISM_LENGTH),
                    n(SpatialConfig.PRISM_DAMAGE), n(SpatialConfig.ERASE_RETURN_SECONDS), n(SpatialConfig.PRISM_MANA), sec(SpatialConfig.PRISM_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", sec(SpatialConfig.PRISON_TICKS), n(SpatialConfig.PRISON_RANGE), n(SpatialConfig.PRISON_MANA),
                    sec(SpatialConfig.PRISON_COOLDOWN))));
            list.add(new Entry(alt, t(k + "alt_n", n(SpatialConfig.BIG_CUBE_SIZE), n(SpatialConfig.BIG_CUBE_RANGE), n(SpatialConfig.BIG_CUBE_DAMAGE),
                    n(SpatialConfig.BIG_CUBE_FRAGMENTS), n(SpatialConfig.BIG_CUBE_MANA), sec(SpatialConfig.BIG_CUBE_COOLDOWN))));
            if (ManaMethodConfig.ENABLED.get()) {
                list.add(new Entry(t("menu.chrono_bubble.mana_method", ChronoBubbleClient.MANA_KEY.getTranslatedKeyMessage()), t("menu.chrono_bubble.mana_method_text",
                        sec(ManaMethodConfig.STAGE_1), sec(ManaMethodConfig.STAGE_2), sec(ManaMethodConfig.STAGE_3), sec(ManaMethodConfig.READY_TICKS))));
                list.add(new Entry(null, t("menu.chrono_bubble.mana_method_cube", prismSize(1), prismSize(2), prismSize(3), cubeSize(1), cubeSize(2), cubeSize(3),
                        fmt(ManaMethodRules.bonus(1)), fmt(ManaMethodRules.bonus(2)), fmt(ManaMethodRules.bonus(3)), String.valueOf(ManaMethodRules.MAX_ERASED))));
            }
        } else if (spell == com.gabriel.chronobubble.SpatialMagic.DOMINION) {
            list.add(new Entry(key, t(k + "normal_n", n(SpatialConfig.BARRIER_RADIUS), n(SpatialConfig.BARRIER_MANA_PER_SECOND))));
            list.add(new Entry(shift, t(k + "shift_n", n(SpatialConfig.DISSIPATE_SIZE), n(SpatialConfig.DISSIPATE_RANGE), n(SpatialConfig.DISSIPATE_MANA),
                    sec(SpatialConfig.DISSIPATE_COOLDOWN))));
            list.add(new Entry(alt, t(k + "alt_n", sec(SpatialConfig.PORTAL_OPEN_TICKS), n(SpatialConfig.PORTAL_MANA), sec(SpatialConfig.PORTAL_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.SpatialMagic.THIRD) {
            list.add(new Entry(key, t(k + "normal_n", n(SpatialConfig.THIRD_RANGE), n(SpatialConfig.THIRD_RADIUS), sec(SpatialConfig.THIRD_TICKS),
                    n(SpatialConfig.THIRD_MANA), sec(SpatialConfig.THIRD_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(SpatialConfig.DELETE_BASE_DAMAGE), n(SpatialConfig.DELETE_DAMAGE_PER_FRAGMENT),
                    n(SpatialConfig.DELETE_BASE_RADIUS), n(SpatialConfig.DELETE_MAX_RADIUS), n(SpatialConfig.DELETE_MANA), sec(SpatialConfig.DELETE_COOLDOWN))));
            list.add(new Entry(alt, t(k + "alt_n", n(SpatialConfig.CALL_MANA), sec(SpatialConfig.CALL_COOLDOWN))));
        } else {
            list.add(new Entry(t("menu.chrono_bubble.soon"), t("menu.chrono_bubble.spatial_soon_text")));
        }
        if (ManaMethodConfig.ENABLED.get() && spell != com.gabriel.chronobubble.SpatialMagic.CUBE)
            list.add(new Entry(t("menu.chrono_bubble.mana_method", ChronoBubbleClient.MANA_KEY.getTranslatedKeyMessage()), amplified(spell)));
        return list;
    }

    static List<Entry> starEntries(int spell) {
        String k = "spell.chrono_bubble." + com.gabriel.chronobubble.StarMagic.NAMES[spell] + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        if (spell == com.gabriel.chronobubble.StarMagic.STAR) {
            list.add(new Entry(key, t(k + "normal_n", n(StarConfig.STAR_RANGE), n(StarConfig.STAR_SECONDS), n(StarConfig.STAR_MAX), n(StarConfig.STAR_SHOT_RANGE),
                    n(StarConfig.STAR_DAMAGE), sec(StarConfig.STAR_SHOT_TICKS), n(StarConfig.STAR_MANA))));
            list.add(new Entry(shift, t(k + "shift_n", n(StarConfig.CONSTELLATION_MANA), n(StarConfig.ORBIT_MANA), sec(StarConfig.ORBIT_REGEN), n(StarConfig.FLIGHT_MANA))));
            list.add(new Entry(alt, t(k + "alt_n", n(StarConfig.FALLING_DAMAGE), n(StarConfig.FALLING_RADIUS), n(StarConfig.FALLING_MANA), sec(StarConfig.FALLING_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.StarMagic.CONJUNCTION) {
            list.add(new Entry(key, t(k + "normal_n", n(StarConfig.CONJUNCTION_RANGE), n(StarConfig.CONJUNCTION_MANA), sec(StarConfig.CONJUNCTION_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n")));
            list.add(new Entry(alt, t(k + "alt_n", n(StarConfig.GARDEN_RADIUS), n(StarConfig.GARDEN_SECONDS), n(StarConfig.GARDEN_MANA), sec(StarConfig.GARDEN_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.StarMagic.HASTA) {
            list.add(new Entry(key, t(k + "normal_n", n(StarConfig.HASTA_DAMAGE), n(StarConfig.HASTA_RANGE), n(StarConfig.HASTA_MANA), sec(StarConfig.HASTA_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n", n(StarConfig.HASTA_SPLIT_DAMAGE))));
            list.add(new Entry(alt, t(k + "alt_n", n(StarConfig.HASTA_MAJOR_MANA), sec(StarConfig.HASTA_MAJOR_COOLDOWN))));
        } else if (spell == com.gabriel.chronobubble.StarMagic.FLAGELLUM) {
            list.add(new Entry(key, t(k + "normal_n", n(StarConfig.WHIP_RADIUS), n(StarConfig.WHIP_DAMAGE), n(StarConfig.WHIP_MANA), sec(StarConfig.WHIP_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n")));
            list.add(new Entry(alt, t(k + "alt_n", n(StarConfig.LASSO_RANGE), n(StarConfig.LASSO_SECONDS))));
        } else {
            list.add(new Entry(key, t(k + "normal_n", n(StarConfig.SCUTUM_HP), n(StarConfig.SCUTUM_SECONDS), n(StarConfig.SCUTUM_MANA), sec(StarConfig.SCUTUM_COOLDOWN))));
            list.add(new Entry(shift, t(k + "shift_n")));
            list.add(new Entry(alt, t(k + "alt_n")));
        }
        if (spell >= com.gabriel.chronobubble.StarMagic.HASTA && spell <= com.gabriel.chronobubble.StarMagic.SCUTUM) {
            list.add(new Entry(t("menu.chrono_bubble.quartile"), t("menu.chrono_bubble.quartile_text", n(StarConfig.QUARTILE_RANGE))));
        }
        var p = minecraftPlayer();
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_star",
                fmt(TimeMagic.maxMana(p)), fmt(TimeMagic.manaRegen(p)), n(StarConfig.BRILLIANCE_NIGHT), n(StarConfig.BRILLIANCE_DAY), n(StarConfig.BRILLIANCE_HIDDEN))));
        return list;
    }

    static List<Entry> lightningEntries(int spell) {
        String k = "spell.chrono_bubble." + LightningSpells.nameOf(spell) + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        switch (spell) {
            case LightningSpells.DISCHARGE -> {
                list.add(new Entry(key, t(k + "normal_n", n(LightningConfig.BOLT_RANGE), n(LightningConfig.BOLT_DAMAGE), n(LightningConfig.BOLT_MANA), n(LightningConfig.BOLT_CHARGE), sec(LightningConfig.BOLT_COOLDOWN))));
                list.add(new Entry(shift, t(k + "shift_n", n(LightningConfig.TENJOLIA_DAMAGE), n(LightningConfig.TENJOLIA_RANGE), n(LightningConfig.TENJOLIA_MANA), n(LightningConfig.TENJOLIA_CHARGE), sec(LightningConfig.TENJOLIA_COOLDOWN))));
                list.add(new Entry(alt, t(k + "alt_n", sec(LightningConfig.SKY_WARN_TICKS), n(LightningConfig.SKY_RANGE), n(LightningConfig.SKY_DAMAGE), n(LightningConfig.SKY_RADIUS), n(LightningConfig.SKY_MANA), n(LightningConfig.SKY_CHARGE), sec(LightningConfig.SKY_COOLDOWN))));
            }
            case LightningSpells.FLASH_STEP -> {
                list.add(new Entry(key, t(k + "normal_n", n(LightningConfig.DASH_DISTANCE), n(LightningConfig.DASH_MANA), n(LightningConfig.DASH_CHARGE), sec(LightningConfig.DASH_COOLDOWN))));
                list.add(new Entry(shift, t(k + "shift_n", sec(LightningConfig.DOUBLE_DASH_WINDOW))));
                list.add(new Entry(alt, t(k + "alt_n", n(LightningConfig.PIERCE_DAMAGE), n(LightningConfig.PIERCE_MANA), n(LightningConfig.PIERCE_CHARGE), sec(LightningConfig.PIERCE_COOLDOWN),
                        n(LightningConfig.KERAUNOS_DAMAGE), n(LightningConfig.KERAUNOS_CHARGE))));
            }
            case LightningSpells.MANTLE -> {
                list.add(new Entry(key, t(k + "normal_n", pct(LightningConfig.MANTLE_SPEED), pct(LightningConfig.MANTLE_ATTACK_SPEED),
                        n(LightningConfig.MANTLE_PUNCH_DAMAGE), n(LightningConfig.MANTLE_MANA), n(LightningConfig.MANTLE_CHARGE))));
                list.add(new Entry(shift, t(k + "shift_n", n(LightningConfig.ORB_DAMAGE), n(LightningConfig.ORB_PULL_RADIUS), n(LightningConfig.ORB_MANA), n(LightningConfig.ORB_CHARGE), sec(LightningConfig.ORB_COOLDOWN))));
                list.add(new Entry(alt, t(k + "alt_n", n(LightningConfig.BARRAGE_COUNT), n(LightningConfig.BARRAGE_CHARGE), sec(LightningConfig.BARRAGE_COOLDOWN))));
            }
            case LightningSpells.STATIC_FIELD -> {
                list.add(new Entry(key, t(k + "normal_n", n(LightningConfig.FIELD_RADIUS), n(LightningConfig.FIELD_DAMAGE), n(LightningConfig.FIELD_MANA), n(LightningConfig.FIELD_CHARGE))));
                list.add(new Entry(shift, t(k + "shift_n")));
                list.add(new Entry(alt, t(k + "alt_n", sec(LightningConfig.SALIM_CHARGE_TICKS), n(LightningConfig.SALIM_MIN_DAMAGE), n(LightningConfig.SALIM_MAX_DAMAGE), n(LightningConfig.SALIM_RADIUS),
                        n(LightningConfig.SALIM_MANA), n(LightningConfig.SALIM_CHARGE), sec(LightningConfig.SALIM_COOLDOWN))));
            }
            case LightningSpells.STORM -> {
                list.add(new Entry(key, t(k + "normal_n", n(LightningConfig.STORM_BOLTS), n(LightningConfig.STORM_RADIUS), n(LightningConfig.STORM_DAMAGE),
                        n(LightningConfig.STORM_MANA), n(LightningConfig.STORM_CHARGE), sec(LightningConfig.STORM_COOLDOWN))));
                list.add(new Entry(shift, t(k + "shift_n", n(LightningConfig.NADARAS_CIRCLES), n(LightningConfig.NADARAS_DAMAGE), n(LightningConfig.NADARAS_MANA), n(LightningConfig.NADARAS_CHARGE), sec(LightningConfig.NADARAS_COOLDOWN))));
                list.add(new Entry(alt, t(k + "alt_n", n(LightningConfig.STORM_SUSTAIN_CHARGE), sec(LightningConfig.STORM_SUSTAIN_COOLDOWN))));
            }
            default -> {
            }
        }
        list.add(new Entry(t("menu.chrono_bubble.static"), t("menu.chrono_bubble.static_text", sec(LightningConfig.STATIC_TICKS))));
        switch (spell) {
            case LightningSpells.DISCHARGE -> list.add(new Entry(null, t("menu.chrono_bubble.static_0", n(LightningConfig.JUMPS), n(LightningConfig.JUMP_RANGE),
                    pct(LightningConfig.JUMP_DAMAGE), n(LightningConfig.SKY_SEEK), n(LightningConfig.SKY_STATIC_BONUS))));
            case LightningSpells.FLASH_STEP -> list.add(new Entry(null, t("menu.chrono_bubble.static_1", sec(LightningConfig.DASH_REFUND), sec(LightningConfig.DASH_REFUND_MAX))));
            case LightningSpells.STATIC_FIELD -> list.add(new Entry(null, t("menu.chrono_bubble.static_3", n(LightningConfig.SALIM_SEEK))));
            case LightningSpells.STORM -> list.add(new Entry(null, t("menu.chrono_bubble.static_4")));
            default -> {
            }
        }
        if (spell != LightningSpells.MANTLE) {
            list.add(new Entry(t("menu.chrono_bubble.wet"), t("menu.chrono_bubble.wet_text", n(LightningConfig.WET_MULTIPLIER), n(LightningConfig.CHARGE_PER_HIT))));
        }
        if (ManaMethodConfig.ENABLED.get()) {
            Component title = t("menu.chrono_bubble.mana_method", ChronoBubbleClient.MANA_KEY.getTranslatedKeyMessage());
            if (spell == LightningSpells.DISCHARGE) {
                list.add(new Entry(title, t("menu.chrono_bubble.mana_method_text", sec(ManaMethodConfig.STAGE_1), sec(ManaMethodConfig.STAGE_2),
                        sec(ManaMethodConfig.STAGE_3), sec(ManaMethodConfig.READY_TICKS))));
                list.add(new Entry(null, t("menu.chrono_bubble.mana_method_lightning")));
            }
            list.add(new Entry(spell == LightningSpells.DISCHARGE ? null : title, amplifiedLightning(spell)));
        }
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_lightning",
                fmt(TimeMagic.maxMana(minecraftPlayer())), fmt(TimeMagic.manaRegen(minecraftPlayer())), n(LightningConfig.MAX_CHARGE),
                sec(LightningConfig.CHARGE_REGEN_TICKS), n(LightningConfig.CHARGE_RAIN_MULTIPLIER))));
        return list;
    }

    /** O texto de cada magia, com os valores da config. */
    static List<Entry> entries(int spell) {
        String k = "spell.chrono_bubble." + CombatSlots.nameOf(spell) + ".";
        Component key = t("menu.chrono_bubble.key"), shift = t("menu.chrono_bubble.shift"), alt = t("menu.chrono_bubble.alt");
        List<Entry> list = new ArrayList<>();
        list.add(new Entry(null, t(k + "desc")));
        switch (spell) {
            case Payloads.STASIS -> {
                list.add(new Entry(key, t(k + "normal", n(TimeConfig.PUNCH_ARMED_SECONDS), n(TimeConfig.STASIS_SECONDS), n(TimeConfig.PUNCH_MANA), n(TimeConfig.PUNCH_TIME))));
                list.add(new Entry(shift, t(k + "shift", n(TimeConfig.THROW_MANA), n(TimeConfig.THROW_TIME), sec(TimeConfig.THROW_COOLDOWN_TICKS))));
                list.add(new Entry(alt, t(k + "alt", n(TimeConfig.SUSTAIN_MANA_PER_SECOND), n(TimeConfig.SUSTAIN_RANGE))));
                if (TimeConfig.AGING_ENABLED.get()) list.add(new Entry(t("menu.chrono_bubble.aging"), t(k + "aging", n(TimeConfig.AGING_TIME_PER_HP))));
            }
            case Payloads.STEAL -> {
                list.add(new Entry(key, t(k + "normal", n(TimeConfig.STEAL_PUNCH_DAMAGE), n(TimeConfig.STEAL_PUNCH_TIME), n(TimeConfig.STEAL_PUNCH_MANA))));
                list.add(new Entry(shift, t(k + "shift", pct(TimeConfig.STEAL_THROW_FRACTION), n(TimeConfig.STEAL_THROW_CAP), n(TimeConfig.STEAL_TIME_PER_HP), n(TimeConfig.STEAL_THROW_MANA), sec(TimeConfig.THROW_COOLDOWN_TICKS))));
                list.add(new Entry(alt, t(k + "alt", n(TimeConfig.ROT_REACH), n(TimeConfig.ROT_DAMAGE), n(TimeConfig.ROT_SECONDS), n(TimeConfig.ROT_TIME), n(TimeConfig.ROT_MANA), sec(TimeConfig.ROT_COOLDOWN_TICKS))));
            }
            case Payloads.HOP -> {
                list.add(new Entry(key, t(k + "normal", n(TimeConfig.HOP_DISTANCE), n(TimeConfig.HOP_MANA), n(TimeConfig.HOP_TIME), sec(TimeConfig.HOP_COOLDOWN_TICKS))));
                list.add(new Entry(shift, t(k + "shift", n(TimeConfig.ACCEL_SECONDS), n(TimeConfig.ACCEL_LEVEL), n(TimeConfig.ACCEL_MANA), n(TimeConfig.ACCEL_TIME), sec(TimeConfig.ACCEL_COOLDOWN_TICKS))));
                list.add(new Entry(alt, t(k + "alt", n(TimeConfig.DECAY_REACH), n(TimeConfig.DECAY_DAMAGE), n(TimeConfig.DECAY_SECONDS), n(TimeConfig.DECAY_GROW_RADIUS), n(TimeConfig.DECAY_MANA), n(TimeConfig.DECAY_TIME), sec(TimeConfig.DECAY_COOLDOWN_TICKS))));
            }
            case Payloads.ZONE -> {
                list.add(new Entry(key, t(k + "normal", n(TimeConfig.ZONE_RADIUS), sec(TimeConfig.ZONE_DISSOLVE_TICKS), n(TimeConfig.ZONE_MANA_PER_SECOND))));
                list.add(new Entry(shift, t(k + "shift", n(TimeConfig.REVERSAL_REACH), n(TimeConfig.REVERSAL_WINDOW_SECONDS), n(TimeConfig.REVERSAL_CAP), n(TimeConfig.REVERSAL_MANA), n(TimeConfig.REVERSAL_TIME), sec(TimeConfig.REVERSAL_COOLDOWN_TICKS))));
            }
            case Payloads.GRIGORA -> {
                list.add(new Entry(key, t(k + "normal", n(TimeConfig.GRIGORA_RADIUS), n(TimeConfig.STASIS_SECONDS), n(TimeConfig.GRIGORA_MANA), n(TimeConfig.GRIGORA_TIME), sec(TimeConfig.GRIGORA_COOLDOWN_TICKS))));
                list.add(new Entry(shift, t(k + "shift", n(TimeConfig.SUSTAIN_MANA_PER_SECOND))));
                list.add(new Entry(alt, t(k + "alt", n(TimeConfig.ANASTASIS_RADIUS), n(TimeConfig.ANASTASIS_MEMORY_SECONDS), n(TimeConfig.REVERSAL_WINDOW_SECONDS), n(TimeConfig.REVERSAL_CAP), n(TimeConfig.ANASTASIS_MANA), n(TimeConfig.ANASTASIS_TIME), sec(TimeConfig.ANASTASIS_COOLDOWN_TICKS))));
            }
            default -> {
            }
        }
        list.add(new Entry(t("menu.chrono_bubble.resources"), t("menu.chrono_bubble.resources_text",
                fmt(TimeMagic.maxMana(minecraftPlayer())), fmt(TimeMagic.manaRegen(minecraftPlayer())), n(CoreConfig.MAX_TIME), sec(CoreConfig.TIME_REGEN_TICKS))));
        return list;
    }
}
