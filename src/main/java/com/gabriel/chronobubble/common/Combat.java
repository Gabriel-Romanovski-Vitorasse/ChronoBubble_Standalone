package com.gabriel.chronobubble.common;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;

/** Quem é aliado e quem pode ser ferido pelas magias de um jogador. */
public final class Combat {
    private Combat() {
    }

    /** Aliados: jogadores e os pets do próprio jogador. */
    public static boolean ally(ServerPlayer p, LivingEntity e) {
        return e instanceof Player || isPetOf(p, e);
    }

    /** Pode ferir? Respeita o PvP do servidor e nunca acerta os próprios pets. */
    public static boolean canHurt(ServerPlayer p, LivingEntity e) {
        if (e instanceof Player victim) return p.canHarmPlayer(victim);
        return !isPetOf(p, e);
    }

    public static boolean isPetOf(ServerPlayer p, LivingEntity e) {
        return e instanceof OwnableEntity pet && p.equals(pet.getOwner());
    }
}
