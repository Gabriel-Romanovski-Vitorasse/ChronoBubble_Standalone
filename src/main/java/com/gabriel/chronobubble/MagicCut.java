package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;

/**
 * Corte da Magia (golpe do Cavaleiro do Vazio): desfaz a magia que está na área e deixa os jogadores sem lançar outras
 * por um tempo. A Antimagia não é magia: não sente nada.
 */
public final class MagicCut {
    public static final class Effect extends MobEffect {
        public Effect() {
            super(MobEffectCategory.HARMFUL, 0x6A32B0);
        }
    }

    private MagicCut() {
    }

    public static void cast(ServerLevel level, Vec3 center, double radius, Iterable<ServerPlayer> players, int ticks) {
        Negation.area(level, center, radius, null);
        for (ServerPlayer p : players) {
            if (MagicSchools.of(p) instanceof AntimagicSchool) {
                Messages.bar(p, ChatFormatting.DARK_RED, "magic_cut_immune");
                continue;
            }
            Sustain.stop(p, -1);
            MagicSchool school = MagicSchools.of(p);
            if (school != null) school.interrupt(p);
            if (ticks > 0) p.addEffect(new MobEffectInstance(ChronoBubble.MAGIC_CUT, ticks, 0, false, false, true));
        }
    }

    /** O jogador está sem magia agora? (avisa quem tentou) */
    static boolean blocks(ServerPlayer p) {
        if (!p.hasEffect(ChronoBubble.MAGIC_CUT) || MagicSchools.of(p) instanceof AntimagicSchool) return false;
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "magic_cut");
        return true;
    }
}
