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
    public boolean usesManaMethod() {
        return true;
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
        SpatialDominion.sendState(viewer, target);
    }

    @Override
    public void interrupt(ServerPlayer p) {
        SpatialCut.interrupt(p);
    }

    @Override
    public void forget(UUID player) {
        SpatialMagic.COOLDOWNS.forget(player);
        SpaceFragments.forget(player);
        SpatialCut.forget(player);
        SpatialCracks.forget(player);
        ArchangelOrbs.forget(player);
        SpaceCube.forget(player);
        SpatialDominion.forget(player);
        SpatialMarks.forget(player);
        HeavenThird.forget(player);
    }

    /** O servidor está fechando: os blocos apagados voltam na hora (não pode ficar buraco). */
    @Override
    public void clear() {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) SpatialErase.RESTORE.restoreAll(server);
        SpatialErase.RESTORE.clear();
        SpatialMagic.COOLDOWNS.clear();
        SpaceFragments.clear();
        SpatialCut.clear();
        SpatialCracks.clear();
        ArchangelOrbs.clear();
        SpaceCube.clear();
        SpatialDominion.clear();
        SpatialMarks.clear();
        HeavenThird.clear();
    }
}
