package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Os pontos marcados e o Levar (Alt do Domínio): o que o menu pede (marcar onde o mago está, escolher, apagar). O servidor confere tudo: a magia
 * do jogador, o índice e o limite de pontos.
 */
final class SpatialMarks {
    static final int MARK = 0, SELECT = 1, DELETE = 2;

    private SpatialMarks() {
    }

    static SpatialMarkData of(ServerPlayer p) {
        return p.getData(ChronoBubble.SPATIAL_MARKS);
    }

    static void action(ServerPlayer p, int action, int index) {
        if (!Magic.SPATIAL.equals(TimeMagic.magic(p))) return;
        SpatialMarkData d = of(p);
        switch (action) {
            case MARK -> {
                if (!MarkRules.canAdd(d.marks().size(), SpatialMarkData.MAX)) {
                    Messages.bar(p, ChatFormatting.GRAY, "spatial_marks_full", SpatialMarkData.MAX);
                    return;
                }
                String dim = p.level().dimension().identifier().toString();
                p.setData(ChronoBubble.SPATIAL_MARKS, d.withAdded(new SpatialMarkData.Mark(dim, p.blockPosition().asLong())));
                Messages.bar(p, ChatFormatting.AQUA, "spatial_marked", p.blockPosition().getX(), p.blockPosition().getY(), p.blockPosition().getZ());
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
            }
            case SELECT -> {
                if (MarkRules.select(index, d.marks().size()) < 0) return;
                p.setData(ChronoBubble.SPATIAL_MARKS, d.withSelected(index));
            }
            case DELETE -> {
                if (MarkRules.select(index, d.marks().size()) < 0) return;
                p.setData(ChronoBubble.SPATIAL_MARKS, d.withDeleted(index));
            }
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- Levar (o portal)

    private static final int KEY_PORTAL = 23;
    private static final double MAX_MOVE = 1.5D;
    private static final int SAFE_UP = 3, TAKE_RANGE = 8;

    /** Um portal abrindo: quem, quem vai junto, de onde saiu, para onde vai, quando fecha e quanto pagou. */
    private static final class Opening {
        final int target;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim;
        final Vec3 start;
        final BlockPos dest;
        final long doneAt;
        final float mana;
        float life, extra;

        Opening(int target, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, Vec3 start, BlockPos dest, long doneAt, float mana, float life, float extra) {
            this.target = target;
            this.dim = dim;
            this.start = start;
            this.dest = dest;
            this.doneAt = doneAt;
            this.mana = mana;
            this.life = life;
            this.extra = extra;
        }
    }

    private static final Map<UUID, Opening> OPENING = new HashMap<>();

    /**
     * Abre um portal para o ponto escolhido (mesma dimensão). Custa caro e leva alguns segundos: mexer, levar dano ou
     * trocar de magia no meio cancela (a mana fica gasta). Leva junto o alvo da mira perto (chefe não).
     */
    static void portal(ServerPlayer p) {
        if (OPENING.containsKey(p.getUUID())) return;
        SpatialMarkData.Mark m = of(p).chosen();
        if (m == null) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_no_mark");
            return;
        }
        if (!m.dim().equals(p.level().dimension().identifier().toString())) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_mark_other_dim");
            return;
        }
        float mana = (float) (double) SpatialConfig.PORTAL_MANA.get();
        int stage = SpatialMagic.payAmplified(p, KEY_PORTAL, SpatialMagic.DOMINION, mana, SpatialConfig.PORTAL_COOLDOWN.get());
        if (stage < 0) return;
        mana = (float) ManaMethodRules.manaCost(mana, stage);                    // o que o mago pagou de verdade: é o que volta
        LivingEntity target = SpatialAim.entity(p, TAKE_RANGE);
        if (target != null && (TimeAging.isBoss(target) || target.getType().builtInRegistryHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES))) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_boss");
            target = null;
        }
        int ticks = ManaMethodRules.portal(stage, SpatialConfig.PORTAL_OPEN_TICKS.get());
        BlockPos dest = BlockPos.of(m.pos());
        OPENING.put(p.getUUID(), new Opening(target == null ? -1 : target.getId(), p.level().dimension(), p.position(), dest,
                p.level().getGameTime() + ticks, p.isCreative() ? 0.0F : mana, p.getHealth(), p.getAbsorptionAmount()));
        portalFx(p, Payloads.SpatialFx.PORTAL, Vec3.atBottomCenterOf(dest), ticks);
        Messages.bar(p, ChatFormatting.AQUA, "spatial_portal_opening");
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    /** O portal na frente do mago (a: ponto do portal, b: destino) ou o fechamento ({@code PORTAL_CLOSE}). */
    private static void portalFx(ServerPlayer p, int kind, Vec3 dest, int ticks) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4D) look = new Vec3(0, 0, 1);
        Vec3 front = p.position().add(look.normalize().scale(1.2D));
        PacketDistributor.sendToPlayersNear(p.level(), null, p.getX(), p.getY(), p.getZ(), 96.0D,
                new Payloads.SpatialFx(kind, p.getId(), front, dest, ticks));
        PacketDistributor.sendToPlayersNear(p.level(), null, dest.x, dest.y, dest.z, 96.0D,
                new Payloads.SpatialFx(kind, -1, dest, dest, ticks));
    }

    static void tick(MinecraftServer server) {
        if (OPENING.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Opening>> it = OPENING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Opening> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Opening o = e.getValue();
            if (p == null || !p.isAlive()) {
                it.remove();
                continue;
            }
            boolean hurt = MarkRules.hurt(o.life, p.getHealth(), o.extra, p.getAbsorptionAmount(), p.hurtTime > 0);
            o.life = p.getHealth();
            o.extra = p.getAbsorptionAmount();
            boolean same = Magic.SPATIAL.equals(TimeMagic.magic(p)) && p.level().dimension() == o.dim;   // trocar de dimensão cancela
            if (!MarkRules.keepsOpening(p.position().distanceTo(o.start), hurt, same, MAX_MOVE)) {
                it.remove();
                portalFx(p, Payloads.SpatialFx.PORTAL_CLOSE, Vec3.atBottomCenterOf(o.dest), 10);
                Messages.bar(p, ChatFormatting.RED, "spatial_portal_cancel");
                continue;
            }
            if (p.level().getGameTime() < o.doneAt) continue;
            it.remove();
            travel(p, o);
        }
    }

    private static void travel(ServerPlayer p, Opening o) {
        ServerLevel level = p.level();
        boolean[] free = new boolean[SAFE_UP + 2];
        for (int i = 0; i < free.length; i++) {
            BlockPos at = o.dest.above(i);
            free[i] = level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getFluidState(at).isEmpty();
        }
        int up = MarkRules.safeOffset(free, SAFE_UP);
        Vec3 dest = Vec3.atBottomCenterOf(o.dest);
        if (up < 0) {                                                            // sem lugar: não vai e a mana volta
            portalFx(p, Payloads.SpatialFx.PORTAL_CLOSE, dest, 10);
            float back = Math.min(o.mana, TimeMagic.maxMana(p) - TimeMagic.get(p).mana());
            if (back > 0.0F) TimeMagic.spendCharge(p, -back, 0);
            Messages.bar(p, ChatFormatting.RED, "spatial_portal_blocked");
            return;
        }
        Vec3 to = dest.add(0, up, 0);
        Entity target = o.target < 0 ? null : level.getEntity(o.target);
        portalFx(p, Payloads.SpatialFx.PORTAL_CLOSE, dest, 10);
        p.teleportTo(to.x, to.y, to.z);
        p.resetFallDistance();
        if (target instanceof LivingEntity le && le.isAlive() && le.level() == level && le.position().distanceTo(o.start) <= TAKE_RANGE + 4) {
            le.teleportTo(to.x + 0.8D, to.y, to.z);
            le.resetFallDistance();
        }
        level.playSound(null, to.x, to.y, to.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
    }

    /** Antimagia: portais abrindo de magos a até {@code r} se desfazem (a mana fica gasta). Devolve quantos. */
    static int negate(ServerLevel level, Vec3 c, double r) {
        int n = 0;
        for (ServerPlayer p : level.players()) {
            Opening o = OPENING.get(p.getUUID());
            if (o == null || p.position().distanceToSqr(c) > r * r) continue;
            OPENING.remove(p.getUUID());
            portalFx(p, Payloads.SpatialFx.PORTAL_CLOSE, Vec3.atBottomCenterOf(o.dest), 10);
            Messages.bar(p, ChatFormatting.RED, "spatial_portal_cancel");
            n++;
        }
        return n;
    }

    static void forget(UUID player) {
        OPENING.remove(player);
    }

    static void clear() {
        OPENING.clear();
    }
}
