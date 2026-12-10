package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Magia da Transmutação (veja {@link TransmutationMagic}). */
final class TransmutationSchool implements MagicSchool {
    @Override
    public String id() {
        return Magic.TRANSMUTATION;
    }

    @Override
    public void onCast(ServerPlayer p, int spell, int mode) {
        TransmutationMagic.onCast(p, spell, mode);
    }

    @Override
    public void forget(UUID player) {
        TransmutationMagic.forget(player);
    }
}
