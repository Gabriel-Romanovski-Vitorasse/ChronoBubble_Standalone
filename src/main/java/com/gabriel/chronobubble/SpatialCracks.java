package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/** A rachadura que o Corte Espacial deixa em quem fere: por alguns segundos, o Foco dos orbes daquele mago morde mais. */
final class SpatialCracks {
    private static final CrackBook<UUID> CRACKS = new CrackBook<>();

    private SpatialCracks() {
    }

    /** O tempo é o da dimensão principal, igual em todas. */
    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    static void crack(ServerPlayer p, LivingEntity e, Vec3 dir) {
        int ticks = SpatialConfig.CRACK_TICKS.get();
        if (ticks > 0) CRACKS.crack(p.getUUID(), e.getUUID(), now(p.level().getServer()) + ticks);
        PacketDistributor.sendToPlayersNear(p.level(), null, e.getX(), e.getY(), e.getZ(), 64.0D,
                new Payloads.SpatialFx(Payloads.SpatialFx.MARK, e.getId(), e.getBoundingBox().getCenter(), dir, Math.max(12, ticks)));
    }

    /** O Foco gasta a rachadura do alvo; falso se ele não estava rachado por este mago. */
    static boolean take(ServerPlayer p, LivingEntity e) {
        return CRACKS.take(p.getUUID(), e.getUUID(), now(p.level().getServer()));
    }

    static void tick(MinecraftServer server) {
        if (CRACKS.size() == 0) return;
        CRACKS.expire(now(server));
        CRACKS.keepOwners(id -> {                                                   // morreu ou trocou de magia
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            return p != null && p.isAlive() && Magic.SPATIAL.equals(TimeMagic.magic(p));
        });
    }

    /** Antimagia: quem está na área deixa de estar rachado. */
    static void negate(ServerLevel level, Vec3 c, double r) {
        if (CRACKS.size() == 0) return;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r))) CRACKS.heal(e.getUUID());
    }

    static void forget(UUID player) {
        CRACKS.forgetOwner(player);
    }

    static void clear() {
        CRACKS.clear();
    }
}
