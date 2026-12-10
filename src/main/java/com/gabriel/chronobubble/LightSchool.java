package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Magia da Luz (veja {@link LightMagic}). */
final class LightSchool implements MagicSchool {
    @Override
    public String id() {
        return Magic.LIGHT;
    }

    @Override
    public void onCast(ServerPlayer p, int spell, int mode) {
        LightMagic.onCast(p, spell, mode);
    }

    @Override
    public void onRelease(ServerPlayer p, int spell) {
        LightMagic.onRelease(p, spell);
    }

    @Override
    public void tick(MinecraftServer server) {
        LightMagic.tick(server);
    }

    @Override
    public void forget(UUID player) {
        LightMagic.forget(player);
    }

    @Override
    public void clear() {
        LightMagic.clear();
    }

    @Override
    public void sendState(ServerPlayer viewer, Entity target) {
        LightMagic.sendState(viewer, target);
    }
}
