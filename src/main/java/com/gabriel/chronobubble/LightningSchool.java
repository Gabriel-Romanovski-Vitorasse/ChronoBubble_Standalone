package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Magia do Relâmpago (veja {@link LightningMagic} e {@link LightningArts}). */
final class LightningSchool implements MagicSchool {
    @Override
    public String id() {
        return Magic.LIGHTNING;
    }

    @Override
    public void onCast(ServerPlayer p, int spell, int mode) {
        LightningMagic.onCast(p, spell, mode);
    }

    @Override
    public void onRelease(ServerPlayer p, int spell) {
        LightningOrbs.onRelease(p, spell);
    }

    @Override
    public void tick(MinecraftServer server) {
        LightningMagic.tick(server);
    }

    @Override
    public void interrupt(ServerPlayer p) {
        LightningMagic.interrupt(p);
    }

    @Override
    public void forget(UUID player) {
        LightningMagic.forget(player);
    }

    @Override
    public void clear() {
        LightningMagic.clear();
    }

    @Override
    public void sendState(ServerPlayer viewer, Entity target) {
        LightningMagic.sendState(viewer, target);
    }
}
