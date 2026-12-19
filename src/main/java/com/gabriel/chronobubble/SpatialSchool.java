package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Magia Espacial (veja {@link SpatialMagic}). */
final class SpatialSchool implements MagicSchool {
    @Override
    public String id() {
        return Magic.SPATIAL;
    }

    @Override
    public void onCast(ServerPlayer p, int spell, int mode) {
        SpatialMagic.onCast(p, spell, mode);
    }

    @Override
    public void tick(MinecraftServer server) {
        SpatialMagic.tick(server);
    }

    @Override
    public void sendState(ServerPlayer viewer, net.minecraft.world.entity.Entity target) {
        SpaceFragments.sendState(viewer, target);
    }

    @Override
    public void forget(UUID player) {
        SpatialMagic.COOLDOWNS.forget(player);
        SpaceFragments.forget(player);
    }

    @Override
    public void clear() {
        SpatialMagic.COOLDOWNS.clear();
        SpaceFragments.clear();
    }
}
