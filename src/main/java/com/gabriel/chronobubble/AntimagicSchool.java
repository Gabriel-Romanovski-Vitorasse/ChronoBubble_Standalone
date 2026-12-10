package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Antimagia (veja {@link AntimagicMagic}, {@link AntimagicArts} e {@link Negation}). */
final class AntimagicSchool implements MagicSchool {
    @Override
    public String id() {
        return Magic.ANTIMAGIC;
    }

    @Override
    public void onCast(ServerPlayer p, int spell, int mode) {
        AntimagicMagic.onCast(p, spell, mode);
    }

    @Override
    public void tick(MinecraftServer server) {
        AntimagicMagic.tick(server);
    }

    @Override
    public void forget(UUID player) {
        AntimagicMagic.forget(player);
    }

    @Override
    public void clear() {
        AntimagicMagic.clear();
    }

    @Override
    public void sendState(ServerPlayer viewer, Entity target) {
        AntimagicMagic.sendState(viewer, target);
    }
}
