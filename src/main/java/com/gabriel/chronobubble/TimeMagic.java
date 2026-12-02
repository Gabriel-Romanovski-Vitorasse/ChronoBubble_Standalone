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
        // o mesmo campo guarda a Carga (relâmpago) e a Energia Negra (antimagia), cada uma com o seu máximo
        int maxCharge = Magic.ANTIMAGIC.equals(data.magic()) ? Config.ANTI_MAX_ENERGY.get() : Config.MAX_CHARGE.get();
        int charge = Math.max(0, Math.min(maxCharge, data.charge()));
        p.setData(ChronoBubble.TIME_DATA, new TimeData(mana, time, data.magic(), charge));
        p.syncData(ChronoBubble.TIME_DATA.get());
    }

    /**
     * A magia do jogador ({@link Magic}). Com a config {@code require_grimoire} desligada, quem ainda n\u00e3o tem
     * nenhuma conta como magia do tempo. Funciona dos dois lados: o dado e a config s\u00e3o sincronizados.
     */
    public static String magic(Player p) {
        String m = get(p).magic();
        return m.isEmpty() && !Config.REQUIRE_GRIMOIRE.get() ? Magic.TIME : m;
    }

    /** J\u00e1 despertou alguma magia (tempo, rel\u00e2mpago...)? */
    public static boolean hasMagic(Player p) {
        return !magic(p).isEmpty();
    }

    /** O jogador pode usar a magia do TEMPO? (todas as magias de tempo, a Swallowtail e os b\u00f4nus do Rei Mago) */
    public static boolean awakened(Player p) {
        return Magic.TIME.equals(magic(p));
    }

    /** O jogador tem a magia do REL\u00c2MPAGO? */
    public static boolean lightning(Player p) {
        return Magic.LIGHTNING.equals(magic(p));
    }

    /** Antimagia (Grimório Negro): sem mana; recurso: Energia Negra. */
    public static boolean antimagic(Player p) {
        return Magic.ANTIMAGIC.equals(magic(p));
    }

    /** Magia da luz (recurso: Radi\u00e2ncia, a mana volta conforme a luz do lugar). */
    public static boolean light(Player p) {
        return Magic.LIGHT.equals(magic(p));
    }

    /** D\u00e1 (ou tira, com {@link Magic#NONE}) a magia do jogador, para sempre. */
    public static void setMagic(ServerPlayer p, String magic) {
        set(p, get(p).withMagic(magic));
    }

    /** Desperta (ou tira) a magia do tempo do jogador. */
    public static void setAwakened(ServerPlayer p, boolean on) {
        setMagic(p, on ? Magic.TIME : Magic.NONE);
    }

    /** Tem Carga suficiente (no criativo, sempre)? */
    public static boolean canAffordCharge(Player p, float mana, int charge) {
        TimeData d = get(p);
        return p.isCreative() || (d.mana() >= mana && d.charge() >= charge);
    }

    /** Gasta mana e Carga (no criativo, n\u00e3o gasta). */
    public static void spendCharge(ServerPlayer p, float mana, int charge) {
        if (p.isCreative()) return;
        TimeData d = get(p);
        set(p, new TimeData(d.mana() - mana, d.time(), d.magic(), d.charge() - charge));
    }

    // Conjunto do Rei Mago: cada pe\u00e7a vale para qualquer magia, mas o b\u00f4nus depende de qual (veja o README).

    /** Est\u00e1 vestindo o Manto do Rei Mago (e tem alguma magia)? Mana extra para todas as magias. */
    public static boolean robe(Player p) {
        return hasMagic(p) && p.getItemBySlot(EquipmentSlot.CHEST).is(ChronoBubble.WIZARD_KING_ROBE.get());
    }

    /** Est\u00e1 vestindo as Vestes do Rei Mago (e tem alguma magia)? */
    public static boolean leggings(Player p) {
        return hasMagic(p) && p.getItemBySlot(EquipmentSlot.LEGS).is(ChronoBubble.WIZARD_KING_LEGGINGS.get());
    }

    /** Est\u00e1 com a Estrela do Rei Mago (e tem alguma magia)? */
    public static boolean star(Player p) {
        return hasMagic(p) && p.getItemBySlot(EquipmentSlot.HEAD).is(ChronoBubble.WIZARD_KING_STAR.get());
    }

    /** Est\u00e1 com as Botas do Rei Mago (e tem alguma magia)? Sem dano de queda para todas as magias. */
    public static boolean boots(Player p) {
        return hasMagic(p) && p.getItemBySlot(EquipmentSlot.FEET).is(ChronoBubble.WIZARD_KING_BOOTS.get());
    }

    /** Est\u00e1 com as quatro pe\u00e7as do Rei Mago (b\u00f4nus do conjunto completo da sua magia)? */
    public static boolean fullSet(Player p) {
        return star(p) && robe(p) && leggings(p) && boots(p);
    }

    /** Mana m\u00e1xima do jogador: a da config, mais o b\u00f4nus do manto. */
    public static float maxMana(Player p) {
        return Config.f(Config.MAX_MANA) + (robe(p) ? Config.f(Config.ROBE_MANA_BONUS) : 0.0F);
    }

    /** Mana recuperada por segundo: a da config, mais o b\u00f4nus do manto. */
    public static float manaRegen(Player p) {
        float regen = Config.f(Config.MANA_REGEN) * (1.0F + (robe(p) ? Config.f(Config.ROBE_REGEN_BONUS) : 0.0F));
        if (StarMagic.starMagic(p)) return regen * StarMagic.brilliance(p);     // Brilho Estelar
        return light(p) ? regen * LightMagic.radiance(p) : regen;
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
        set(p, new TimeData(d.mana() - mana, d.time() - timeCost(p, time), d.magic(), d.charge()));
    }
}
