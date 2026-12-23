package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Magia Espacial (Grimório do Espaço): recortar e quebrar o espaço. Cada habilidade fica na sua classe; aqui só o
 * lançamento, o pagamento e o tick.
 * <ul>
 *   <li>1 — Corte Espacial ({@link SpatialCut}): corte, corte e passo (Shift), sequência (Alt);</li>
 *   <li>2 — Orbes do Arcanjo, 3 — Sacrifício do Cubo, 4 — Domínio do Espaço, 5 — Terço do Céu (próximas etapas).</li>
 * </ul>
 */
public final class SpatialMagic {
    public static final int CUT = 0, ORBS = 1, CUBE = 2, DOMINION = 3, THIRD = 4;
    public static final String[] NAMES = { "spatial_cut", "archangel_orbs", "space_cube", "space_dominion", "heaven_third" };
    static final Cooldowns COOLDOWNS = new Cooldowns();

    private SpatialMagic() {
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        if (spell == CUT) SpatialCut.cast(p, mode);
        else if (spell == ORBS) ArchangelOrbs.cast(p, mode);
        else if (spell == CUBE) SpaceCube.cast(p, mode);
        else if (spell == DOMINION) SpatialDominion.cast(p, mode);
        else if (spell == THIRD) HeavenThird.cast(p, mode);
        else Messages.bar(p, ChatFormatting.GRAY, "spatial_soon");
    }

    /** Recarga pronta e mana suficiente? Se sim, gasta e começa a recarga (guardada em {@code key}, mostrada no {@code slot}). */
    static boolean pay(ServerPlayer p, int key, int slot, double mana, int cooldown) {
        if (!COOLDOWNS.ready(p, key)) return false;
        if (!TimeMagic.canAffordCharge(p, (float) mana, 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return false;
        }
        TimeMagic.spendCharge(p, (float) mana, 0);
        COOLDOWNS.start(p, key, cooldown);
        Payloads.cooldown(p, slot, cooldown);
        return true;
    }

    /**
     * Cobra uma magia que o Mana Method amplia: a natureza paga a parte dela, e o círculo se gasta só se a magia saiu.
     * Devolve o estágio do círculo (0 = sem círculo), ou -1 se não deu para pagar.
     */
    static int payAmplified(ServerPlayer p, int key, int slot, double mana, int cooldown) {
        int stage = ManaCircles.stage(p);
        if (!pay(p, key, slot, ManaMethodRules.manaCost(mana, stage), cooldown)) return -1;
        ManaCircles.spend(p);
        return stage;
    }

    static void tick(MinecraftServer server) {
        SpatialNegate.TICK.busy(() -> tickAll(server));   // a Antimagia no meio do tick espera o fim dele
    }

    private static void tickAll(MinecraftServer server) {
        SpaceFragments.tick(server);
        SpatialCracks.tick(server);
        SpatialCut.tick(server);
        ArchangelOrbs.tick(server);
        SpaceCube.tick(server);
        SpatialDominion.tick(server);
        SpatialMarks.tick(server);
        HeavenThird.tick(server);
        SpatialClash.tick(server);
        SpatialErase.tick(server);
    }
}
