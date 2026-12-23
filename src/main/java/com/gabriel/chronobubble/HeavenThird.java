package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Terço do Céu (slot 5): uma entidade gigante de vidro e luz parada numa área, que expulsa a magia inimiga e apaga
 * projéteis. Continua de pé mesmo se o mago morrer ou sair (tempo fixo); uma por mago. Alt (Chamar) move a entidade
 * para a mira; Shift é o Apagar o Mundo. A entidade é simulada aqui e desenhada pelo cliente.
 */
final class HeavenThird {
    private static final int KEY_THIRD = 4, KEY_DELETE = 14, KEY_CALL = 24;

    /** Uma entidade de pé: {@code id} identifica no cliente (o dono pode morrer e mudar de id de entidade). */
    record Third(int id, UUID owner, int ownerEntity, ResourceKey<Level> dim, Vec3 center, long born, long until, int stage) {
        Third withCenter(Vec3 c) {
            return new Third(id, owner, ownerEntity, dim, c, born, until, stage);
        }

        /** A área dela, maior se nasceu com o círculo do Mana Method. */
        double radius() {
            return ManaMethodRules.third(stage, SpatialConfig.THIRD_RADIUS.get());
        }
    }

    private static final Map<UUID, Third> THIRDS = new HashMap<>();
    private static int nextId = 1;

    private HeavenThird() {
    }

    static Third of(UUID owner) {
        return THIRDS.get(owner);
    }

    static void cast(ServerPlayer p, int mode) {
        if (mode == Payloads.SHIFT) delete(p);
        else if (mode == Payloads.ALT) call(p);
        else summon(p);
    }

    private static void summon(ServerPlayer p) {
        int stage = SpatialMagic.payAmplified(p, KEY_THIRD, SpatialMagic.THIRD, SpatialConfig.THIRD_MANA.get(), SpatialConfig.THIRD_COOLDOWN.get());
        if (stage < 0) return;
        ServerLevel level = p.level();
        if (THIRDS.containsKey(p.getUUID())) remove(level.getServer(), p.getUUID(), Payloads.SpatialThird.END);   // uma por mago
        Vec3 c = SpatialAim.point(p, SpatialConfig.THIRD_RANGE.get());
        long now = level.getGameTime();
        Third t = new Third(nextId++, p.getUUID(), p.getId(), level.dimension(), c, now, now + SpatialRules.kingThird(SpatialConfig.THIRD_TICKS.get(), TimeMagic.fullSet(p)), stage);
        THIRDS.put(p.getUUID(), t);
        send(level, t, Payloads.SpatialThird.SUMMON, now);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 0.6F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2.0F, 0.8F);
    }

    /** Alt: a entidade vai para onde o mago mira (mesma dimensão). Sem entidade, nada é gasto. */
    private static void call(ServerPlayer p) {
        Third t = THIRDS.get(p.getUUID());
        if (t == null || t.dim() != p.level().dimension()) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_no_third");
            return;
        }
        if (!SpatialMagic.pay(p, KEY_CALL, SpatialMagic.THIRD, SpatialConfig.CALL_MANA.get(), SpatialConfig.CALL_COOLDOWN.get())) return;
        Third moved = t.withCenter(SpatialAim.point(p, SpatialConfig.THIRD_RANGE.get()));
        THIRDS.put(p.getUUID(), moved);
        ServerLevel level = p.level();
        send(level, moved, Payloads.SpatialThird.MOVE, level.getGameTime());
        level.playSound(null, moved.center().x, moved.center().y, moved.center().z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.7F);
    }

    // ---------------------------------------------------------------- Apagar o Mundo (Shift)

    /** Um Apagar o Mundo a caminho: o orbe voa até a entidade {@code thirdId} e estoura em {@code at}. */
    private record Pending(int thirdId, long at, int fragments, double radius) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    /**
     * Manda o orbe da varinha para a entidade: ela apaga tudo no alcance (dano enorme e uma esfera de blocos que
     * voltam) e some. Gasta todos os fragmentos (mais fragmentos, mais forte); sem entidade ou sem fragmento, nada.
     */
    private static void delete(ServerPlayer p) {
        if (PENDING.containsKey(p.getUUID())) return;
        Third t = THIRDS.get(p.getUUID());
        int frags = SpaceFragments.count(p);
        if (!ThirdRules.canDelete(t != null && t.dim() == p.level().dimension(), frags)) {
            if (t == null || t.dim() != p.level().dimension()) Messages.bar(p, ChatFormatting.GRAY, "spatial_no_third");
            else Messages.bar(p, ChatFormatting.GRAY, "spatial_no_fragments", 1);
            return;
        }
        if (!ThirdRules.outlasts(p.level().getGameTime(), t.until(), SpatialConfig.DELETE_WINDUP.get())) {
            Messages.bar(p, ChatFormatting.GRAY, "spatial_third_fading");      // some antes do orbe chegar: nada é gasto
            return;
        }
        int stage = SpatialMagic.payAmplified(p, KEY_DELETE, SpatialMagic.THIRD, SpatialConfig.DELETE_MANA.get(), SpatialConfig.DELETE_COOLDOWN.get());
        if (stage < 0) return;
        SpaceFragments.spend(p, frags);
        ServerLevel level = p.level();
        int windup = SpatialConfig.DELETE_WINDUP.get();
        double blast = ManaMethodRules.blast(stage, ThirdRules.deleteRadius(SpatialConfig.DELETE_BASE_RADIUS.get(),
                SpatialConfig.DELETE_RADIUS_PER_FRAGMENT.get(), SpatialConfig.DELETE_MAX_RADIUS.get(), frags));
        PENDING.put(p.getUUID(), new Pending(t.id(), level.getGameTime() + windup, frags, blast));
        Vec3 c = t.center();
        PacketDistributor.sendToPlayersNear(level, null, c.x, c.y, c.z, 128.0D,
                new Payloads.SpatialThird(Payloads.SpatialThird.DELETE, t.id(), p.getId(), c, (float) blast, windup));
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5F, 0.5F);
    }

    private static void tickDelete(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Pending> e = it.next();
            Pending d = e.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Third t = THIRDS.get(e.getKey());
            if (p == null || !p.isAlive() || t == null || t.id() != d.thirdId() || t.dim() != p.level().dimension()) {
                it.remove();                                                    // cancela: a entidade continua
                if (t != null && t.id() == d.thirdId()) {
                    ServerLevel level = server.getLevel(t.dim());
                    if (level != null) send(level, t, Payloads.SpatialThird.STATE, level.getGameTime());
                }
                continue;
            }
            if (p.level().getGameTime() < d.at()) continue;
            it.remove();
            erase(p, t, d.fragments(), d.radius());
        }
    }

    private static void erase(ServerPlayer p, Third t, int frags, double blast) {
        ServerLevel level = p.level();
        Vec3 c = t.center();
        double r = t.radius();
        float dmg = (float) ThirdRules.deleteDamage(SpatialConfig.DELETE_BASE_DAMAGE.get(), SpatialConfig.DELETE_DAMAGE_PER_FRAGMENT.get(), frags);
        for (net.minecraft.world.entity.LivingEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(c, c).inflate(r),
                e -> e != p && e.isAlive() && e.position().distanceToSqr(c) <= r * r && com.gabriel.chronobubble.common.Combat.canHurt(p, e))) {
            SpatialCut.hurt(p, e, dmg);
        }
        net.minecraft.core.BlockPos mid = net.minecraft.core.BlockPos.containing(c);
        AABB body = p.getBoundingBox();
        int[][] cells = SpatialShapes.outsideColumn(SpatialShapes.sphere(mid.getX(), mid.getY(), mid.getZ(), blast),
                body.minX, body.minZ, body.maxX, body.maxZ, body.maxY);
        java.util.List<net.minecraft.core.BlockPos> list = new java.util.ArrayList<>(cells.length);
        for (int[] b : cells) list.add(new net.minecraft.core.BlockPos(b[0], b[1], b[2]));
        list.sort(java.util.Comparator.comparingDouble(b -> b.distSqr(mid)));      // o teto corta a casca de fora
        SpatialErase.erase(p, level, list, SpatialConfig.DELETE_ERASE_LIMIT.get());
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.5F, 0.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.5F, 0.6F);
        remove(level.getServer(), p.getUUID(), Payloads.SpatialThird.ERASED);
    }

    static void send(ServerLevel level, Third t, int kind, long now) {
        Vec3 c = t.center();
        PacketDistributor.sendToPlayersNear(level, null, c.x, c.y, c.z, 128.0D,
                new Payloads.SpatialThird(kind, t.id(), t.ownerEntity(), c, (float) t.radius(), (int) Math.max(0L, t.until() - now)));
    }

    /** Quem renasceu ou trocou de dimensão perdeu o desenho: manda de novo as entidades perto dele. */
    static void sendTo(ServerPlayer p) {
        long now = p.level().getGameTime();
        for (Third t : THIRDS.values()) {
            if (t.dim() != p.level().dimension() || t.center().distanceToSqr(p.position()) > 128.0D * 128.0D) continue;
            PacketDistributor.sendToPlayer(p, new Payloads.SpatialThird(Payloads.SpatialThird.STATE, t.id(), t.ownerEntity(), t.center(),
                    (float) t.radius(), (int) Math.max(0L, t.until() - now)));
        }
    }

    /** Tira a entidade de {@code owner} e avisa os clientes ({@code END} ou {@code DELETE}). */
    static void remove(MinecraftServer server, UUID owner, int endKind) {
        Third t = THIRDS.remove(owner);
        if (t == null) return;
        ServerLevel level = server.getLevel(t.dim());
        if (level != null) send(level, t, endKind, level.getGameTime());
    }

    static void tick(MinecraftServer server) {
        tickDelete(server);
        tickBlades(server);
        if (THIRDS.isEmpty()) return;
        int interval = SpatialConfig.THIRD_SWEEP_INTERVAL.get();
        for (Iterator<Third> it = THIRDS.values().iterator(); it.hasNext(); ) {
            Third t = it.next();
            ServerLevel level = server.getLevel(t.dim());
            if (level == null) {
                it.remove();
                continue;
            }
            long now = level.getGameTime();
            if (!ThirdRules.alive(now, t.until())) {
                it.remove();
                send(level, t, Payloads.SpatialThird.END, now);
                continue;
            }
            if ((now - t.born()) % interval == 0) {
                sweep(server, level, t);
                slow(server, level, t);
            }
            if (ThirdRules.marks(now - t.born(), ManaMethodRules.punch(t.stage(), SpatialConfig.THIRD_BLADE_INTERVAL.get()))) mark(server, level, t, now);
            if ((now - t.born()) % 40 == 20 && !PENDING.containsKey(t.owner())) send(level, t, Payloads.SpatialThird.STATE, now);   // para quem chegou depois
        }
    }

    /**
     * Expulsa a magia inimiga da área: zonas, estrelas, sinos, raios e projéteis. Com o dono fora do servidor, poupa
     * tudo o que é de jogador e só apaga projéteis de mobs.
     */
    private static void sweep(MinecraftServer server, ServerLevel level, Third t) {
        ServerPlayer owner = server.getPlayerList().getPlayer(t.owner());
        Predicate<UUID> spare = owner == null ? u -> true : u -> SpatialDominion.spares(owner, u);
        Vec3 c = t.center();
        double r = t.radius();
        int n = ChronoZone.negate(level, c, r, spare) + StarGarden.negate(level, c, r, spare)
                + LightMagic.negate(level, c, r, spare) + LightningArts.negate(level, c, r, spare);
        for (Entity e : level.getEntities((Entity) null, new AABB(c, c).inflate(r),
                e -> (e instanceof Projectile || e instanceof StasisOrb || e instanceof LightSword) && e.position().distanceToSqr(c) <= r * r)) {
            Entity by = e instanceof Projectile proj ? proj.getOwner() : null;
            if (by instanceof Player pl && spare.test(pl.getUUID())) continue;
            if (by != null && by.getUUID().equals(t.owner())) continue;
            if (e instanceof AbstractArrow) {
                if (e.getDeltaMovement().lengthSqr() < 0.0025D) continue;          // já caída
                e.setDeltaMovement(Vec3.ZERO);
            } else {
                e.discard();
            }
            Vec3 at = e.position();
            PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 64.0D,
                    new Payloads.SpatialFx(Payloads.SpatialFx.BITE, -1, at, Vec3.ZERO, 6));
            n++;
        }
        if (n > 0) level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    // ---------------------------------------------------------------- os socos

    private static final double CORE = 7.0D;

    /** Um soco a caminho: de quem é a entidade, quem ela mira, onde cai e quando. */
    private record Blade(UUID owner, int third, int target, Vec3 at, long when) {
    }

    private static final java.util.List<Blade> BLADES = new java.util.ArrayList<>();

    /** O dono, se está vivo e na dimensão da entidade; sem ele, ela não luta. */
    private static ServerPlayer fighter(MinecraftServer server, Third t) {
        ServerPlayer p = server.getPlayerList().getPlayer(t.owner());
        return p != null && p.isAlive() && p.level().dimension() == t.dim() ? p : null;
    }

    /** Monstros, quem mira o mago e o jogador que o feriu por último, na área. */
    private static java.util.List<net.minecraft.world.entity.LivingEntity> foes(ServerLevel level, ServerPlayer p, Third t) {
        double r = t.radius();
        return level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(t.center(), t.center()).inflate(r), e -> e != p && e.isAlive()
                && !e.isInvulnerable() && e.position().distanceToSqr(t.center()) <= r * r && com.gabriel.chronobubble.common.Combat.canHurt(p, e)
                && (e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p
                || e instanceof Player && p.getLastHurtByMob() == e));
    }

    private static void slow(MinecraftServer server, ServerLevel level, Third t) {
        ServerPlayer p = SpatialConfig.THIRD_SLOW.get() ? fighter(server, t) : null;
        if (p == null) return;
        for (var e : foes(level, p, t)) {
            if (!TimeAging.isBoss(e)) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS,
                    SpatialConfig.THIRD_SWEEP_INTERVAL.get() + 10, 0, false, false), p);
        }
    }

    /** Escolhe o inimigo à vista mais perto do centro e marca o chão embaixo dele. */
    private static void mark(MinecraftServer server, ServerLevel level, Third t, long now) {
        ServerPlayer p = SpatialConfig.THIRD_BLADE_DAMAGE.get() > 0.0D ? fighter(server, t) : null;
        if (p == null || PENDING.containsKey(t.owner())) return;                 // as mãos estão no orbe do Apagar o Mundo
        var foe = foes(level, p, t).stream().filter(e -> sees(level, t.center().add(0, CORE, 0), e) || sees(level, t.center().add(0, 1.5D, 0), e))
                .min(java.util.Comparator.comparingDouble(e -> e.position().distanceToSqr(t.center()))).orElse(null);
        if (foe == null) return;
        int warn = SpatialConfig.THIRD_BLADE_WARN.get();
        Vec3 at = foe.position();
        BLADES.add(new Blade(t.owner(), t.id(), foe.getId(), at, now + warn));
        strike(level, t, at, Math.max(1, warn));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    /** Avisa os clientes: o gigante vai socar {@code at} daqui a {@code ticks} (0 = desistiu). */
    private static void strike(ServerLevel level, Third t, Vec3 at, int ticks) {
        PacketDistributor.sendToPlayersNear(level, null, t.center().x, t.center().y, t.center().z, 128.0D,
                new Payloads.SpatialThird(Payloads.SpatialThird.STRIKE, t.id(), t.ownerEntity(), at, (float) ThirdRules.FIST_RADIUS, ticks));
    }

    private static boolean sees(ServerLevel level, Vec3 from, net.minecraft.world.entity.LivingEntity e) {
        return level.clip(new net.minecraft.world.level.ClipContext(from, e.getBoundingBox().getCenter(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, e)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** O punho cai no lugar marcado: quem saiu dele não é atingido. */
    private static void tickBlades(MinecraftServer server) {
        for (Iterator<Blade> it = BLADES.iterator(); it.hasNext(); ) {
            Blade b = it.next();
            Third t = THIRDS.get(b.owner());
            ServerPlayer p = t == null || t.id() != b.third() ? null : fighter(server, t);
            if (p == null) {
                it.remove();
                ServerLevel there = t == null ? null : server.getLevel(t.dim());
                if (there != null && t.id() == b.third()) strike(there, t, b.at(), 0);
                continue;
            }
            ServerLevel level = p.level();
            if (level.getGameTime() < b.when()) continue;
            it.remove();
            level.playSound(null, b.at().x, b.at().y, b.at().z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 0.5F);
            level.playSound(null, b.at().x, b.at().y, b.at().z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
            if (level.getEntity(b.target()) instanceof net.minecraft.world.entity.LivingEntity e && e.isAlive()
                    && com.gabriel.chronobubble.common.Combat.canHurt(p, e)
                    && ThirdRules.struck(e.position().subtract(b.at()).horizontalDistance(), e.getY() - b.at().y, e.getBbWidth() * 0.5D, ThirdRules.FIST_RADIUS))
                SpatialCut.hurt(p, e, SpatialConfig.THIRD_BLADE_DAMAGE.get().floatValue());
        }
    }

    /** Morte ou saída do dono: a entidade continua, só o Apagar o Mundo a caminho é desfeito. */
    static void forget(UUID player) {
        Pending d = PENDING.remove(player);
        Third t = THIRDS.get(player);
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (d == null || t == null || t.id() != d.thirdId() || server == null) return;
        ServerLevel level = server.getLevel(t.dim());                         // os clientes tiram o orbe parado no núcleo
        if (level != null) send(level, t, Payloads.SpatialThird.STATE, level.getGameTime());
    }

    /** Duas entidades de magos que não se poupam, com os centros mais perto que o raio, se anulam. */
    static void collide(MinecraftServer server) {
        if (THIRDS.size() < 2) return;
        java.util.List<Third> all = new java.util.ArrayList<>(THIRDS.values());
        for (int i = 0; i < all.size(); i++) {
            Third a = all.get(i);
            if (!THIRDS.containsValue(a)) continue;
            for (int j = i + 1; j < all.size(); j++) {
                Third b = all.get(j);
                if (a.dim() != b.dim() || !THIRDS.containsValue(b)) continue;
                double d = a.center().distanceTo(b.center());
                if (!SpatialClash.hostile(server, a.owner(), b.owner(), d, Math.max(a.radius(), b.radius()))) continue;
                ServerLevel level = server.getLevel(a.dim());
                if (level == null) continue;
                PENDING.remove(a.owner());
                PENDING.remove(b.owner());
                remove(server, a.owner(), Payloads.SpatialThird.END);
                remove(server, b.owner(), Payloads.SpatialThird.END);
                SpatialClash.fx(level, a.center().add(b.center()).scale(0.5D).add(0, 7.0D, 0), 4.0F);
                break;
            }
        }
    }

    /** Antimagia: a entidade cuja área encosta no corte se desfaz (e um Apagar o Mundo a caminho não sai). */
    static int negate(ServerLevel level, Vec3 c, double r) {
        int n = 0;
        for (Third t : new java.util.ArrayList<>(THIRDS.values())) {
            double reach = r + t.radius();
            if (t.dim() != level.dimension() || t.center().distanceToSqr(c) > reach * reach) continue;
            PENDING.remove(t.owner());
            remove(level.getServer(), t.owner(), Payloads.SpatialThird.END);
            n++;
        }
        return n;
    }

    /** Servidor fechando: tudo some. */
    static void clear() {
        THIRDS.clear();
        BLADES.clear();
        PENDING.clear();
    }
}
