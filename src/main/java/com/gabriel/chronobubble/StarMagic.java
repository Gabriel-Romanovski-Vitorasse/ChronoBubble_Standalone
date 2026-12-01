package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Magia da Estrela. O mago espalha estrelas paradas no ar (aglomerados pontiagudos coloridos); cada uma dura um tempo e
 * atira feixes de luz estelar nos inimigos perto. Os Quartis (lança, chicote e escudo, etapa 2) gastam 4 estrelas
 * ligadas em constelação e a Conjunção teleporta o mago para baixo de uma delas.
 *
 * <p>Brilho Estelar (o contrário da Radiância da luz): à noite a céu aberto (e no End) as estrelas batem mais forte e
 * duram mais; de dia a céu aberto é o normal; sem céu (cavernas, Nether) ficam mais fracas. Também multiplica a
 * recuperação de mana.
 */
public final class StarMagic {
    public static final int STAR = 0, HASTA = 1, FLAGELLUM = 2, SCUTUM = 3, CONJUNCTION = 4;
    public static final String[] NAMES = { "star", "star_hasta", "star_flagellum", "star_scutum", "conjunction" };
    /** Cores das estrelas: amarela, ciano, rosa e roxa (uma por estrela, em rodízio). */
    public static final int[] COLORS = { 0xFFE873, 0x7AF2FF, 0xFF8FD6, 0xB98CFF };
    /** Tipos de efeito no cliente ({@link Payloads.StarFx}). */
    public static final int FX_ADD = 0, FX_REMOVE = 1, FX_BEAM = 2, FX_FALL = 3, FX_CLEAR = 4;

    private static final class Star {
        final int id;
        final UUID owner;
        final int ownerEntity;
        final ResourceKey<Level> dim;
        final Vec3 at;
        final long until;
        final int color;
        long nextShot;

        Star(int id, UUID owner, int ownerEntity, ResourceKey<Level> dim, Vec3 at, long until, int color, long nextShot) {
            this.id = id;
            this.owner = owner;
            this.ownerEntity = ownerEntity;
            this.dim = dim;
            this.at = at;
            this.until = until;
            this.color = color;
            this.nextShot = nextShot;
        }
    }

    /** Estrela Cadente a caminho: de quem, onde cai, quando cai e com que força. */
    private record Fall(UUID owner, ResourceKey<Level> dim, Vec3 at, long hitAt, float damage) {
    }

    private static final List<Star> STARS = new ArrayList<>();
    private static final List<Fall> FALLS = new ArrayList<>();
    private static final Map<UUID, Map<Integer, Long>> READY = new HashMap<>();
    private static int nextId = 1;
    private static int nextColor;
    private static final int FALL_TICKS = 20;

    private StarMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) sendAll(p);
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) sendAll(p);
        });
    }

    public static boolean starMagic(Player p) {
        return Magic.STAR.equals(TimeMagic.magic(p));
    }

    // ---------- Brilho Estelar ----------

    /** Multiplicador do Brilho Estelar onde o jogador está (vale no servidor e no cliente, para o HUD). */
    public static float brilliance(Player p) {
        Level level = p.level();
        if (level.dimension() == Level.END) return Config.f(Config.BRILLIANCE_NIGHT);           // o céu do End é só estrelas
        if (!level.dimensionType().hasSkyLight()) return Config.f(Config.BRILLIANCE_HIDDEN);    // Nether
        if (!level.canSeeSky(BlockPos.containing(p.getEyePosition()))) return Config.f(Config.BRILLIANCE_HIDDEN);
        return level.isDarkOutside() ? Config.f(Config.BRILLIANCE_NIGHT) : Config.f(Config.BRILLIANCE_DAY);
    }

    // ---------- lançar ----------

    static void onCast(ServerPlayer p, int spell, int mode) {
        switch (spell) {
            case STAR -> {
                if (mode == Payloads.ALT) fallingStar(p);
                else placeStar(p, mode == Payloads.SHIFT);
            }
            case CONJUNCTION -> {
                if (mode == Payloads.ALT) bar(p, ChatFormatting.GRAY, "star_soon");
                else conjunction(p, mode == Payloads.SHIFT);
            }
            default -> bar(p, ChatFormatting.GRAY, "star_soon");
        }
    }

    static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    private static boolean ready(ServerPlayer p, int spell) {
        long now = p.level().getGameTime();
        Long ready = READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).get(spell);
        if (ready != null && now < ready) {
            bar(p, ChatFormatting.GRAY, "cooldown", String.format(java.util.Locale.ROOT, "%.1f", (ready - now) / 20.0D));
            return false;
        }
        return true;
    }

    /** Recarga pronta e mana suficiente? Se sim, gasta e começa a recarga. */
    private static boolean pay(ServerPlayer p, int spell, double mana, int cooldown) {
        if (!ready(p, spell)) return false;
        if (!TimeMagic.canAffordCharge(p, (float) mana, 0)) {
            bar(p, ChatFormatting.RED, "no_mana");
            return false;
        }
        TimeMagic.spendCharge(p, (float) mana, 0);
        READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(spell, p.level().getGameTime() + cooldown);
        Payloads.cooldown(p, spell, cooldown);
        return true;
    }

    private static void sound(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch);
    }

    private static void fx(ServerLevel level, Payloads.StarFx payload) {
        PacketDistributor.sendToPlayersInDimension(level, payload);
    }

    /** Ponto da mira (até {@code range}): um pouco antes do bloco que a mira acerta, ou no fim do alcance. */
    private static Vec3 aimPoint(ServerPlayer p, double range, double back) {
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? hit.getLocation() : hit.getLocation().subtract(dir.scale(back));
    }

    private static List<Star> starsOf(ServerPlayer p) {
        List<Star> out = new ArrayList<>();
        for (Star s : STARS) if (s.owner.equals(p.getUUID()) && s.dim == p.level().dimension()) out.add(s);
        return out;
    }

    /** Quantas estrelas o jogador pode ter ao mesmo tempo. */
    static int maxStars(ServerPlayer p) {
        return Config.STAR_MAX.get();
    }

    // ---------- Estrela (slot 1) ----------

    /** Tecla: uma estrela no ponto da mira. Shift: uma estrela logo acima de você (marca para voltar com a Conjunção). */
    private static void placeStar(ServerPlayer p, boolean here) {
        if (!pay(p, STAR, Config.STAR_MANA.get(), Config.STAR_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = here ? p.position().add(0, p.getBbHeight() + 0.8D, 0) : aimPoint(p, Config.STAR_RANGE.get(), 0.9D);
        // passou do limite: a estrela mais antiga se apaga
        List<Star> mine = starsOf(p);
        while (mine.size() >= maxStars(p)) {
            Star old = mine.remove(0);
            remove(level, old, false);
        }
        float glow = brilliance(p);
        long now = level.getGameTime();
        long life = Math.round(Config.STAR_SECONDS.get() * 20.0D * glow);
        int color = COLORS[nextColor++ % COLORS.length];
        Star s = new Star(nextId++, p.getUUID(), p.getId(), level.dimension(), at, now + life, color, now + 10);
        STARS.add(s);
        fx(level, new Payloads.StarFx(FX_ADD, s.id, p.getId(), at, at, color, (int) life));
        sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F + level.getRandom().nextFloat() * 0.3F);
        sound(level, at, SoundEvents.BEACON_POWER_SELECT, 0.4F, 2.0F);
        bar(p, ChatFormatting.LIGHT_PURPLE, "star_placed", starsOf(p).size(), maxStars(p), String.format(java.util.Locale.ROOT, "%.1f", glow));
    }

    /** Alt: Estrela Cadente — uma estrela cai do céu no ponto da mira e explode. */
    private static void fallingStar(ServerPlayer p) {
        if (!pay(p, STAR + 10, Config.FALLING_MANA.get(), Config.FALLING_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = aimPoint(p, Config.FALLING_RANGE.get(), 0.1D);
        // desce até o chão embaixo da mira (no máximo 24 blocos)
        HitResult ground = level.clip(new ClipContext(at, at.subtract(0, 24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (ground.getType() != HitResult.Type.MISS) at = ground.getLocation();
        float damage = Config.f(Config.FALLING_DAMAGE) * brilliance(p);
        FALLS.add(new Fall(p.getUUID(), level.dimension(), at, level.getGameTime() + FALL_TICKS, damage));
        fx(level, new Payloads.StarFx(FX_FALL, 0, p.getId(), at, at, COLORS[nextColor++ % COLORS.length], FALL_TICKS));
        sound(level, at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0F, 0.6F);
    }

    private static void impact(MinecraftServer server, Fall f) {
        ServerLevel level = server.getLevel(f.dim());
        if (level == null) return;
        ServerPlayer p = server.getPlayerList().getPlayer(f.owner());
        double r = Config.FALLING_RADIUS.get();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(f.at(), f.at()).inflate(r))) {
            if (!e.isAlive() || e.distanceToSqr(f.at()) > r * r) continue;
            if (p != null && (e == p || !canHurt(p, e))) continue;
            var source = p != null ? p.damageSources().indirectMagic(p, p) : level.damageSources().magic();
            e.hurtServer(level, source, f.damage());
            Vec3 push = e.position().subtract(f.at()).multiply(1, 0, 1);
            if (push.lengthSqr() > 1.0E-4D) e.push(push.normalize().scale(0.5D).add(0, 0.35D, 0));
        }
        level.sendParticles(ParticleTypes.END_ROD, f.at().x, f.at().y + 0.3D, f.at().z, 40, 0.4D, 0.3D, 0.4D, 0.25D);
        level.sendParticles(ParticleTypes.FIREWORK, f.at().x, f.at().y + 0.5D, f.at().z, 30, 0.3D, 0.3D, 0.3D, 0.2D);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFD9C8FF), f.at().x, f.at().y + 0.5D, f.at().z, 1, 0, 0, 0, 0);
        sound(level, f.at(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.4F, 0.8F);
        sound(level, f.at(), SoundEvents.AMETHYST_BLOCK_BREAK, 1.2F, 0.7F);
    }

    // ---------- Conjunção (slot 5) ----------

    /** Tecla: teleporta para baixo da estrela para onde você olha. Shift: para baixo da estrela mais longe. */
    private static void conjunction(ServerPlayer p, boolean farthest) {
        List<Star> mine = starsOf(p);
        if (mine.isEmpty()) {
            bar(p, ChatFormatting.GRAY, "star_none");
            return;
        }
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
        double range = Config.CONJUNCTION_RANGE.get();
        Star target = null;
        double best = farthest ? -1 : Math.cos(Math.toRadians(14.0D));
        for (Star s : mine) {
            double dist = s.at.distanceTo(eye);
            if (dist > range) continue;
            if (farthest) {
                if (dist > best) {
                    best = dist;
                    target = s;
                }
            } else {
                double dot = s.at.subtract(eye).normalize().dot(look);
                if (dot > best) {
                    best = dot;
                    target = s;
                }
            }
        }
        if (target == null) {
            bar(p, ChatFormatting.GRAY, farthest ? "star_too_far" : "star_aim");
            return;
        }
        if (!pay(p, CONJUNCTION, Config.CONJUNCTION_MANA.get(), Config.CONJUNCTION_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 dest = below(p, target.at);
        Vec3 from = p.position();
        level.sendParticles(ParticleTypes.END_ROD, from.x, from.y + 1.0D, from.z, 20, 0.3D, 0.6D, 0.3D, 0.05D);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.0D, from.z, 30, 0.3D, 0.6D, 0.3D, 0.1D);
        sound(level, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.6F);
        // escapa do congelamento do tempo (a magia do espaço das estrelas não fica presa)
        boolean freed = p.hasEffect(ChronoBubble.STASIS);
        if (freed) p.removeEffect(ChronoBubble.STASIS);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        fx(level, new Payloads.StarFx(FX_BEAM, target.id, p.getId(), from.add(0, 1.0D, 0), target.at, target.color, 8));
        level.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.0D, dest.z, 24, 0.3D, 0.6D, 0.3D, 0.08D);
        sound(level, dest, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 2.0F);
        if (freed) bar(p, ChatFormatting.LIGHT_PURPLE, "star_escaped");
    }

    /** O chão logo abaixo da estrela onde o jogador cabe; se não houver (vazio), fica pendurado sob a estrela. */
    private static Vec3 below(ServerPlayer p, Vec3 star) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 top = star.subtract(0, p.getBbHeight() + 0.4D, 0);
        HitResult ground = level.clip(new ClipContext(star, star.subtract(0, 40, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (ground.getType() != HitResult.Type.MISS) {
            Vec3 feet = ground.getLocation();
            if (fits(p, feet)) return feet;
        }
        return fits(p, top) ? top : star.subtract(0, 0.5D, 0);
    }

    private static boolean fits(ServerPlayer p, Vec3 feet) {
        return p.level().noCollision(p, p.getBoundingBox().move(feet.subtract(p.position())));
    }

    // ---------- alvos ----------

    private static boolean canHurt(ServerPlayer p, LivingEntity e) {
        if (e instanceof Player victim) return p.canHarmPlayer(victim);
        if (e instanceof net.minecraft.world.entity.OwnableEntity pet && p.equals(pet.getOwner())) return false;
        return true;
    }

    /** Um inimigo que a estrela ataca sozinha: monstros, ou mobs que estão atacando o dono (nunca jogadores). */
    private static boolean hostile(ServerPlayer owner, LivingEntity e) {
        if (!e.isAlive() || e instanceof Player || !canHurt(owner, e)) return false;
        if (e instanceof net.minecraft.world.entity.monster.Enemy) return true;
        return e instanceof Mob mob && mob.getTarget() == owner;
    }

    // ---------- tick ----------

    static void tick(MinecraftServer server) {
        if (!FALLS.isEmpty()) {
            for (Iterator<Fall> it = FALLS.iterator(); it.hasNext(); ) {
                Fall f = it.next();
                ServerLevel level = server.getLevel(f.dim());
                if (level == null) {
                    it.remove();
                    continue;
                }
                if (level.getGameTime() >= f.hitAt()) {
                    it.remove();
                    impact(server, f);
                }
            }
        }
        if (STARS.isEmpty()) return;
        for (Iterator<Star> it = STARS.iterator(); it.hasNext(); ) {
            Star s = it.next();
            ServerLevel level = server.getLevel(s.dim);
            ServerPlayer owner = server.getPlayerList().getPlayer(s.owner);
            if (level == null || owner == null || !starMagic(owner)) {
                it.remove();
                if (level != null) fx(level, new Payloads.StarFx(FX_REMOVE, s.id, s.ownerEntity, s.at, s.at, s.color, 0));
                continue;
            }
            long now = level.getGameTime();
            if (now >= s.until) {
                it.remove();
                fx(level, new Payloads.StarFx(FX_REMOVE, s.id, s.ownerEntity, s.at, s.at, s.color, 1));
                continue;
            }
            if (now >= s.nextShot && owner.level() == level) shoot(level, owner, s, now);
        }
    }

    /** A estrela atira um feixe no inimigo mais perto que ela enxerga. */
    private static void shoot(ServerLevel level, ServerPlayer owner, Star s, long now) {
        double r = Config.STAR_SHOT_RANGE.get();
        LivingEntity best = null;
        double bestD = r * r;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(r), e -> hostile(owner, e))) {
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5D, 0);
            double d = c.distanceToSqr(s.at);
            if (d >= bestD) continue;
            HitResult hit = level.clip(new ClipContext(s.at, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
            if (hit.getType() != HitResult.Type.MISS) continue;
            best = e;
            bestD = d;
        }
        if (best == null) {
            s.nextShot = now + 5;                                              // ninguém: olha de novo logo
            return;
        }
        s.nextShot = now + Config.STAR_SHOT_TICKS.get();
        Vec3 to = best.position().add(0, best.getBbHeight() * 0.5D, 0);
        best.hurtServer(level, owner.damageSources().indirectMagic(owner, owner), Config.f(Config.STAR_DAMAGE) * brilliance(owner));
        fx(level, new Payloads.StarFx(FX_BEAM, s.id, s.ownerEntity, s.at, to, s.color, 6));
        level.sendParticles(ParticleTypes.END_ROD, to.x, to.y, to.z, 4, 0.15D, 0.15D, 0.15D, 0.03D);
        sound(level, s.at, SoundEvents.AMETHYST_CLUSTER_HIT, 0.6F, 1.8F);
    }

    private static void remove(ServerLevel level, Star s, boolean burst) {
        STARS.remove(s);
        fx(level, new Payloads.StarFx(FX_REMOVE, s.id, s.ownerEntity, s.at, s.at, s.color, burst ? 1 : 0));
    }

    /** Quem entra no mundo ou troca de dimensão recebe as estrelas que já existem ali. */
    private static void sendAll(ServerPlayer viewer) {
        PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_CLEAR, 0, 0, Vec3.ZERO, Vec3.ZERO, 0, 0));
        long now = viewer.level().getGameTime();
        for (Star s : STARS) {
            if (s.dim != viewer.level().dimension()) continue;
            PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_ADD, s.id, s.ownerEntity, s.at, s.at, s.color, (int) Math.max(1, s.until - now)));
        }
    }

    static void forget(UUID player) {
        READY.remove(player);
    }

    static void clear() {
        STARS.clear();
        FALLS.clear();
        READY.clear();
    }
}
