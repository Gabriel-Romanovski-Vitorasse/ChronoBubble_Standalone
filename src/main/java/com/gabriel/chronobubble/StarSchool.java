package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Magia da Estrela (veja {@link StarMagic}). */
final class StarSchool implements MagicSchool {
    @Override
    public String id() {
        return Magic.STAR;
    }

    @Override
    public void onCast(ServerPlayer p, int spell, int mode) {
        StarMagic.onCast(p, spell, mode);
    }

    @Override
    public void tick(MinecraftServer server) {
        StarMagic.tick(server);
    }

    @Override
    public void interrupt(ServerPlayer p) {
        StarOrbit.orbitOff(p, "star_orbit_off");
    }

    @Override
    public void forget(UUID player) {
        StarGarden.forget(player);
    }

    @Override
    public void clear() {
        StarGarden.clear();
    }
}
