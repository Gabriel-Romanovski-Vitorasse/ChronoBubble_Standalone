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
    public static final int FX_ADD = 0, FX_REMOVE = 1, FX_BEAM = 2, FX_FALL = 3, FX_CLEAR = 4, FX_LANCE = 5, FX_LINK = 6, FX_WHIP = 7,
            FX_SHIELD = 8, FX_SHIELD_OFF = 9, FX_LASSO = 10, FX_FREEZE = 11, FX_GARDEN = 12, FX_GARDEN_OFF = 13, FX_ORBIT_ADD = 14;
    /** \u00d3rbita: raio, altura acima da cabe\u00e7a e velocidade (rad/tick). O cliente usa as mesmas contas. */
    public static final double ORBIT_RADIUS = 1.6D, ORBIT_HEIGHT = -0.5D, ORBIT_SPEED = 0.08D;   // na altura dos bra\u00e7os

    /** Onde est\u00e1 a estrela orbital {@code slot} do jogador no tempo {@code t} (em volta da cabe\u00e7a, girando). */
    public static Vec3 orbitPos(Vec3 feet, double height, int slot, double t) {
        double a = t * ORBIT_SPEED + slot * Math.PI / 2.0D;
        return feet.add(Math.cos(a) * ORBIT_RADIUS, height + ORBIT_HEIGHT + 0.15D * Math.sin(t * 0.1D + slot), Math.sin(a) * ORBIT_RADIUS);
    }

    private static final class Star {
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
        bus.addListener(StarMagic::onIncomingDamage);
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

    private static float rawBrilliance(Player p) {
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
        return pay(p, spell, spell, mana, cooldown);
    }

    /** Igual, mas com a recarga guardada em {@code key} (cada variação tem a sua) e mostrada no slot {@code slot}. */
    private static boolean pay(ServerPlayer p, int key, int slot, double mana, int cooldown) {
        int spell = key;
        if (!ready(p, spell)) return false;
        if (!TimeMagic.canAffordCharge(p, (float) mana, 0)) {
            bar(p, ChatFormatting.RED, "no_mana");
            return false;
        }
        TimeMagic.spendCharge(p, (float) mana, 0);
        READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(spell, p.level().getGameTime() + cooldown);
        Payloads.cooldown(p, slot, cooldown);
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
        return Config.STAR_MAX.get() + (TimeMagic.leggings(p) ? 2 : 0);       // Vestes: +2 estrelas
    }

    // ---------- Estrela (slot 1) ----------

    /** Tecla: uma estrela no ponto da mira. */
    private static void placeStar(ServerPlayer p) {
        if (!pay(p, STAR, Config.STAR_MANA.get(), Config.STAR_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = aimPoint(p, Config.STAR_RANGE.get(), 0.9D);
        spawnStar(p, at);
        sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F + level.getRandom().nextFloat() * 0.3F);
        sound(level, at, SoundEvents.BEACON_POWER_SELECT, 0.4F, 2.0F);
        bar(p, ChatFormatting.LIGHT_PURPLE, "star_placed", starsOf(p).size(), maxStars(p), String.format(java.util.Locale.ROOT, "%.1f", brilliance(p)));
    }

    // ---------- \u00d3rbita (Shift 1) ----------

    /** 4 estrelas girando em volta do mago: cada posi\u00e7\u00e3o tem a sua estrela (ou espera voltar depois de quebrar). */
    private static final class Orbit {
        final int entityId;
        final Star[] slots = new Star[4];
        final long[] regenAt = new long[4];

        Orbit(int entityId) {
            this.entityId = entityId;
        }

        int alive() {
            int n = 0;
            for (Star x : slots) if (x != null) n++;
            return n;
        }
    }

    private static final Map<UUID, Orbit> ORBITS = new HashMap<>();
    private static final net.minecraft.resources.Identifier FLIGHT_ID = ChronoBubble.id("star_flight");

    public static boolean orbitOn(Player p) {
        return ORBITS.containsKey(p.getUUID());
    }

    /**
     * Shift: Constela\u00e7\u00e3o em \u00f3rbita — 4 estrelas aparecem e ficam girando em volta de voc\u00ea at\u00e9 serem quebradas
     * (cada uma segura um proj\u00e9til e volta sozinha depois de um tempo), gastando um pouco de mana por segundo. Apertar de
     * novo desfaz a \u00f3rbita. Com as 4 inteiras, voc\u00ea pode voar como no criativo.
     */
    private static void constellation(ServerPlayer p) {
        if (orbitOn(p)) {
            orbitOff(p, "star_orbit_off");
            return;
        }
        if (!pay(p, STAR + 30, STAR, Config.CONSTELLATION_MANA.get(), Config.CONSTELLATION_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Orbit o = new Orbit(p.getId());
        ORBITS.put(p.getUUID(), o);
        for (int i = 0; i < 4; i++) o.slots[i] = spawnOrbitStar(p, i);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + p.getBbHeight(), p.getZ(), 30, 1.2D, 0.2D, 1.2D, 0.05D);
        sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 1.8F);
        sound(level, p.position(), SoundEvents.BEACON_POWER_SELECT, 0.6F, 1.6F);
        bar(p, ChatFormatting.LIGHT_PURPLE, "star_orbit_on", String.format(java.util.Locale.ROOT, "%.1f", Config.ORBIT_MANA.get()));
    }

    private static Star spawnOrbitStar(ServerPlayer p, int slot) {
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        int color = COLORS[slot % COLORS.length];
        Star s = new Star(nextId++, p.getUUID(), p.getId(), level.dimension(), orbitPos(p.position(), p.getBbHeight(), slot, now),
                Long.MAX_VALUE, color, now + 10);
        s.slot = slot;
        STARS.add(s);
        fx(level, new Payloads.StarFx(FX_ORBIT_ADD, s.id, p.getId(), new Vec3(slot, 0, 0), s.at, color, 0));
        return s;
    }

    /** Desfaz a \u00f3rbita: as estrelas se apagam e o voo acaba. */
    private static void orbitOff(ServerPlayer p, String message) {
        Orbit o = ORBITS.remove(p.getUUID());
        if (o == null) return;
        ServerLevel level = (ServerLevel) p.level();
        for (Star x : o.slots) {
            if (x == null) continue;
            STARS.remove(x);
            fx(level, new Payloads.StarFx(FX_REMOVE, x.id, x.ownerEntity, x.at, x.at, x.color, 0));
        }
        setFlight(p, false);
        if (message != null) bar(p, ChatFormatting.GRAY, message);
    }

    /** Uma estrela da \u00f3rbita saiu (quebrou ou foi gasta num Quartil): a posi\u00e7\u00e3o espera para ganhar outra. */
    private static void orbitLost(Star s, long now) {
        Orbit o = ORBITS.get(s.owner);
        if (o == null || s.slot < 0 || o.slots[s.slot] != s) return;
        o.slots[s.slot] = null;
        o.regenAt[s.slot] = now + Config.ORBIT_REGEN.get();
    }

    /** Voo livre (como no criativo) enquanto a \u00f3rbita est\u00e1 inteira. */
    private static void setFlight(ServerPlayer p, boolean on) {
        var inst = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT);
        if (inst == null) return;
        boolean has = inst.hasModifier(FLIGHT_ID);
        if (on && !has) {
            inst.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(FLIGHT_ID, 1.0D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        } else if (!on && has) {
            inst.removeModifier(FLIGHT_ID);
            if (!p.isCreative() && !p.isSpectator() && p.getAbilities().flying) {
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            }
        }
    }

    /** A cada tick: as estrelas acompanham o mago, seguram proj\u00e9teis, voltam depois de quebrar e cobram a mana. */
    private static void orbitTick(MinecraftServer server) {
        for (UUID id : new ArrayList<>(ORBITS.keySet())) {
            Orbit o = ORBITS.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                ORBITS.remove(id);
                continue;
            }
            if (!p.isAlive() || p.getId() != o.entityId || !starMagic(p)) {
                orbitOff(p, null);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            long now = level.getGameTime();
            if (now % 20 == 0) {                                             // mana por segundo (voando, um pouco mais)
                float cost = Config.f(Config.ORBIT_MANA) + (p.getAbilities().flying ? Config.f(Config.FLIGHT_MANA) : 0.0F);
                if (!TimeMagic.canAffordCharge(p, cost, 0)) {
                    orbitOff(p, "star_orbit_drained");
                    continue;
                }
                TimeMagic.spendCharge(p, cost, 0);
            }
            for (int i = 0; i < 4; i++) {
                Star x = o.slots[i];
                if (x == null) {
                    if (now >= o.regenAt[i]) {                              // a estrela volta
                        o.slots[i] = spawnOrbitStar(p, i);
                        sound(level, o.slots[i].at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 2.0F);
                    }
                    continue;
                }
                if (x.dim != level.dimension()) {                           // trocou de dimens\u00e3o: recome\u00e7a do zero
                    orbitOff(p, null);
                    break;
                }
                x.at = orbitPos(p.position(), p.getBbHeight(), i, now);
            }
            if (!ORBITS.containsKey(id)) continue;
            // proj\u00e9teis de outros que chegam perto: a estrela mais perto se joga na frente e quebra
            Vec3 c = p.position().add(0, p.getBbHeight() * 0.5D, 0);
            for (var proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, p.getBoundingBox().inflate(2.5D),
                    e -> e.isAlive() && e.getOwner() != p)) {
                if (proj.position().distanceToSqr(c) > 2.4D * 2.4D) continue;
                Star best = null;
                for (Star x : o.slots) {
                    if (x != null && (best == null || x.at.distanceToSqr(proj.position()) < best.at.distanceToSqr(proj.position()))) best = x;
                }
                if (best == null) break;
                proj.discard();
                STARS.remove(best);
                orbitLost(best, now);
                fx(level, new Payloads.StarFx(FX_REMOVE, best.id, best.ownerEntity, best.at, best.at, best.color, 1));
                level.sendParticles(ParticleTypes.END_ROD, best.at.x, best.at.y, best.at.z, 14, 0.2D, 0.2D, 0.2D, 0.1D);
                sound(level, best.at, SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 1.6F);
            }
            setFlight(p, o.alive() == 4);
            if (o.alive() < 4 && p.getAbilities().flying && now % 20 == 0) bar(p, ChatFormatting.GRAY, "star_orbit_broken", o.alive());
        }
    }

    /** Cria uma estrela em {@code at} (passou do limite: a mais antiga se apaga). */
    private static void spawnStar(ServerPlayer p, Vec3 at) {
        ServerLevel level = (ServerLevel) p.level();
        List<Star> mine = starsOf(p);
        mine.removeIf(x -> x.slot >= 0);                                    // as da \u00f3rbita n\u00e3o contam no limite
        while (mine.size() >= maxStars(p)) {
            Star old = mine.remove(0);
            remove(level, old, false);
        }
        long now = level.getGameTime();
        long life = Math.round(Config.STAR_SECONDS.get() * 20.0D * brilliance(p) * (TimeMagic.robe(p) ? 2.0D : 1.0D));   // Manto: o dobro
        int color = COLORS[nextColor++ % COLORS.length];
        Star s = new Star(nextId++, p.getUUID(), p.getId(), level.dimension(), at, now + life, color, now + 10);
        STARS.add(s);
        fx(level, new Payloads.StarFx(FX_ADD, s.id, p.getId(), at, at, color, (int) life));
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

    // ---------- Quartis (slots 2 a 4): gastam estrelas ----------

    /** Quantas estrelas um Quartil gasta (conjunto do Rei Mago: uma a menos — etapa 3). */
    static int quartileCost(ServerPlayer p) {
        return TimeMagic.fullSet(p) ? 3 : 4;                                  // conjunto do Rei Mago: uma a menos
    }

    /**
     * Pega as {@code n} estrelas do jogador mais perto dele (no alcance dos Quartis) e as apaga, desenhando um fio de luz
     * de cada uma até {@code to}. Sem estrelas suficientes, avisa e devolve null (nada é gasto).
     */
    private static List<Star> takeStars(ServerPlayer p, int n, Vec3 to) {
        double r = Config.QUARTILE_RANGE.get();
        List<Star> mine = starsOf(p);
        mine.removeIf(s -> s.at.distanceToSqr(p.position()) > r * r);
        if (mine.size() < n) {
            bar(p, ChatFormatting.GRAY, "star_need", n, mine.size());
            return null;
        }
        // primeiro as estrelas colocadas no mundo (das mais perto para as mais longe); s\u00f3 se faltar, as da \u00f3rbita
        mine.sort(java.util.Comparator.<Star>comparingInt(s -> s.slot >= 0 ? 1 : 0).thenComparingDouble(s -> s.at.distanceToSqr(p.position())));
        List<Star> used = new ArrayList<>(mine.subList(0, n));
        ServerLevel level = (ServerLevel) p.level();
        for (Star s : used) {
            remove(level, s, true);
            if (to != null) fx(level, new Payloads.StarFx(FX_LINK, s.id, p.getId(), s.at, to, s.color, 10));
        }
        return used;
    }

    /** O que a mira acerta: a entidade (se houver) ou o bloco, até {@code range}. */
    private static Vec3 aimTarget(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F), end = eye.add(dir.scale(range));
        HitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, end,
                p.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0D), e -> e instanceof LivingEntity && e != p && e.isAlive(), range * range);
        return hit != null ? hit.getLocation() : end;
    }

    /** Dano em tudo que estiver no feixe de {@code from} a {@code to} (largura {@code width}). */
    private static int beamDamage(ServerPlayer p, Vec3 from, Vec3 to, double width, float damage) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 1.0E-3D) return 0;
        Vec3 dir = d.scale(1.0D / len);
        int hits = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(width + 1.0D),
                e -> e != p && e.isAlive() && canHurt(p, e))) {
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5D, 0);
            double along = c.subtract(from).dot(dir);
            if (along < 0 || along > len) continue;
            if (c.subtract(from.add(dir.scale(along))).length() > width + e.getBbWidth() * 0.5D) continue;
            e.hurtServer(level, p.damageSources().indirectMagic(p, p), damage);
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 6, 0.2D, 0.3D, 0.2D, 0.05D);
            hits++;
        }
        return hits;
    }

    /** Quartil Hasta: 4 estrelas juntam a luz num feixe-lança na mira (Alt: Hasta Maior, 8 estrelas, dano em dobro). */
    private static void hasta(ServerPlayer p, boolean major) {
        int n = major ? quartileCost(p) * 2 : quartileCost(p);
        if (starsInReach(p) < n) {
            bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        if (!pay(p, major ? HASTA + 20 : HASTA, HASTA, major ? Config.HASTA_MAJOR_MANA.get() : Config.HASTA_MANA.get(),
                major ? Config.HASTA_MAJOR_COOLDOWN.get() : Config.HASTA_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        // a luz das estrelas converge num ponto na frente do mago e sai como uma lança para a mira
        Vec3 origin = p.getEyePosition().add(p.getViewVector(1.0F).scale(1.6D)).add(0, 0.3D, 0);
        takeStars(p, n, origin);
        Vec3 target = aimTarget(p, Config.HASTA_RANGE.get());
        Vec3 end = origin.add(target.subtract(origin).normalize().scale(Config.HASTA_RANGE.get()));
        HitResult wall = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        float damage = Config.f(Config.HASTA_DAMAGE) * brilliance(p) * (major ? 2.0F : 1.0F);
        beamDamage(p, origin, end, major ? 1.2D : 0.7D, damage);
        fx(level, new Payloads.StarFx(FX_LANCE, major ? 1 : 0, p.getId(), origin, end, major ? 0xFFFFFF : COLORS[nextColor % COLORS.length], major ? 16 : 12));
        level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, major ? 50 : 25, 0.4D, 0.4D, 0.4D, 0.15D);
        sound(level, origin, SoundEvents.BEACON_DEACTIVATE, 1.0F, 1.8F);
        sound(level, origin, SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.8F, 1.6F);
        if (major) sound(level, end, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2F, 0.7F);
    }

    /** Shift: cada uma das 4 estrelas atira num inimigo diferente perto da mira. */
    private static void hastaSplit(ServerPlayer p) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        Vec3 aim = aimTarget(p, Config.HASTA_RANGE.get());
        List<LivingEntity> targets = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(aim, aim).inflate(8.0D),
                e -> e != p && e.isAlive() && canHurt(p, e) && !(e instanceof Player)));
        if (targets.isEmpty()) {
            bar(p, ChatFormatting.GRAY, "star_no_target");
            return;
        }
        if (!pay(p, HASTA + 10, HASTA, Config.HASTA_MANA.get(), Config.HASTA_COOLDOWN.get())) return;
        targets.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(aim)));
        List<Star> used = takeStars(p, n, null);
        float damage = Config.f(Config.HASTA_SPLIT_DAMAGE) * brilliance(p);
        for (int i = 0; i < used.size(); i++) {
            Star s = used.get(i);
            LivingEntity e = targets.get(i % targets.size());
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5D, 0);
            e.hurtServer(level, p.damageSources().indirectMagic(p, p), damage);
            fx(level, new Payloads.StarFx(FX_LANCE, 2, p.getId(), s.at, c, s.color, 10));
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 8, 0.2D, 0.3D, 0.2D, 0.06D);
        }
        sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 1.8F);
    }

    private static int starsInReach(ServerPlayer p) {
        double r = Config.QUARTILE_RANGE.get();
        int n = 0;
        for (Star s : starsOf(p)) if (s.at.distanceToSqr(p.position()) <= r * r) n++;
        return n;
    }

    /** Quartil Flagelo: um chicote de luz varre um arco na frente (Shift: puxa quem acertar para você). */
    private static void whip(ServerPlayer p, boolean pull) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        if (!pay(p, pull ? FLAGELLUM + 10 : FLAGELLUM, FLAGELLUM, Config.WHIP_MANA.get(), Config.WHIP_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 hand = p.getEyePosition().subtract(0, 0.35D, 0);
        takeStars(p, n, hand);
        double r = Config.WHIP_RADIUS.get();
        Vec3 look = p.getViewVector(1.0F).multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4D) look = new Vec3(0, 0, 1);
        look = look.normalize();
        float damage = Config.f(Config.WHIP_DAMAGE) * brilliance(p);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r, 2.5D, r),
                e -> e != p && e.isAlive() && canHurt(p, e))) {
            Vec3 d = e.position().subtract(p.position()).multiply(1, 0, 1);
            double dist = d.length();
            if (dist > r + e.getBbWidth() * 0.5D || dist < 1.0E-3D) continue;
            if (d.normalize().dot(look) < Math.cos(Math.toRadians(65.0D))) continue;   // arco de 130° na frente
            e.hurtServer(level, p.damageSources().indirectMagic(p, p), damage);
            Vec3 knock = pull ? d.normalize().scale(-0.9D).add(0, 0.25D, 0) : d.normalize().scale(0.6D).add(0, 0.2D, 0);
            e.push(knock);
            e.needsSync = true;
            level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 8, 0.2D, 0.3D, 0.2D, 0.2D);
        }
        int sweep = level.getRandom().nextBoolean() ? 1 : -1;
        fx(level, new Payloads.StarFx(FX_WHIP, sweep, p.getId(), hand, look.scale(r), COLORS[nextColor % COLORS.length], 8));
        sound(level, hand, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.4F);
        sound(level, hand, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 2.0F);
    }

    /** Alt: o chicote laça o alvo da mira e o prende por alguns segundos. */
    private static final Map<UUID, Bound> BOUND = new HashMap<>();

    private record Bound(UUID owner, ResourceKey<Level> dim, long until) {
    }

    private static void lasso(ServerPlayer p) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        double range = Config.LASSO_RANGE.get();
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, eye.add(dir.scale(range)),
                p.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0D),
                e -> e instanceof LivingEntity le && le != p && le.isAlive() && canHurt(p, le), range * range);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
            bar(p, ChatFormatting.GRAY, "star_no_target");
            return;
        }
        if (!pay(p, FLAGELLUM + 20, FLAGELLUM, Config.WHIP_MANA.get(), Config.WHIP_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 c = target.position().add(0, target.getBbHeight() * 0.5D, 0);
        takeStars(p, n, c);
        int ticks = Config.LASSO_SECONDS.get() * 20;
        BOUND.put(target.getUUID(), new Bound(p.getUUID(), level.dimension(), level.getGameTime() + ticks));
        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, ticks, 9, false, false), p);
        target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
        target.needsSync = true;
        fx(level, new Payloads.StarFx(FX_LASSO, target.getId(), p.getId(), c, c, COLORS[nextColor % COLORS.length], ticks));
        sound(level, c, SoundEvents.CHAIN_PLACE, 1.0F, 1.4F);
        bar(p, ChatFormatting.LIGHT_PURPLE, "star_lasso", target.getDisplayName(), Config.LASSO_SECONDS.get());
    }

    /** Laçados: ficam parados (sem andar nem pular) e um anel de estrelas gira em volta deles. */
    private static void lassoTick(MinecraftServer server) {
        for (var it = BOUND.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerLevel level = server.getLevel(e.getValue().dim());
            var ent = level == null ? null : level.getEntity(e.getKey());
            if (!(ent instanceof LivingEntity le) || !le.isAlive() || level.getGameTime() >= e.getValue().until()) {
                it.remove();
                continue;
            }
            Vec3 v = le.getDeltaMovement();
            le.setDeltaMovement(0, Math.min(0, v.y), 0);
            le.needsSync = true;
            if (le instanceof Mob mob) mob.getNavigation().stop();
            if (level.getGameTime() % 3 == 0) {
                double a = level.getGameTime() * 0.4D;
                for (int i = 0; i < 4; i++) {
                    double b = a + i * Math.PI / 2;
                    level.sendParticles(ParticleTypes.END_ROD, le.getX() + Math.cos(b) * 0.8D, le.getY() + le.getBbHeight() * 0.5D,
                            le.getZ() + Math.sin(b) * 0.8D, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    // ---------- Quartil Escudo (slot 4) ----------

    /** Uma barreira retangular de luz (4 estrelas nos cantos), em pé: centro, normal (para fora), meia largura e altura. */
    private static final class Shield {
        final int id;
        final UUID owner;
        final ResourceKey<Level> dim;
        final Vec3 center, normal, right;
        final double half, height;
        final long until;
        final boolean reflect;
        float hp;

        Shield(int id, UUID owner, ResourceKey<Level> dim, Vec3 center, Vec3 normal, double half, double height, long until, boolean reflect, float hp) {
            this.id = id;
            this.owner = owner;
            this.dim = dim;
            this.center = center;
            this.normal = normal;
            this.right = new Vec3(-normal.z, 0, normal.x);
            this.half = half;
            this.height = height;
            this.until = until;
            this.reflect = reflect;
            this.hp = hp;
        }

        /** O segmento de {@code a} a {@code b} atravessa o retângulo? Devolve o ponto, ou null. */
        Vec3 cross(Vec3 a, Vec3 b) {
            double da = a.subtract(center).dot(normal), db = b.subtract(center).dot(normal);
            if (da * db > 0 || da == db) return null;
            Vec3 hit = a.add(b.subtract(a).scale(da / (da - db)));
            Vec3 d = hit.subtract(center);
            if (Math.abs(d.dot(right)) > half) return null;
            double y = hit.y - center.y;
            return y < 0 || y > height ? null : hit;
        }
    }

    private static final List<Shield> SHIELDS = new ArrayList<>();

    /** Quartil Escudo: barreira na frente do mago (Alt: a barreira devolve os projéteis). */
    private static void shield(ServerPlayer p, boolean reflect) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        if (!pay(p, reflect ? SCUTUM + 20 : SCUTUM, SCUTUM, Config.SCUTUM_MANA.get(), Config.SCUTUM_COOLDOWN.get())) return;
        Vec3 look = p.getViewVector(1.0F).multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4D) look = new Vec3(0, 0, 1);
        look = look.normalize();
        Vec3 center = p.position().add(look.scale(1.6D));
        takeStars(p, n, center.add(0, 1.4D, 0));
        addShield(p, center, look, 2.0D, 3.0D, reflect);
        bar(p, ChatFormatting.LIGHT_PURPLE, reflect ? "star_shield_reflect" : "star_shield", Config.SCUTUM_SECONDS.get());
    }

    /** Shift: uma caixa de barreiras em volta do aliado da mira (ou de você, se não mirar em ninguém). */
    private static void shieldAlly(ServerPlayer p) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        double range = 24.0D;
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, eye.add(dir.scale(range)),
                p.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0D),
                e -> e instanceof LivingEntity le && le != p && le.isAlive() && ally(p, le), range * range);
        LivingEntity who = hit != null && hit.getEntity() instanceof LivingEntity le ? le : p;
        if (!pay(p, SCUTUM + 10, SCUTUM, Config.SCUTUM_MANA.get(), Config.SCUTUM_COOLDOWN.get())) return;
        Vec3 c = who.position();
        takeStars(p, n, c.add(0, 1.4D, 0));
        double h = Math.max(1.2D, who.getBbWidth() * 0.5D + 0.8D);
        Vec3[] dirs = { new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1) };
        for (Vec3 d : dirs) addShield(p, c.add(d.scale(h)), d, h, who.getBbHeight() + 0.8D, false);
        bar(p, ChatFormatting.LIGHT_PURPLE, "star_shield_ally", who.getDisplayName(), Config.SCUTUM_SECONDS.get());
    }

    private static boolean ally(ServerPlayer p, LivingEntity e) {
        return e instanceof Player || e instanceof net.minecraft.world.entity.OwnableEntity pet && p.equals(pet.getOwner());
    }

    private static void addShield(ServerPlayer p, Vec3 center, Vec3 normal, double half, double height, boolean reflect) {
        ServerLevel level = (ServerLevel) p.level();
        long until = level.getGameTime() + Config.SCUTUM_SECONDS.get() * 20L;
        Shield s = new Shield(nextId++, p.getUUID(), level.dimension(), center, normal, half, height, until, reflect,
                Config.f(Config.SCUTUM_HP) * brilliance(p));
        SHIELDS.add(s);
        int color = reflect ? 0xFFFFFF : COLORS[nextColor++ % COLORS.length];
        fx(level, new Payloads.StarFx(FX_SHIELD, s.id, (int) Math.round(half * 100) * 1000 + (int) Math.round(height * 100), center,
                normal, color, Config.SCUTUM_SECONDS.get() * 20));
        sound(level, center, SoundEvents.BEACON_ACTIVATE, 0.8F, 1.8F);
    }

    private static void breakShield(ServerLevel level, Shield s) {
        SHIELDS.remove(s);
        fx(level, new Payloads.StarFx(FX_SHIELD_OFF, s.id, 1, s.center, s.normal, 0, 0));
        sound(level, s.center, SoundEvents.AMETHYST_BLOCK_BREAK, 1.2F, 1.2F);
        level.sendParticles(ParticleTypes.END_ROD, s.center.x, s.center.y + s.height * 0.5D, s.center.z, 30, s.half * 0.5D, s.height * 0.3D, s.half * 0.5D, 0.1D);
    }

    /** A cada tick: projéteis que atravessariam a barreira somem (ou voltam) e monstros não passam. */
    private static void shieldTick(MinecraftServer server) {
        for (Shield s : new ArrayList<>(SHIELDS)) {
            ServerLevel level = server.getLevel(s.dim);
            if (level == null || level.getGameTime() >= s.until) {
                SHIELDS.remove(s);
                if (level != null) fx(level, new Payloads.StarFx(FX_SHIELD_OFF, s.id, 0, s.center, s.normal, 0, 0));
                continue;
            }
            AABB box = new AABB(s.center, s.center).inflate(s.half + 3.0D, 0, s.half + 3.0D).expandTowards(0, s.height, 0).inflate(0, 1.0D, 0);
            ServerPlayer owner = server.getPlayerList().getPlayer(s.owner);
            for (var proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, box)) {
                if (proj.getOwner() == owner && owner != null) continue;               // os do próprio mago passam
                Vec3 a = proj.position(), b = a.add(proj.getDeltaMovement());
                Vec3 hit = s.cross(a, b);
                if (hit == null) continue;
                if (s.reflect) {
                    Vec3 v = proj.getDeltaMovement();
                    proj.setDeltaMovement(v.subtract(s.normal.scale(2.0D * v.dot(s.normal))));
                    if (owner != null) proj.setOwner(owner);
                    proj.needsSync = true;
                } else {
                    proj.discard();
                }
                level.sendParticles(ParticleTypes.END_ROD, hit.x, hit.y, hit.z, 6, 0.1D, 0.1D, 0.1D, 0.05D);
                sound(level, hit, SoundEvents.AMETHYST_CLUSTER_HIT, 1.0F, 1.6F);
            }
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy)) {
                Vec3 d = e.position().subtract(s.center);
                double depth = d.dot(s.normal), side = Math.abs(d.dot(s.right)), y = e.getY() - s.center.y;
                if (Math.abs(depth) > 0.8D + e.getBbWidth() * 0.5D || side > s.half || y < -1.0D || y > s.height) continue;
                Vec3 push = s.normal.scale(Math.signum(depth == 0 ? 1 : depth) * 0.35D);
                e.push(push.x, 0.05D, push.z);
                e.needsSync = true;
            }
        }
    }

    /** Golpes e magias que atravessariam uma barreira batem nela (ela aguenta um tanto de dano e depois se parte). */
    private static void onIncomingDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (SHIELDS.isEmpty()) return;
        LivingEntity victim = event.getEntity();
        var src = event.getSource().getEntity() != null ? event.getSource().getEntity() : event.getSource().getDirectEntity();
        if (src == null || !(victim.level() instanceof ServerLevel level)) return;
        Vec3 a = src.position().add(0, src.getBbHeight() * 0.5D, 0), b = victim.position().add(0, victim.getBbHeight() * 0.5D, 0);
        for (Shield s : new ArrayList<>(SHIELDS)) {
            if (s.dim != level.dimension() || s.cross(a, b) == null) continue;
            if (src instanceof ServerPlayer sp && sp.getUUID().equals(s.owner)) continue;          // o dono atravessa
            event.setCanceled(true);
            s.hp -= event.getAmount();
            sound(level, b, SoundEvents.AMETHYST_BLOCK_HIT, 1.0F, 1.4F);
            if (s.hp <= 0) breakShield(level, s);
            return;
        }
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
        double range = Config.CONJUNCTION_RANGE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D);   // Botas: +50%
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
        int every = Config.STAR_SHOT_TICKS.get();
        s.nextShot = now + (inGarden(owner, s.at) ? Math.max(1, every / 2) : every);   // no Jardim Estelar: o dobro de feixes
        Vec3 to = best.position().add(0, best.getBbHeight() * 0.5D, 0);
        Vec3 zone = ChronoZone.clipLight(level, s.at, to, owner);                // a Zona do Tempo de outro segura o feixe
        if (zone != null) {
            ChronoZone.frozenLight(level, zone, to.subtract(s.at));
            fx(level, new Payloads.StarFx(FX_BEAM, s.id, s.ownerEntity, s.at, zone, s.color, 6));
            return;
        }
        best.hurtServer(level, owner.damageSources().indirectMagic(owner, owner), Config.f(Config.STAR_DAMAGE) * brilliance(owner));
        fx(level, new Payloads.StarFx(FX_BEAM, s.id, s.ownerEntity, s.at, to, s.color, 6));
        level.sendParticles(ParticleTypes.END_ROD, to.x, to.y, to.z, 4, 0.15D, 0.15D, 0.15D, 0.03D);
        sound(level, s.at, SoundEvents.AMETHYST_CLUSTER_HIT, 0.6F, 1.8F);
    }

    private static void remove(ServerLevel level, Star s, boolean burst) {
        STARS.remove(s);
        if (s.slot >= 0) orbitLost(s, level.getGameTime());
        fx(level, new Payloads.StarFx(FX_REMOVE, s.id, s.ownerEntity, s.at, s.at, s.color, burst ? 1 : 0));
    }

    // ---------- Jardim Estelar (Alt 5) ----------

    /** C\u00fapula de estrelas girando: dono, onde, raio e at\u00e9 quando. */
    private record Garden(int id, UUID owner, ResourceKey<Level> dim, Vec3 center, double radius, long until) {
    }

    private static final List<Garden> GARDENS = new ArrayList<>();

    private static boolean inGarden(ServerPlayer owner, Vec3 at) {
        for (Garden g : GARDENS) {
            if (g.owner().equals(owner.getUUID()) && g.dim() == owner.level().dimension() && g.center().distanceToSqr(at) <= g.radius() * g.radius()) return true;
        }
        return false;
    }

    /**
     * Alt: Jardim Estelar — uma c\u00fapula de estrelas gira em volta de voc\u00ea. L\u00e1 dentro os aliados ficam mais fortes e
     * r\u00e1pidos, os inimigos mais fracos e lentos, e as suas estrelas atiram o dobro. (A vers\u00e3o de uni\u00e3o, que tamb\u00e9m para
     * a magia do Tempo, vem com o segundo grim\u00f3rio.)
     */
    private static void garden(ServerPlayer p) {
        if (!pay(p, CONJUNCTION + 20, CONJUNCTION, Config.GARDEN_MANA.get(), Config.GARDEN_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double r = Config.GARDEN_RADIUS.get() * Math.max(0.8F, brilliance(p));
        long ticks = Config.GARDEN_SECONDS.get() * 20L;
        GARDENS.removeIf(g -> {                                              // um jardim por mago
            if (!g.owner().equals(p.getUUID())) return false;
            fx(level, new Payloads.StarFx(FX_GARDEN_OFF, g.id(), p.getId(), g.center(), g.center(), 0, 0));
            return true;
        });
        Garden g = new Garden(nextId++, p.getUUID(), level.dimension(), p.position(), r, level.getGameTime() + ticks);
        GARDENS.add(g);
        fx(level, new Payloads.StarFx(FX_GARDEN, g.id(), (int) Math.round(r * 100), g.center(), g.center(), 0, (int) ticks));
        sound(level, g.center(), SoundEvents.BEACON_ACTIVATE, 1.2F, 1.4F);
        sound(level, g.center(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.6F);
        bar(p, ChatFormatting.LIGHT_PURPLE, "star_garden", Config.GARDEN_SECONDS.get());
    }

    private static void gardenTick(MinecraftServer server) {
        for (Iterator<Garden> it = GARDENS.iterator(); it.hasNext(); ) {
            Garden g = it.next();
            ServerLevel level = server.getLevel(g.dim());
            ServerPlayer owner = server.getPlayerList().getPlayer(g.owner());
            if (level == null || owner == null || level.getGameTime() >= g.until()) {
                it.remove();
                if (level != null) fx(level, new Payloads.StarFx(FX_GARDEN_OFF, g.id(), 0, g.center(), g.center(), 0, 0));
                continue;
            }
            if (level.getGameTime() % 20 != 0) continue;
            double r = g.radius();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(g.center(), g.center()).inflate(r),
                    e -> e.isAlive() && e.distanceToSqr(g.center()) <= r * r)) {
                if (e == owner || ally(owner, e)) {
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 40, 0, true, true), owner);
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 40, 0, true, true), owner);
                } else if (canHurt(owner, e)) {
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 40, 0, true, true), owner);
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 40, 0, true, true), owner);
                }
            }
        }
    }

    /**
     * A cada 2 s cada jogador recebe a lista das estrelas que existem de verdade na dimens\u00e3o dele (o cliente apaga as que
     * n\u00e3o est\u00e3o nela: nada de estrela "fantasma") e, para o HUD, quantas estrelas ele tem no mundo, o limite e a \u00f3rbita.
     */
    private static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<Integer> ids = new ArrayList<>();
            int placed = 0;
            for (Star s : STARS) {
                if (s.dim != p.level().dimension()) continue;
                ids.add(s.id);
                if (s.owner.equals(p.getUUID()) && s.slot < 0) placed++;
            }
            if (ids.isEmpty() && !starMagic(p)) continue;                       // nada para contar nem apagar
            Orbit o = ORBITS.get(p.getUUID());
            PacketDistributor.sendToPlayer(p, new Payloads.StarSync(ids, placed, starMagic(p) ? maxStars(p) : 0, o == null ? -1 : o.alive()));
        }
    }

    /** Quem entra no mundo ou troca de dimensão recebe as estrelas que já existem ali. */
    private static void sendAll(ServerPlayer viewer) {
        PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_CLEAR, 0, 0, Vec3.ZERO, Vec3.ZERO, 0, 0));
        long now = viewer.level().getGameTime();
        for (Garden g : GARDENS) {
            if (g.dim() != viewer.level().dimension()) continue;
            PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_GARDEN, g.id(), (int) Math.round(g.radius() * 100), g.center(), g.center(), 0,
                    (int) Math.max(1, g.until() - now)));
        }
        for (Star s : STARS) {
            if (s.dim != viewer.level().dimension()) continue;
            if (s.slot >= 0) {
                PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_ORBIT_ADD, s.id, s.ownerEntity, new Vec3(s.slot, 0, 0), s.at, s.color, 0));
                continue;
            }
            PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_ADD, s.id, s.ownerEntity, s.at, s.at, s.color, (int) Math.max(1, s.until - now)));
        }
    }

    static void forget(UUID player) {
        READY.remove(player);
        ORBITS.remove(player);
    }

    static void clear() {
        STARS.clear();
        ORBITS.clear();
        GARDENS.clear();
        SHIELDS.clear();
        BOUND.clear();
        FALLS.clear();
        READY.clear();
    }

    /** Antimagia: apaga estrelas, Quartis Escudo e Jardins Estelares que estão na área anulada. Devolve quantos. */
    static int negate(ServerLevel level, Vec3 center, double r) {
        int n = 0;
        for (Star s : new ArrayList<>(STARS)) {
            if (s.dim != level.dimension() || s.at.distanceToSqr(center) > r * r) continue;
            remove(level, s, true);
            n++;
        }
        for (Shield s : new ArrayList<>(SHIELDS)) {
            if (s.center.distanceToSqr(center) > (r + s.half) * (r + s.half)) continue;
            breakShield(level, s);
            n++;
        }
        for (Iterator<Garden> it = GARDENS.iterator(); it.hasNext(); ) {
            Garden g = it.next();
            if (g.dim() != level.dimension() || g.center().distanceToSqr(center) > (r + g.radius()) * (r + g.radius())) continue;
            it.remove();
            fx(level, new Payloads.StarFx(FX_GARDEN_OFF, g.id(), 0, g.center(), g.center(), 0, 0));
            n++;
        }
        return n;
    }
}
