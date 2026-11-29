package com.gabriel.chronobubble;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Ler e mudar a mana e o Time de um jogador (servidor), sempre sincronizando com o cliente dele. */
public final class TimeMagic {
    private TimeMagic() {
    }

    public static TimeData get(Player p) {
        return p.getData(ChronoBubble.TIME_DATA);
    }

    public static void set(ServerPlayer p, TimeData data) {
        float mana = Math.max(0.0F, Math.min(Config.f(Config.MAX_MANA), data.mana()));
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

    /** Tem mana e Time suficientes? */
    public static boolean canAfford(Player p, float mana, int time) {
        TimeData d = get(p);
        return p.isCreative() || (d.mana() >= mana && d.time() >= time);
    }

    /** Gasta (no criativo, não gasta). */
    public static void spend(ServerPlayer p, float mana, int time) {
        if (p.isCreative()) return;
        TimeData d = get(p);
        set(p, new TimeData(d.mana() - mana, d.time() - time, d.awakened()));
    }
}
