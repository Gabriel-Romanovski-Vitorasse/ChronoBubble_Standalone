package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/**
 * Colisão: dois feitiços espaciais de magos que não se poupam se anulam ao se encontrar, com um estouro de vidro que
 * não fere e não quebra blocos.
 */
final class SpatialClash {
    static final double REACH = 0.6D;

    private SpatialClash() {
    }

    /** {@code a} e {@code b} se anulam? Precisa de um dos dois no servidor para saber se são aliados. */
    static boolean hostile(MinecraftServer server, UUID a, UUID b, double dist, double reach) {
        if (a.equals(b)) return false;
        ServerPlayer pa = server.getPlayerList().getPlayer(a), pb = server.getPlayerList().getPlayer(b);
        boolean spared = pa != null ? SpatialDominion.spares(pa, b) : pb == null || SpatialDominion.spares(pb, a);
        return CollisionRules.collides(dist, reach, false, spared);
    }

    /** O estouro: cacos e som de vidro, só visual. */
    static void fx(ServerLevel level, Vec3 at, float size) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 96.0D,
                new Payloads.SpatialFx(Payloads.SpatialFx.CLASH, -1, at, new Vec3(size, 0, 0), 14));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, 0.8F + 0.4F / size);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    static void tick(MinecraftServer server) {
        ArchangelOrbs.collide(server);
        HeavenThird.collide(server);
    }
}
