package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;

/**
 * Domínio do Espaço (slot 4). Toque: a barreira, uma casca de espaço em volta do mago que desfaz o que vem na direção
 * dele (flechas e tridentes batem e caem; bolas e magias projéteis somem) e gasta mana enquanto está ligada.
 */
final class SpatialDominion {
    /** Quem está com a barreira ligada. */
    private static final Set<UUID> BARRIER = new HashSet<>();

    private SpatialDominion() {
    }

    static void cast(ServerPlayer p, int mode) {
        if (mode == 0) toggleBarrier(p);
        else Messages.bar(p, ChatFormatting.GRAY, "spatial_soon");
    }

    static boolean barrierOn(ServerPlayer p) {
        return BARRIER.contains(p.getUUID());
    }

    private static void toggleBarrier(ServerPlayer p) {
        if (BARRIER.remove(p.getUUID())) {
            barrierFx(p, false);
            Messages.bar(p, ChatFormatting.GRAY, "spatial_barrier_off");
            return;
        }
        float perTick = perTick();
        if (!p.isCreative() && DominionRules.empty(TimeMagic.get(p).mana(), perTick)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        BARRIER.add(p.getUUID());
        barrierFx(p, true);
        Messages.bar(p, ChatFormatting.AQUA, "spatial_barrier_on");
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    private static float perTick() {
        return (float) (SpatialConfig.BARRIER_MANA_PER_SECOND.get() / 20.0D);
    }

    /** Avisa os jogadores perto que a barreira de {@code p} ligou (dura até o "desligou") ou desligou. */
    private static void barrierFx(ServerPlayer p, boolean on) {
        double r = SpatialConfig.BARRIER_RADIUS.get();
        PacketDistributor.sendToPlayersNear(p.level(), null, p.getX(), p.getY(), p.getZ(), 96.0D,
                new Payloads.SpatialFx(on ? Payloads.SpatialFx.BARRIER : Payloads.SpatialFx.BARRIER_OFF, p.getId(),
                        Vec3.ZERO, new Vec3(r, 0, 0), 0));
    }

    /** Para quem chega perto depois (ou entra no mundo): a barreira de {@code target} já está ligada. */
    static void sendState(ServerPlayer viewer, Entity target) {
        if (target instanceof ServerPlayer p && barrierOn(p)) {
            double r = SpatialConfig.BARRIER_RADIUS.get();
            PacketDistributor.sendToPlayer(viewer, new Payloads.SpatialFx(Payloads.SpatialFx.BARRIER, p.getId(), Vec3.ZERO, new Vec3(r, 0, 0), 0));
        }
    }

    static void tick(MinecraftServer server) {
        float perTick = perTick();
        for (Iterator<UUID> it = BARRIER.iterator(); it.hasNext(); ) {
            ServerPlayer p = server.getPlayerList().getPlayer(it.next());
            if (p == null) {
                it.remove();
                continue;
            }
            if (!p.isAlive() || !Magic.SPATIAL.equals(TimeMagic.magic(p))) {
                it.remove();
                barrierFx(p, false);
                continue;
            }
            if (!p.isCreative()) {
                float mana = TimeMagic.get(p).mana();
                if (DominionRules.empty(mana, perTick)) {
                    it.remove();
                    barrierFx(p, false);
                    Messages.bar(p, ChatFormatting.RED, "spatial_barrier_empty");
                    continue;
                }
                TimeMagic.spendCharge(p, mana - DominionRules.drain(mana, perTick), 0);
            }
            deflect(p);
        }
    }

    /** Desfaz o que vem na direção do mago dentro da casca. */
    private static void deflect(ServerPlayer p) {
        ServerLevel level = p.level();
        double r = SpatialConfig.BARRIER_RADIUS.get();
        Vec3 c = p.position().add(0, p.getBbHeight() * 0.5D, 0);
        double[] center = { c.x, c.y, c.z };
        for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(r + 4.0D), e -> e instanceof Projectile || e instanceof StasisOrb || e instanceof LightSword)) {
            if (e instanceof Projectile proj && proj.getOwner() == p) continue;
            Vec3 v = e.getDeltaMovement(), at = e.position();
            // olha onde está e onde vai estar no próximo tick: um projétil rápido não pula a casca
            Vec3 next = at.add(v);
            boolean in = DominionRules.approaching(new double[] { at.x, at.y, at.z }, new double[] { v.x, v.y, v.z }, center, r)
                    || DominionRules.approaching(new double[] { next.x, next.y, next.z }, new double[] { v.x, v.y, v.z }, center, r);
            if (!in) continue;
            if (e instanceof AbstractArrow) {
                PrisonRules.Wall action = PrisonRules.wall(true, v.length());
                if (action == PrisonRules.Wall.IGNORE) continue;
                e.setDeltaMovement(v.scale(-0.3D));                                      // bate na casca e cai
            } else {
                e.discard();
            }
            PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 64.0D,
                    new Payloads.SpatialFx(Payloads.SpatialFx.BITE, -1, at, Vec3.ZERO, 6));
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8F, 1.6F);
        }
    }

    static void forget(UUID player) {
        BARRIER.remove(player);
    }

    static void clear() {
        BARRIER.clear();
    }
}
