package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Fx;
import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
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
import static com.gabriel.chronobubble.StarOrbit.*;
import static com.gabriel.chronobubble.StarQuartiles.*;
import static com.gabriel.chronobubble.StarShield.*;
import static com.gabriel.chronobubble.StarConjunction.*;
import static com.gabriel.chronobubble.StarGarden.*;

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
    public static final int FX_ADD = 0, FX_REMOVE = 1, FX_BEAM = 2, FX_FALL = 3, FX_CLEAR = 4, FX_LANCE = 5, FX_LINK = 6, FX_WHIP = 7,
            FX_SHIELD = 8, FX_SHIELD_OFF = 9, FX_LASSO = 10, FX_FREEZE = 11, FX_GARDEN = 12, FX_GARDEN_OFF = 13, FX_ORBIT_ADD = 14;
    /** \u00d3rbita: raio, altura acima da cabe\u00e7a e velocidade (rad/tick). O cliente usa as mesmas contas. */
    public static final double ORBIT_RADIUS = 1.6D, ORBIT_HEIGHT = -0.5D, ORBIT_SPEED = 0.08D;   // na altura dos bra\u00e7os

    /** Onde est\u00e1 a estrela orbital {@code slot} do jogador no tempo {@code t} (em volta da cabe\u00e7a, girando). */
    public static Vec3 orbitPos(Vec3 feet, double height, int slot, double t) {
        double a = t * ORBIT_SPEED + slot * Math.PI / 2.0D;
        return feet.add(Math.cos(a) * ORBIT_RADIUS, height + ORBIT_HEIGHT + 0.15D * Math.sin(t * 0.1D + slot), Math.sin(a) * ORBIT_RADIUS);
    }

    static final class Star {
        final int id;
        final UUID owner;
        final int ownerEntity;
        final ResourceKey<Level> dim;
        Vec3 at;
        long until;
        final int color;
        long nextShot;
        /** Estrela orbital (Shift 1): qual das 4 posi\u00e7\u00f5es da \u00f3rbita (-1 = estrela parada no mundo). */
        int slot = -1;
        /** Parada dentro da Zona do Tempo de outro jogador: n\u00e3o atira e n\u00e3o se apaga. */
        boolean frozen;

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
    record Fall(UUID owner, ResourceKey<Level> dim, Vec3 at, long hitAt, float damage) {
    }

    static final List<Star> STARS = new ArrayList<>();
    static final List<Fall> FALLS = new ArrayList<>();
    static final Cooldowns COOLDOWNS = new Cooldowns();
    static int nextId = 1;
    static int nextColor;
    static final int FALL_TICKS = 20;

    private StarMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener(StarShield::onIncomingDamage);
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
        float b = rawBrilliance(p);
        return TimeMagic.star(p) ? Math.max(1.0F, b) : b;                     // Estrela do Rei Mago: nunca abaixo de 1,0x
    }

    static float rawBrilliance(Player p) {
        Level level = p.level();
        if (level.dimension() == Level.END) return Config.f(StarConfig.BRILLIANCE_NIGHT);           // o céu do End é só estrelas
        if (!level.dimensionType().hasSkyLight()) return Config.f(StarConfig.BRILLIANCE_HIDDEN);    // Nether
        if (!level.canSeeSky(BlockPos.containing(p.getEyePosition()))) return Config.f(StarConfig.BRILLIANCE_HIDDEN);
        return level.isDarkOutside() ? Config.f(StarConfig.BRILLIANCE_NIGHT) : Config.f(StarConfig.BRILLIANCE_DAY);
    }

    // ---------- lançar ----------

    static void onCast(ServerPlayer p, int spell, int mode) {
        switch (spell) {
            case STAR -> {
                if (mode == Payloads.ALT) fallingStar(p);
                else if (mode == Payloads.SHIFT) constellation(p);
                else placeStar(p);
            }
            case HASTA -> {
                if (mode == Payloads.SHIFT) hastaSplit(p);
                else hasta(p, mode == Payloads.ALT);
            }
            case FLAGELLUM -> {
                if (mode == Payloads.ALT) lasso(p);
                else whip(p, mode == Payloads.SHIFT);
            }
            case SCUTUM -> {
                if (mode == Payloads.SHIFT) shieldAlly(p);
                else shield(p, mode == Payloads.ALT);
            }
            case CONJUNCTION -> {
                if (mode == Payloads.ALT) garden(p);
                else conjunction(p, mode == Payloads.SHIFT);
            }
            default -> Messages.bar(p, ChatFormatting.GRAY, "star_soon");
        }
    }

    /** Recarga pronta e mana suficiente? Se sim, gasta e começa a recarga. */
    static boolean pay(ServerPlayer p, int spell, double mana, int cooldown) {
        return pay(p, spell, spell, mana, cooldown);
    }

    /** Igual, mas com a recarga guardada em {@code key} (cada variação tem a sua) e mostrada no slot {@code slot}. */
    static boolean pay(ServerPlayer p, int key, int slot, double mana, int cooldown) {
        int spell = key;
        if (!COOLDOWNS.ready(p, spell)) return false;
        if (!TimeMagic.canAffordCharge(p, (float) mana, 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return false;
        }
        TimeMagic.spendCharge(p, (float) mana, 0);
        COOLDOWNS.start(p, spell, cooldown);
        Payloads.cooldown(p, slot, cooldown);
        return true;
    }

    static void fx(ServerLevel level, Payloads.StarFx payload) {
        PacketDistributor.sendToPlayersInDimension(level, payload);
    }

    /** Ponto da mira (até {@code range}): um pouco antes do bloco que a mira acerta, ou no fim do alcance. */
    static Vec3 aimPoint(ServerPlayer p, double range, double back) {
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? hit.getLocation() : hit.getLocation().subtract(dir.scale(back));
    }

    static List<Star> starsOf(ServerPlayer p) {
        List<Star> out = new ArrayList<>();
        for (Star s : STARS) if (s.owner.equals(p.getUUID()) && s.dim == p.level().dimension()) out.add(s);
        return out;
    }

    /** Quantas estrelas o jogador pode ter ao mesmo tempo. */
    static int maxStars(ServerPlayer p) {
        return StarConfig.STAR_MAX.get() + (TimeMagic.leggings(p) ? 2 : 0);       // Vestes: +2 estrelas
    }

    // ---------- Estrela (slot 1) ----------

    /** Tecla: uma estrela no ponto da mira. */
    static void placeStar(ServerPlayer p) {
        if (!pay(p, STAR, StarConfig.STAR_MANA.get(), StarConfig.STAR_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = aimPoint(p, StarConfig.STAR_RANGE.get(), 0.9D);
        spawnStar(p, at);
        Fx.sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F + level.getRandom().nextFloat() * 0.3F);
        Fx.sound(level, at, SoundEvents.BEACON_POWER_SELECT, 0.4F, 2.0F);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "star_placed", starsOf(p).size(), maxStars(p), String.format(java.util.Locale.ROOT, "%.1f", brilliance(p)));
    }

    // ---------- alvos ----------

    /** Um inimigo que a estrela ataca sozinha: monstros, ou mobs que estão atacando o dono (nunca jogadores). */
    static boolean hostile(ServerPlayer owner, LivingEntity e) {
        if (!e.isAlive() || e instanceof Player || !Combat.canHurt(owner, e)) return false;
        if (e instanceof net.minecraft.world.entity.monster.Enemy) return true;
        return e instanceof Mob mob && mob.getTarget() == owner;
    }

    // ---------- tick ----------

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 40 == 0) syncAll(server);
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
        if (!ORBITS.isEmpty()) orbitTick(server);
        if (!SHIELDS.isEmpty()) shieldTick(server);
        if (!GARDENS.isEmpty()) gardenTick(server);
        if (!BOUND.isEmpty()) lassoTick(server);
        if (STARS.isEmpty()) return;
        for (Iterator<Star> it = STARS.iterator(); it.hasNext(); ) {
            Star s = it.next();
            ServerLevel level = server.getLevel(s.dim);
            ServerPlayer owner = server.getPlayerList().getPlayer(s.owner);
            if (level == null || owner == null || !starMagic(owner)) {
                it.remove();
                if (s.slot >= 0) ORBITS.remove(s.owner);
                if (level != null) fx(level, new Payloads.StarFx(FX_REMOVE, s.id, s.ownerEntity, s.at, s.at, s.color, 0));
                continue;
            }
            long now = level.getGameTime();
            if (now >= s.until) {
                it.remove();
                fx(level, new Payloads.StarFx(FX_REMOVE, s.id, s.ownerEntity, s.at, s.at, s.color, 1));
                continue;
            }
            if (s.slot >= 0) {                                               // da \u00f3rbita: s\u00f3 atira (anda com o mago)
                if (now >= s.nextShot && owner.level() == level) shoot(level, owner, s, now);
                continue;
            }
            // dentro da Zona do Tempo de outro jogador a estrela fica parada: n\u00e3o atira e n\u00e3o se apaga
            if (ChronoZone.insideOtherZone(level, s.at, s.owner)) {
                s.until++;
                if (!s.frozen) {
                    s.frozen = true;
                    fx(level, new Payloads.StarFx(FX_FREEZE, s.id, s.ownerEntity, s.at, s.at, 1, (int) (s.until - now)));
                }
                continue;
            }
            if (s.frozen) {
                s.frozen = false;
                fx(level, new Payloads.StarFx(FX_FREEZE, s.id, s.ownerEntity, s.at, s.at, 0, (int) (s.until - now)));
            }
            if (now >= s.nextShot && owner.level() == level) shoot(level, owner, s, now);
        }
    }

    /** A estrela atira um feixe no inimigo mais perto que ela enxerga. */
    static void shoot(ServerLevel level, ServerPlayer owner, Star s, long now) {
        double r = StarConfig.STAR_SHOT_RANGE.get();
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
        int every = StarConfig.STAR_SHOT_TICKS.get();
        s.nextShot = now + (inGarden(owner, s.at) ? Math.max(1, every / 2) : every);   // no Jardim Estelar: o dobro de feixes
        Vec3 to = best.position().add(0, best.getBbHeight() * 0.5D, 0);
        Vec3 zone = ChronoZone.clipLight(level, s.at, to, owner);                // a Zona do Tempo de outro segura o feixe
        if (zone != null) {
            ChronoZone.frozenLight(level, zone, to.subtract(s.at));
            fx(level, new Payloads.StarFx(FX_BEAM, s.id, s.ownerEntity, s.at, zone, s.color, 6));
            return;
        }
        best.hurtServer(level, owner.damageSources().indirectMagic(owner, owner), Config.f(StarConfig.STAR_DAMAGE) * brilliance(owner));
        fx(level, new Payloads.StarFx(FX_BEAM, s.id, s.ownerEntity, s.at, to, s.color, 6));
        level.sendParticles(ParticleTypes.END_ROD, to.x, to.y, to.z, 4, 0.15D, 0.15D, 0.15D, 0.03D);
        Fx.sound(level, s.at, SoundEvents.AMETHYST_CLUSTER_HIT, 0.6F, 1.8F);
    }

    static void remove(ServerLevel level, Star s, boolean burst) {
        STARS.remove(s);
        if (s.slot >= 0) orbitLost(s, level.getGameTime());
        fx(level, new Payloads.StarFx(FX_REMOVE, s.id, s.ownerEntity, s.at, s.at, s.color, burst ? 1 : 0));
    }

}
