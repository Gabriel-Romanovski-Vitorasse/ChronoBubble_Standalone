package com.gabriel.chronobubble;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/** Ler e mudar a mana e o Time de um jogador (servidor), sempre sincronizando com o cliente dele. */
public final class TimeMagic {
    private TimeMagic() {
    }

    public static TimeData get(Player p) {
        return p.getData(ChronoBubble.TIME_DATA);
    }

    public static void set(ServerPlayer p, TimeData data) {
        float mana = Math.max(0.0F, Math.min(maxMana(p), data.mana()));
        int time = Math.max(0, Math.min(Config.MAX_TIME.get(), data.time()));
        p.setData(ChronoBubble.TIME_DATA, new TimeData(mana, time, data.awakened()));
        p.syncData(ChronoBubble.TIME_DATA.get());
    }

    /**
     * O jogador pode usar a magia do tempo? Só depois de usar o Grimório do Tempo (ou sempre, se a config
     * {@code require_grimoire} estiver desligada). Funciona dos dois lados: o dado e a config são sincronizados.
     */
    public static boolean awakened(Player p) {
        return !Config.REQUIRE_GRIMOIRE.get() || get(p).awakened();
    }

    /** Desperta (ou tira) a magia do tempo do jogador, para sempre. */
    public static void setAwakened(ServerPlayer p, boolean on) {
        set(p, get(p).withAwakened(on));
    }

    /** Est\u00e1 vestindo o Manto do Rei Mago (e j\u00e1 despertou a magia)? */
    public static boolean robe(Player p) {
        return awakened(p) && p.getItemBySlot(EquipmentSlot.CHEST).is(ChronoBubble.WIZARD_KING_ROBE.get());
    }

    /** Est\u00e1 vestindo as Vestes do Rei Mago (e j\u00e1 despertou a magia)? */
    public static boolean leggings(Player p) {
        return awakened(p) && p.getItemBySlot(EquipmentSlot.LEGS).is(ChronoBubble.WIZARD_KING_LEGGINGS.get());
    }

    /** Est\u00e1 com a Estrela do Rei Mago (e j\u00e1 despertou a magia)? */
    public static boolean star(Player p) {
        return awakened(p) && p.getItemBySlot(EquipmentSlot.HEAD).is(ChronoBubble.WIZARD_KING_STAR.get());
    }

    /** Est\u00e1 com as Botas do Rei Mago (e j\u00e1 despertou a magia)? */
    public static boolean boots(Player p) {
        return awakened(p) && p.getItemBySlot(EquipmentSlot.FEET).is(ChronoBubble.WIZARD_KING_BOOTS.get());
    }

    /** Mana m\u00e1xima do jogador: a da config, mais o b\u00f4nus do manto. */
    public static float maxMana(Player p) {
        return Config.f(Config.MAX_MANA) + (robe(p) ? Config.f(Config.ROBE_MANA_BONUS) : 0.0F);
    }

    /** Mana recuperada por segundo: a da config, mais o b\u00f4nus do manto. */
    public static float manaRegen(Player p) {
        return Config.f(Config.MANA_REGEN) * (1.0F + (robe(p) ? Config.f(Config.ROBE_REGEN_BONUS) : 0.0F));
    }

    /** Time que uma magia custa de verdade (as vestes d\u00e3o desconto). */
    public static int timeCost(Player p, int time) {
        if (time <= 0 || !leggings(p)) return time;
        return Math.round(time * (1.0F - Config.f(Config.LEGS_TIME_DISCOUNT)));
    }

    /** Tem mana e Time suficientes? */
    public static boolean canAfford(Player p, float mana, int time) {
        TimeData d = get(p);
        return p.isCreative() || (d.mana() >= mana && d.time() >= timeCost(p, time));
    }

    /** Gasta (no criativo, não gasta). */
    public static void spend(ServerPlayer p, float mana, int time) {
        if (p.isCreative()) return;
        TimeData d = get(p);
        set(p, new TimeData(d.mana() - mana, d.time() - timeCost(p, time), d.awakened()));
    }
}
