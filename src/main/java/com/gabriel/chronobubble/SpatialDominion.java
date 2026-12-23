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

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Domínio do Espaço (slot 4). Toque: a barreira, uma casca de espaço em volta do mago que desfaz o que vem na direção
 * dele (flechas e tridentes batem e caem; bolas e magias projéteis somem) e gasta mana enquanto está ligada.
 */
final class SpatialDominion {
    /** Quem está com a barreira ligada, e o estágio do Mana Method com que ela se abriu (0 = normal). */
    private static final Map<UUID, Integer> BARRIER = new HashMap<>();

    private SpatialDominion() {
    }

    static void cast(ServerPlayer p, int mode) {
        if (mode == 0) toggleBarrier(p);
        else if (mode == 1) dissipate(p);
        else SpatialMarks.portal(p);
    }

    static boolean barrierOn(ServerPlayer p) {
        return BARRIER.containsKey(p.getUUID());
    }

    /** O raio da barreira ligada de {@code p}. */
    private static double radius(ServerPlayer p) {
        return ManaMethodRules.barrier(BARRIER.getOrDefault(p.getUUID(), 0), SpatialConfig.BARRIER_RADIUS.get());
    }

    private static void toggleBarrier(ServerPlayer p) {
        if (BARRIER.remove(p.getUUID()) != null) {
            barrierFx(p, false);
            Messages.bar(p, ChatFormatting.GRAY, "spatial_barrier_off");
            return;
        }
        float perTick = perTick(p);
        if (!p.isCreative() && DominionRules.empty(TimeMagic.get(p).mana(), perTick)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        BARRIER.put(p.getUUID(), ManaCircles.stage(p));
        ManaCircles.spend(p);
        barrierFx(p, true);
        Messages.bar(p, ChatFormatting.AQUA, "spatial_barrier_on");
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    /** Mana por tick da barreira; o Manto do Rei Mago corta pela metade. */
    private static float perTick(ServerPlayer p) {
        return (float) (SpatialRules.kingBarrier(SpatialConfig.BARRIER_MANA_PER_SECOND.get(), TimeMagic.robe(p)) / 20.0D);
    }

    /** Avisa os jogadores perto que a barreira de {@code p} ligou (dura até o "desligou") ou desligou. */
    private static void barrierFx(ServerPlayer p, boolean on) {
        double r = radius(p);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,                     // quem vê o mago, de qualquer distância
                new Payloads.SpatialFx(on ? Payloads.SpatialFx.BARRIER : Payloads.SpatialFx.BARRIER_OFF, p.getId(),
                        Vec3.ZERO, new Vec3(r, 0, 0), 0));
    }

    /** Para quem chega perto depois (ou entra no mundo): a barreira de {@code target} já está ligada. */
    static void sendState(ServerPlayer viewer, Entity target) {
        if (target instanceof ServerPlayer p && barrierOn(p)) {
            double r = radius(p);
            PacketDistributor.sendToPlayer(viewer, new Payloads.SpatialFx(Payloads.SpatialFx.BARRIER, p.getId(), Vec3.ZERO, new Vec3(r, 0, 0), 0));
        }
    }

    static void tick(MinecraftServer server) {
        for (Iterator<UUID> it = BARRIER.keySet().iterator(); it.hasNext(); ) {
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
                float mana = TimeMagic.get(p).mana(), perTick = perTick(p);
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
        double r = radius(p);
        Vec3 c = p.position().add(0, p.getBbHeight() * 0.5D, 0);
        // raios teleguiados, esferas e raios do céu (não são entidades) de quem o mago não poupa somem na casca
        if (LightningArts.negate(level, c, r, u -> spares(p, u)) > 0)
            level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8F, 1.6F);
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

    // ---------------------------------------------------------------- o golpe corpo a corpo

    /** O último golpe segurado: quando, quanto e quando a barreira volta a segurar (desligar e ligar não adianta). */
    private record HeldHit(long at, float amount, long ready) {
    }

    private static final java.util.Map<UUID, HeldHit> HELD_HITS = new java.util.HashMap<>();

    /** A barreira segura um golpe corpo a corpo, trinca e empurra. Os chefes do mod e a Antimagia passam por ela. */
    static void onIncoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !barrierOn(p) || event.isCanceled() || event.getAmount() <= 0.0F) return;
        var src = event.getSource();
        if (!(src.getDirectEntity() instanceof net.minecraft.world.entity.LivingEntity foe) || src.getEntity() != foe || foe == p
                || !(src.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK) || src.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK_NO_AGGRO)
                || src.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK))) return;
        if (foe instanceof com.gabriel.chronobubble.dungeon.VoidKnight || foe instanceof com.gabriel.chronobubble.contract.GrimoireDemon
                || foe instanceof ServerPlayer other && AntimagicMagic.has(other)) return;
        if (p.isBlocking() || p.damageCooldownTime > 10) return;                      // o escudo ou a invulnerabilidade já cuidam deste
        float limit = (float) ManaMethodRules.hold(BARRIER.get(p.getUUID()), SpatialConfig.BARRIER_HOLD.get()), mana = SpatialConfig.BARRIER_HOLD_MANA.get().floatValue();
        long now = p.level().getServer().overworld().getGameTime();
        HeldHit last = HELD_HITS.get(p.getUUID());
        if (last != null && now - last.at() < 10 && event.getAmount() <= last.amount()) {      // como depois de um golpe comum: a multidão não fura no mesmo instante
            event.setCanceled(true);
            return;
        }
        if (limit <= 0.0F || !TimeMagic.canAffordCharge(p, mana, 0)) return;
        ServerLevel level = p.level();
        if (last != null && now < last.ready() && SpaceFragments.spend(p, 1) == 0) return;
        HELD_HITS.put(p.getUUID(), new HeldHit(now, Math.min(event.getAmount(), limit), now + SpatialConfig.BARRIER_HOLD_COOLDOWN.get()));
        TimeMagic.spendCharge(p, mana, 0);
        float through = SpatialRules.throughBarrier(event.getAmount(), limit);
        if (through <= 0.0F) event.setCanceled(true);
        else event.setAmount(through);
        Vec3 away = foe.position().subtract(p.position());
        if (!TimeAging.isBoss(foe)) foe.knockback(1.0D, -away.x, -away.z, p.damageSources().playerAttack(p), 0.0F);
        Vec3 c = p.position().add(0, p.getBbHeight() * 0.5D, 0);
        Vec3 at = c.add(away.lengthSqr() < 1.0E-4D ? new Vec3(0, 0, 1) : away.normalize());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.SpatialFx(Payloads.SpatialFx.BARRIER_HIT, p.getId(), at,
                at.subtract(c).normalize(), SpatialConfig.BARRIER_HOLD_COOLDOWN.get()));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 1.3F);
    }

    // ---------------------------------------------------------------- Dissipar (Shift)

    private static final int KEY_DISSIPATE = 13;

    /** Efeitos de magia ruins que o Dissipar tira de um aliado (os buffs dele ficam). */
    static java.util.List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> badEffects() {
        return java.util.List.of(ChronoBubble.STASIS, ChronoBubble.FROG_FORM, ChronoBubble.SHRUNK);
    }

    /**
     * Do que é de {@code owner}, o Dissipar de {@code p} poupa: o próprio mago, jogadores que ele não pode ferir (PvP
     * desligado: aliados) e donos que não estão no servidor.
     */
    static boolean spares(ServerPlayer p, UUID owner) {
        if (owner == null) return true;
        ServerPlayer other = p.level().getServer().getPlayerList().getPlayer(owner);
        return DominionRules.spares(owner.equals(p.getUUID()), other != null, other != null && p.canHarmPlayer(other));
    }

    /**
     * Um cubo de espaço em volta do ponto da mira se desfaz e leva junto a magia de inimigos (invocações, projéteis,
     * zonas); nos aliados, só tira as magias ruins (Chrono Stasis, sapo, encolhido, prisão de vidro de outro mago).
     * Desfazer algo de inimigo dá 1 fragmento.
     */
    private static void dissipate(ServerPlayer p) {
        int stage = SpatialMagic.payAmplified(p, KEY_DISSIPATE, SpatialMagic.DOMINION, SpatialConfig.DISSIPATE_MANA.get(), SpatialConfig.DISSIPATE_COOLDOWN.get());
        if (stage < 0) return;
        ServerLevel level = p.level();
        Vec3 c = SpatialAim.point(p, SpatialConfig.DISSIPATE_RANGE.get());
        double half = ManaMethodRules.dissipate(stage, SpatialConfig.DISSIPATE_SIZE.get()) / 2.0D;
        java.util.function.Predicate<UUID> spare = u -> spares(p, u);
        int enemy = ChronoZone.negate(level, c, half, spare) + StarGarden.negate(level, c, half, spare)
                + LightMagic.negate(level, c, half, spare) + LightningArts.negate(level, c, half, spare);
        int helped = 0;
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(c, c).inflate(half);
        for (Entity e : level.getEntities(p, box)) {
            if (e instanceof Projectile proj) {
                Entity owner = proj.getOwner();
                if (owner == p || owner instanceof ServerPlayer op && spares(p, op.getUUID())) continue;
                if (e instanceof AbstractArrow) e.setDeltaMovement(Vec3.ZERO);           // cai no chão: ninguém perde item
                else e.discard();
                enemy++;
            } else if (e instanceof net.minecraft.world.entity.LivingEntity le) {
                boolean ally = le instanceof ServerPlayer other ? spares(p, other.getUUID())
                        : le instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerReference() != null && spares(p, pet.getOwnerReference().getUUID());
                if (MatterGolem.isGolem(le)) {
                    String o = MatterGolem.ownerOf(le);
                    ally = !o.isEmpty() && spares(p, UUID.fromString(o));
                }
                // o Chrono Stasis sustentado por quem não é poupado se desfaz (senão ele volta no meio segundo seguinte)
                int released = Sustain.releaseTarget(le, u -> DominionRules.releasesSession(spares(p, u)));
                if (DominionRules.stripsBadEffects(ally)) {
                    for (var m : badEffects()) {
                        if (le.hasEffect(m)) {
                            le.removeEffect(m);
                            helped++;
                        }
                    }
                    helped += released + SpaceCube.release(level, le, p.getUUID());
                } else {
                    enemy += released;
                    if (MatterGolem.isGolem(le) && MatterGolem.negate(le)) enemy++;     // golem de inimigo
                }
            }
        }
        if (enemy > 0) SpaceFragments.add(p);
        PacketDistributor.sendToPlayersNear(level, null, c.x, c.y, c.z, 96.0D,
                new Payloads.SpatialFx(Payloads.SpatialFx.DISSIPATE, p.getId(), c, new Vec3(half * 2.0D, 0, 0), 16));
        level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
        if (enemy + helped == 0) Messages.bar(p, ChatFormatting.GRAY, "spatial_dissipate_nothing");
    }

    /** Antimagia: as barreiras que encostam na área se desfazem. Devolve quantas. */
    static int negate(ServerLevel level, Vec3 c, double r) {
        int n = 0;
        for (ServerPlayer p : level.players()) {
            double reach = r + radius(p);
            if (!barrierOn(p) || p.position().distanceToSqr(c) > reach * reach) continue;
            BARRIER.remove(p.getUUID());
            barrierFx(p, false);
            Messages.bar(p, ChatFormatting.RED, "spatial_barrier_negated");
            n++;
        }
        return n;
    }

    /** Trocou de dimensão com a barreira ligada: o cliente limpou o desenho, então ela é reenviada. */
    static void changedDimension(ServerPlayer p) {
        if (barrierOn(p)) barrierFx(p, true);
    }

    static void forget(UUID player) {
        HELD_HITS.remove(player);
        BARRIER.remove(player);
    }

    static void clear() {
        HELD_HITS.clear();
        BARRIER.clear();
    }
}
