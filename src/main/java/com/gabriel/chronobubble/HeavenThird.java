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
    record Third(int id, UUID owner, int ownerEntity, ResourceKey<Level> dim, Vec3 center, long born, long until) {
        Third withCenter(Vec3 c) {
            return new Third(id, owner, ownerEntity, dim, c, born, until);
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
        if (mode == Payloads.SHIFT) Messages.bar(p, ChatFormatting.GRAY, "spatial_soon");
        else if (mode == Payloads.ALT) call(p);
        else summon(p);
    }

    private static double radius() {
        return SpatialConfig.THIRD_RADIUS.get();
    }

    private static void summon(ServerPlayer p) {
        if (!SpatialMagic.pay(p, KEY_THIRD, SpatialMagic.THIRD, SpatialConfig.THIRD_MANA.get(), SpatialConfig.THIRD_COOLDOWN.get())) return;
        ServerLevel level = p.level();
        if (THIRDS.containsKey(p.getUUID())) remove(level.getServer(), p.getUUID(), Payloads.SpatialThird.END);   // uma por mago
        Vec3 c = SpatialAim.point(p, SpatialConfig.THIRD_RANGE.get());
        long now = level.getGameTime();
        Third t = new Third(nextId++, p.getUUID(), p.getId(), level.dimension(), c, now, now + SpatialConfig.THIRD_TICKS.get());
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

    static void send(ServerLevel level, Third t, int kind, long now) {
        Vec3 c = t.center();
        PacketDistributor.sendToPlayersNear(level, null, c.x, c.y, c.z, 128.0D,
                new Payloads.SpatialThird(kind, t.id(), t.ownerEntity(), c, (float) radius(), (int) Math.max(0L, t.until() - now)));
    }

    /** Tira a entidade de {@code owner} e avisa os clientes ({@code END} ou {@code DELETE}). */
    static void remove(MinecraftServer server, UUID owner, int endKind) {
        Third t = THIRDS.remove(owner);
        if (t == null) return;
        ServerLevel level = server.getLevel(t.dim());
        if (level != null) send(level, t, endKind, level.getGameTime());
    }

    static void tick(MinecraftServer server) {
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
            if ((now - t.born()) % interval == 0) sweep(server, level, t);
            if ((now - t.born()) % 40 == 20) send(level, t, Payloads.SpatialThird.STATE, now);   // para quem chegou depois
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
        double r = radius();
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

    /** Morte ou saída do dono: a entidade continua (por isso não há forget). Servidor fechando: tudo some. */
    static void clear() {
        THIRDS.clear();
    }
}
