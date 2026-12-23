package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Orbes do Arcanjo (slot 2): orbes roxos que buscam os inimigos e arrancam um pedaço do espaço de cada um. Os orbes
 * são simulados aqui (não são entidades) e o cliente recebe as posições a cada tick ({@link Payloads.SpatialOrbs}).
 * Não apagam blocos: um orbe que bate num bloco se desfaz.
 * <ul>
 *   <li>toque: revoada nos inimigos à frente (divididos em rodízio);</li>
 *   <li>Shift: guarda, os orbes giram em volta do mago e se lançam em quem chegar perto;</li>
 *   <li>Alt: foco, todos no alvo da mira.</li>
 * </ul>
 */
final class ArchangelOrbs {
    private static final int KEY_SWARM = 1, KEY_GUARD = 11, KEY_FOCUS = 21;
    /** Meia abertura do cone de busca da revoada (graus) e raio do anel da guarda. */
    private static final double CONE_DEGREES = 60.0D, RING = 1.6D;

    private static final class Orb {
        /** Onde está e onde estava no tick anterior (null: acabou de nascer). */
        Vec3 pos, before, vel = Vec3.ZERO;
        int target = -1, life;
        boolean flying, alive = true;
    }

    private static final class Swarm {
        final int id;
        final UUID owner;
        final ResourceKey<Level> dim;
        final Orb[] orbs;
        long guardUntil;
        boolean scored;
        /** O Foco num alvo rachado: quem morde mais, ou -1. */
        int cracked = -1;
        boolean burst;
        int age;

        Swarm(int id, UUID owner, ResourceKey<Level> dim, int n) {
            this.id = id;
            this.owner = owner;
            this.dim = dim;
            this.orbs = new Orb[n];
        }
    }

    private static final List<Swarm> SWARMS = new ArrayList<>();
    private static int nextId = 1;

    private ArchangelOrbs() {
    }

    static void cast(ServerPlayer p, int mode) {
        if (mode == Payloads.SHIFT) guard(p);
        else if (mode == Payloads.ALT) focus(p);
        else swarm(p);
    }

    // ---------------------------------------------------------------- os três modos

    private static void swarm(ServerPlayer p) {
        int stage = SpatialMagic.payAmplified(p, KEY_SWARM, SpatialMagic.ORBS, SpatialConfig.ORBS_MANA.get(), SpatialConfig.ORBS_COOLDOWN.get());
        if (stage < 0) return;
        List<LivingEntity> targets = targetsAhead(p);
        Swarm s = spawn(p, stage);
        int[] assign = OrbRules.assign(s.orbs.length, targets.size());
        for (int i = 0; i < s.orbs.length; i++) launch(s.orbs[i], assign[i] < 0 ? -1 : targets.get(assign[i]).getId(), fanVelocity(p, i, s.orbs.length));
        sound(p, 1.3F);
    }

    private static void guard(ServerPlayer p) {
        int stage = SpatialMagic.payAmplified(p, KEY_GUARD, SpatialMagic.ORBS, SpatialConfig.GUARD_MANA.get(), SpatialConfig.GUARD_COOLDOWN.get());
        if (stage < 0) return;
        Swarm s = spawn(p, stage);
        s.guardUntil = p.level().getGameTime() + SpatialConfig.GUARD_TICKS.get();
        sound(p, 0.9F);
    }

    private static void focus(ServerPlayer p) {
        if (!SpatialMagic.COOLDOWNS.ready(p, KEY_FOCUS)) return;
        LivingEntity target = SpatialAim.entity(p, SpatialConfig.FOCUS_RANGE.get());
        if (target == null) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_no_target");
            return;
        }
        int stage = SpatialMagic.payAmplified(p, KEY_FOCUS, SpatialMagic.ORBS, SpatialConfig.FOCUS_MANA.get(), SpatialConfig.FOCUS_COOLDOWN.get());
        if (stage < 0) return;
        Swarm s = spawn(p, stage);
        if (SpatialCracks.take(p, target)) s.cracked = target.getId();
        for (int i = 0; i < s.orbs.length; i++) launch(s.orbs[i], target.getId(), fanVelocity(p, i, s.orbs.length));
        sound(p, 1.6F);
    }

    /** Os orbes nascem em leque atrás dos ombros do mago. */
    private static Swarm spawn(ServerPlayer p, int stage) {
        Swarm s = new Swarm(nextId++, p.getUUID(), p.level().dimension(), ManaMethodRules.orbs(stage, SpatialConfig.ORBS_COUNT.get()));
        Vec3 look = p.getViewVector(1.0F), right = right(p), base = p.getEyePosition().subtract(look.scale(0.5D)).add(0, 0.2D, 0);
        for (int i = 0; i < s.orbs.length; i++) {
            double k = s.orbs.length == 1 ? 0.0D : i / (double) (s.orbs.length - 1) - 0.5D;
            Orb o = new Orb();
            o.pos = base.add(right.scale(k * 2.4D)).add(0, Math.cos(k * Math.PI) * 0.45D, 0);
            o.life = SpatialConfig.ORBS_LIFE.get();
            s.orbs[i] = o;
        }
        SWARMS.add(s);
        return s;
    }

    private static void launch(Orb o, int target, Vec3 vel) {
        o.flying = true;
        o.target = target;
        o.vel = vel;
        o.life = SpatialConfig.ORBS_LIFE.get();
    }

    /** Saída em leque: para a frente, abrindo para o lado de cada orbe e um pouco para cima. */
    private static Vec3 fanVelocity(ServerPlayer p, int i, int n) {
        double k = n == 1 ? 0.0D : i / (double) (n - 1) - 0.5D;
        Vec3 v = p.getViewVector(1.0F).scale(0.6D).add(right(p).scale(k * 1.1D)).add(0, 0.3D, 0);
        return v.normalize().scale(SpatialConfig.ORBS_SPEED.get());
    }

    private static Vec3 right(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 r = new Vec3(-look.z, 0, look.x);
        return r.lengthSqr() < 1.0E-6D ? new Vec3(1, 0, 0) : r.normalize();
    }

    /** Criaturas no cone à frente, com linha de visão, da mais perto à mais longe. */
    private static List<LivingEntity> targetsAhead(ServerPlayer p) {
        double range = SpatialConfig.ORBS_RANGE.get(), cos = Math.cos(Math.toRadians(CONE_DEGREES));
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        List<LivingEntity> list = new ArrayList<>(p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> {
            if (e == p || !e.isAlive() || !Combat.canHurt(p, e)) return false;
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            return d <= range && d > 1.0E-4D && to.scale(1.0D / d).dot(dir) >= cos && p.hasLineOfSight(e);
        }));
        list.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        return list;
    }

    // ---------------------------------------------------------------- o tick

    static void tick(MinecraftServer server) {
        if (SWARMS.isEmpty()) return;
        for (Iterator<Swarm> it = SWARMS.iterator(); it.hasNext(); ) {
            Swarm s = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(s.owner);
            ServerLevel level = server.getLevel(s.dim);
            if (level == null) {
                it.remove();
                continue;
            }
            if (p == null || !p.isAlive() || p.level() != level || !Magic.SPATIAL.equals(TimeMagic.magic(p))) {
                end(level, s, p);
                it.remove();
                continue;
            }
            s.age++;
            long now = level.getGameTime();
            boolean guarding = now < s.guardUntil;
            boolean any = false;
            for (int i = 0; i < s.orbs.length; i++) {
                Orb o = s.orbs[i];
                if (!o.alive) continue;
                o.before = o.pos;
                if (!o.flying) {
                    if (!guarding) {                                       // a guarda acabou: os orbes do anel se desfazem
                        o.alive = false;
                        continue;
                    }
                    double a = s.age * 0.12D + i * Math.PI * 2 / s.orbs.length;
                    o.pos = p.position().add(Math.cos(a) * RING, p.getBbHeight() * 0.65D + Math.sin(s.age * 0.1D + i) * 0.15D, Math.sin(a) * RING);
                    any = true;
                    continue;
                }
                fly(level, p, s, o);
                any |= o.alive;
            }
            if (guarding && s.age % 4 == 0) guardLaunch(p, s);
            if (!any && !guarding) {
                end(level, s, p);
                it.remove();
                continue;
            }
            sync(level, p, s);
        }
    }

    /** Guarda: um orbe do anel sai em quem chegou perto (monstro, quem mira o mago ou quem o feriu por último). */
    private static void guardLaunch(ServerPlayer p, Swarm s) {
        double r = SpatialConfig.GUARD_RADIUS.get();
        List<LivingEntity> near = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e != p && e.isAlive()
                && Combat.canHurt(p, e) && e.distanceToSqr(p) <= r * r && p.hasLineOfSight(e)
                && (e instanceof Enemy || (e instanceof Mob m && m.getTarget() == p) || (e instanceof Player && p.getLastHurtByMob() == e)));
        if (near.isEmpty()) return;
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        LivingEntity target = near.get(0);
        for (Orb o : s.orbs) {
            if (o.alive && !o.flying) {
                launch(o, target.getId(), target.getBoundingBox().getCenter().subtract(o.pos).normalize().scale(SpatialConfig.ORBS_SPEED.get()));
                p.level().playSound(null, o.pos.x, o.pos.y, o.pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.5F);
                return;
            }
        }
    }

    private static void fly(ServerLevel level, ServerPlayer p, Swarm s, Orb o) {
        if (--o.life <= 0) {
            o.alive = false;
            return;
        }
        Entity e = o.target < 0 ? null : level.getEntity(o.target);
        LivingEntity target = e instanceof LivingEntity le && le.isAlive() ? le : null;
        if (target != null && seen(level, o.pos, target)) {
            Vec3 to = target.getBoundingBox().getCenter().subtract(o.pos);
            double[] v = OrbRules.steer(new double[] { o.vel.x, o.vel.y, o.vel.z }, new double[] { to.x, to.y, to.z },
                    Math.toRadians(SpatialConfig.ORBS_TURN_DEGREES.get()));
            o.vel = new Vec3(v[0], v[1], v[2]);
        }
        Vec3 next = o.pos.add(o.vel);
        var block = level.clip(new ClipContext(o.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        LivingEntity bitten = touched(p, o, next, target);
        if (bitten != null) {
            bite(level, p, s, o, bitten);
            return;
        }
        if (block.getType() != HitResult.Type.MISS) {                       // bateu num bloco: o orbe se desfaz
            o.alive = false;
            fx(level, block.getLocation(), o.vel, 6);
            return;
        }
        o.pos = next;
    }

    /** Em quem o orbe encostou neste passo: o alvo, ou (sem alvo) qualquer um que ele possa ferir no caminho. */
    private static LivingEntity touched(ServerPlayer p, Orb o, Vec3 next, LivingEntity target) {
        if (target != null) return hits(p, target, o.pos, next) ? target : null;
        AABB path = new AABB(o.pos, next).inflate(0.4D);
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, path, e -> e != p && e.isAlive() && Combat.canHurt(p, e))) {
            if (hits(p, e, o.pos, next)) return e;
        }
        return null;
    }

    /** O orbe encosta em {@code e} neste passo, sem uma parede, cerca ou vidraça entre os dois? */
    private static boolean hits(ServerPlayer p, LivingEntity e, Vec3 from, Vec3 to) {
        AABB body = e.getBoundingBox(), box = body.inflate(0.3D);
        Vec3 at = box.contains(from) ? from : box.clip(from, to).orElse(box.contains(to) ? to : null);
        if (at == null) return false;
        Vec3 skin = new Vec3(Math.clamp(at.x, body.minX, body.maxX), Math.clamp(at.y, body.minY, body.maxY), Math.clamp(at.z, body.minZ, body.maxZ));
        return clear(p, from, at) && clear(p, at, skin);
    }

    private static boolean clear(ServerPlayer p, Vec3 from, Vec3 to) {
        return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    private static boolean seen(ServerLevel level, Vec3 from, LivingEntity e) {
        return level.clip(new ClipContext(from, e.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e))
                .getType() == HitResult.Type.MISS;
    }

    /** A mordida: cada orbe conta, um por orbe. */
    private static void bite(ServerLevel level, ServerPlayer p, Swarm s, Orb o, LivingEntity e) {
        o.alive = false;
        SpatialCut.hurt(p, e, SpatialConfig.ORBS_DAMAGE.get().floatValue() * (e.getId() == s.cracked ? SpatialConfig.CRACK_BONUS.get().floatValue() : 1.0F));
        Vec3 at = e.getBoundingBox().clip(o.pos, o.pos.add(o.vel)).orElse(o.pos);
        fx(level, at, o.vel, 8);
        if (e.getId() == s.cracked && !s.burst) {                                // a primeira mordida estoura a rachadura
            s.burst = true;
            PacketDistributor.sendToPlayersNear(level, null, e.getX(), e.getY(), e.getZ(), 64.0D, new Payloads.SpatialFx(Payloads.SpatialFx.CRACK_BURST, e.getId(),
                    e.getBoundingBox().getCenter(), new Vec3(Math.clamp(e.getBbHeight() / 1.95D, 0.45D, 3.0D), 0, 0), 16));
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.6F, 1.4F);
        if (!s.scored) {
            s.scored = true;
            SpaceFragments.add(p);
        }
    }

    private static void fx(ServerLevel level, Vec3 at, Vec3 dir, int ticks) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 64.0D, new Payloads.SpatialFx(Payloads.SpatialFx.BITE, -1, at, dir, ticks));
    }

    private static void sound(ServerPlayer p, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, pitch);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    // ---------------------------------------------------------------- rede

    /** As posições de todos os orbes da revoada (orbe desfeito = NaN, para o cliente não trocar um orbe pelo outro). */
    private static void sync(ServerLevel level, ServerPlayer p, Swarm s) {
        List<Float> xyz = new ArrayList<>(s.orbs.length * 3);
        for (Orb o : s.orbs) {
            xyz.add(o.alive ? (float) o.pos.x : Float.NaN);
            xyz.add(o.alive ? (float) o.pos.y : Float.NaN);
            xyz.add(o.alive ? (float) o.pos.z : Float.NaN);
        }
        PacketDistributor.sendToPlayersNear(level, null, p.getX(), p.getY(), p.getZ(), 64.0D, new Payloads.SpatialOrbs(s.id, p.getId(), xyz));
    }

    private static void end(ServerLevel level, Swarm s, ServerPlayer p) {
        Vec3 at = p != null ? p.position() : s.orbs[0].pos;
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 96.0D, new Payloads.SpatialOrbs(s.id, -1, List.of()));
    }

    // ---------------------------------------------------------------- colisão e Antimagia

    /** Orbes de magos que não se poupam se anulam ao se encontrar (os dois somem). */
    static void collide(MinecraftServer server) {
        for (int i = 0; i < SWARMS.size(); i++) {
            Swarm a = SWARMS.get(i);
            for (int j = i + 1; j < SWARMS.size(); j++) {
                Swarm b = SWARMS.get(j);
                if (a.dim != b.dim || a.owner.equals(b.owner)) continue;
                ServerLevel level = server.getLevel(a.dim);
                if (level == null) continue;
                for (Orb oa : a.orbs) {
                    if (!oa.alive) continue;
                    for (Orb ob : b.orbs) {
                        if (!ob.alive) continue;
                        double d = CollisionRules.closest(xyz(oa.before == null ? oa.pos : oa.before), xyz(oa.pos),
                                xyz(ob.before == null ? ob.pos : ob.before), xyz(ob.pos));
                        if (d > SpatialClash.REACH || !SpatialClash.hostile(server, a.owner, b.owner, d, SpatialClash.REACH)) continue;
                        oa.alive = false;
                        ob.alive = false;
                        SpatialClash.fx(level, oa.pos.add(ob.pos).scale(0.5D), 0.6F);
                        break;
                    }
                }
            }
        }
    }

    private static double[] xyz(Vec3 v) {
        return new double[] { v.x, v.y, v.z };
    }

    /** O estalo de um corte de {@code p} de {@code from} a {@code to}: os orbes de outros magos no caminho se anulam. */
    static int cutThrough(ServerPlayer p, Vec3 from, Vec3 to) {
        int n = 0;
        ServerLevel level = p.level();
        double[] a = { from.x, from.y, from.z }, b = { to.x, to.y, to.z };
        for (Swarm s : SWARMS) {
            if (s.dim != level.dimension() || s.owner.equals(p.getUUID()) || SpatialDominion.spares(p, s.owner)) continue;
            for (Orb o : s.orbs) {
                if (!o.alive) continue;
                double d = CollisionRules.segmentDistance(a, b, new double[] { o.pos.x, o.pos.y, o.pos.z });
                if (!CollisionRules.collides(d, SpatialClash.REACH, false, false)) continue;
                o.alive = false;
                SpatialClash.fx(level, o.pos, 0.6F);
                n++;
            }
        }
        return n;
    }

    /** Antimagia: todo orbe a até {@code r} se desfaz. Devolve quantos. */
    static int negate(ServerLevel level, Vec3 c, double r) {
        int n = 0;
        for (Swarm s : SWARMS) {
            if (s.dim != level.dimension()) continue;
            for (Orb o : s.orbs) {
                if (o.alive && o.pos.distanceToSqr(c) <= r * r) {
                    o.alive = false;
                    Negation.puff(level, o.pos);
                    n++;
                }
            }
        }
        return n;
    }

    static void forget(UUID player) {
        SWARMS.removeIf(s -> s.owner.equals(player));
    }

    static void clear() {
        SWARMS.clear();
    }
}
