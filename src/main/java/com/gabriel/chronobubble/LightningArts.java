package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Feitiços do Relâmpago inspirados na obra (nomes parecidos, não iguais):
 * <ul>
 *   <li><b>Tenjolia</b> (Shift 1): raio rápido que sai da mão e persegue o alvo da mira;</li>
 *   <li><b>Astrauza Celeste</b> (Alt 1): um círculo mágico se abre no céu, nuvens se juntam e o raio gigante cai;</li>
 *   <li><b>Keraunos</b> (Alt 2 com o Manto): vira relâmpago sobre cinco anéis de runa e atravessa tudo;</li>
 *   <li><b>Esfera Derrubadora</b> (Shift 3 com o Manto) e a rajada (Alt 3): orbes que colapsam e puxam os inimigos;</li>
 *   <li><b>Salim do Trovão</b> (Alt 4, segurar): uma bola de raios cresce na mão e, ao soltar, voa devagar e explode;</li>
 *   <li><b>Nadaras Relâmpago</b> (Shift 5): círculos mágicos em volta do mago atiram raios nos inimigos.</li>
 * </ul>
 */
final class LightningArts {
    private LightningArts() {
    }

    // ---------- Tenjolia: raio que persegue ----------

    private static final class Homing {
        final UUID owner;
        final ResourceKey<Level> dim;
        final int target;
        Vec3 pos;
        int life;

        Homing(UUID owner, ResourceKey<Level> dim, int target, Vec3 pos, int life) {
            this.owner = owner;
            this.dim = dim;
            this.target = target;
            this.pos = pos;
            this.life = life;
        }
    }

    private static final List<Homing> HOMING = new ArrayList<>();

    static void tenjolia(ServerPlayer p) {
        double range = Config.TENJOLIA_RANGE.get();
        LivingEntity target = TimeRot.targetInSight(p, range);
        if (target == null) {                                                // ninguém na mira: o inimigo mais perto num cone à frente
            Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
            target = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
                            e -> e != p && e.isAlive() && !e.isSpectator() && e instanceof Mob
                                    && e.position().add(0, e.getBbHeight() * 0.5D, 0).subtract(eye).normalize().dot(look) > 0.85D)
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
        }
        if (target == null) {
            Messages.bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        if (!LightningMagic.pay(p, LightningSpells.DISCHARGE, Config.TENJOLIA_MANA.get(), Config.TENJOLIA_CHARGE.get(), Config.TENJOLIA_COOLDOWN.get())) return;
        HOMING.add(new Homing(p.getUUID(), p.level().dimension(), target.getId(), LightningMagic.hand(p), 60));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4F, 2.0F);
    }

    private static void homingTick(MinecraftServer server) {
        for (Iterator<Homing> it = HOMING.iterator(); it.hasNext(); ) {
            Homing h = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(h.owner);
            ServerLevel level = server.getLevel(h.dim);
            if (p == null || level == null || --h.life <= 0) {
                it.remove();
                continue;
            }
            if (!(level.getEntity(h.target) instanceof LivingEntity t) || !t.isAlive()) {
                it.remove();
                continue;
            }
            Vec3 aim = t.position().add(0, t.getBbHeight() * 0.55D, 0);
            Vec3 d = aim.subtract(h.pos);
            double speed = 2.2D;
            Vec3 next = d.length() <= speed ? aim : h.pos.add(d.normalize().scale(speed));
            // um pouco de zigue-zague no caminho, como um raio de verdade
            next = next.add((level.getRandom().nextDouble() - 0.5D) * 0.5D, (level.getRandom().nextDouble() - 0.5D) * 0.5D,
                    (level.getRandom().nextDouble() - 0.5D) * 0.5D);
            Vec3 zone = ChronoZone.clipLight(level, h.pos, next, p);
            if (zone != null) {                                              // a Zona do Tempo de outro segura o raio
                ChronoZone.frozenLight(level, zone, next.subtract(h.pos));
                LightningMagic.drawBolt(p, h.pos, zone, 0.07F);
                it.remove();
                continue;
            }
            HitResult wall = level.clip(new ClipContext(h.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (wall.getType() != HitResult.Type.MISS) next = wall.getLocation();
            LightningMagic.drawBolt(p, h.pos, next, 0.07F);
            h.pos = next;
            if (h.pos.distanceToSqr(aim) < 1.2D) {
                LightningMagic.shock(p, t, Config.TENJOLIA_DAMAGE.get());
                level.playSound(null, aim.x, aim.y, aim.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.8F);
                it.remove();
            } else if (wall.getType() != HitResult.Type.MISS) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, next.x, next.y, next.z, 10, 0.15D, 0.15D, 0.15D, 0.2D);
                it.remove();
            }
        }
    }

    // ---------- Astrauza Celeste: círculo no céu, nuvens e o raio gigante ----------

    private record Strike(UUID owner, ResourceKey<Level> dim, Vec3 at, long fireAt, long born) {
    }

    private static final List<Strike> STRIKES = new ArrayList<>();

    static void astrauza(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(Config.SKY_RANGE.get())),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) {
            Messages.bar(p, ChatFormatting.GRAY, "no_target_block");
            return;
        }
        if (!LightningMagic.pay(p, LightningSpells.DISCHARGE, Config.SKY_MANA.get(), Config.SKY_CHARGE.get(), Config.SKY_COOLDOWN.get())) return;
        long now = p.level().getGameTime();
        STRIKES.add(new Strike(p.getUUID(), p.level().dimension(), hit.getLocation(), now + Config.SKY_WARN_TICKS.get(), now));
        p.level().playSound(null, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    private static void strikeTick(MinecraftServer server) {
        for (Iterator<Strike> it = STRIKES.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            ServerLevel level = server.getLevel(s.dim());
            ServerPlayer p = server.getPlayerList().getPlayer(s.owner());
            if (level == null || p == null) {
                it.remove();
                continue;
            }
            long now = level.getGameTime();
            double k = Math.min(1.0D, (now - s.born()) / (double) Math.max(1, s.fireAt() - s.born()));
            double sky = s.at().y + 16.0D;
            // o círculo mágico no céu (gira e cresce) e as nuvens de tempestade se juntando em volta
            double r = 1.5D + 3.0D * k;
            for (int i = 0; i < 20; i++) {
                double a = now * 0.15D + i * Math.PI * 2 / 20;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.at().x + Math.cos(a) * r, sky, s.at().z + Math.sin(a) * r, 1, 0, 0, 0, 0);
                if (i % 4 == 0) {
                    double a2 = -now * 0.2D + i * Math.PI * 2 / 20;
                    level.sendParticles(ParticleTypes.END_ROD, s.at().x + Math.cos(a2) * r * 0.55D, sky, s.at().z + Math.sin(a2) * r * 0.55D, 1, 0, 0, 0, 0);
                }
            }
            if (now % 2 == 0) {
                double cr = 9.0D - 4.0D * k;
                for (int i = 0; i < 8; i++) {
                    double a = level.getRandom().nextDouble() * Math.PI * 2;
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, s.at().x + Math.cos(a) * cr, sky + 1.5D, s.at().z + Math.sin(a) * cr,
                            2, 0.6D, 0.3D, 0.6D, 0.0D);
                }
            }
            if (now < s.fireAt()) continue;
            it.remove();
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                bolt.snapTo(s.at().x, s.at().y, s.at().z);
                bolt.setVisualOnly(!Config.SKY_FIRE.get());
                bolt.setCause(p);
                level.addFreshEntity(bolt);
            }
            LightningMagic.drawBoltAt(level, s.at().add(0, 16, 0), s.at(), 0.45F);
            double rr = Config.SKY_RADIUS.get();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(s.at())).inflate(rr),
                    e -> e != p && e.isAlive() && !e.isSpectator() && e.position().distanceTo(s.at()) <= rr + e.getBbWidth())) {
                LightningMagic.shock(p, e, Config.SKY_DAMAGE.get());
            }
            level.sendParticles(ParticleTypes.EXPLOSION, s.at().x, s.at().y + 0.5D, s.at().z, 2, 0.5D, 0.2D, 0.5D, 0);
        }
    }

    // ---------- Keraunos: investida com o Manto ----------

    /** Vira relâmpago sobre cinco anéis de runa e atravessa até o fim do caminho, ferindo tudo (mais longe e mais forte). */
    static void keraunos(ServerPlayer p) {
        if (!LightningMagic.pay(p, LightningSpells.FLASH_STEP, Config.PIERCE_MANA.get(), Config.KERAUNOS_CHARGE.get(), Config.PIERCE_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position();
        for (int ring = 0; ring < 5; ring++) {                               // cinco anéis de runa sob os pés
            double r = 0.6D + ring * 0.35D, y = from.y + 0.05D + ring * 0.25D;
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2 / 16 + ring * 0.3D;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x + Math.cos(a) * r, y, from.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
        }
        Vec3 dest = LightningMagic.destination(p, Config.DASH_DISTANCE.get() * Config.KERAUNOS_DISTANCE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D));
        if (dest == null) {
            Messages.bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        AABB path = p.getBoundingBox().expandTowards(dest.subtract(from)).inflate(1.0D);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, e -> e != p && e.isAlive() && !e.isSpectator())) {
            LightningMagic.shock(p, e, Config.KERAUNOS_DAMAGE.get());
            Vec3 push = e.position().subtract(from).multiply(1, 0, 1);
            if (push.lengthSqr() > 1.0E-4D) e.push(push.normalize().scale(0.6D).add(0, 0.3D, 0));
        }
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        LightningMagic.drawBolt(p, from.add(mid), dest.add(mid), 0.28F);
        LightningMagic.drawBolt(p, from.add(mid).add(0, 0.4D, 0), dest.add(mid), 0.12F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, dest.x, dest.y + 1.0D, dest.z, 40, 0.5D, 0.8D, 0.5D, 0.4D);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.7F, 1.6F);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    // ---------- orbes: Esfera Derrubadora e Salim do Trovão ----------

    /** Orbe voando: de quem, onde, para onde vai, quanto vive, se é a bola grande (Salim) e com que força. */
    private static final class Orb {
        final UUID owner;
        final ResourceKey<Level> dim;
        Vec3 pos, vel;
        int life;
        final boolean big;
        final double damage, radius;

        Orb(UUID owner, ResourceKey<Level> dim, Vec3 pos, Vec3 vel, int life, boolean big, double damage, double radius) {
            this.owner = owner;
            this.dim = dim;
            this.pos = pos;
            this.vel = vel;
            this.life = life;
            this.big = big;
            this.damage = damage;
            this.radius = radius;
        }
    }

    private static final List<Orb> ORBS = new ArrayList<>();
    /** Rajada da Esfera Derrubadora: quantos orbes ainda faltam e quando sai o próximo. */
    private static final Map<UUID, int[]> BARRAGE = new HashMap<>();

    /** Shift 3 (Manto ligado): um orbe pequeno e rápido que, ao acertar, colapsa e puxa quem estiver perto. */
    static void downOrb(ServerPlayer p) {
        if (!LightningMagic.mantleOn(p)) {
            Messages.bar(p, ChatFormatting.GRAY, "mantle_needed");
            return;
        }
        if (!LightningMagic.pay(p, LightningSpells.MANTLE, Config.ORB_MANA.get(), Config.ORB_CHARGE.get(), Config.ORB_COOLDOWN.get())) return;
        throwOrb(p);
    }

    /** Alt 3 (Manto ligado): rajada de orbes, um de cada mão, um atrás do outro. */
    static void barrage(ServerPlayer p) {
        if (!LightningMagic.mantleOn(p)) {
            Messages.bar(p, ChatFormatting.GRAY, "mantle_needed");
            return;
        }
        if (!LightningMagic.pay(p, LightningSpells.MANTLE, Config.ORB_MANA.get() * 2, Config.BARRAGE_CHARGE.get(), Config.BARRAGE_COOLDOWN.get())) return;
        BARRAGE.put(p.getUUID(), new int[] { Config.BARRAGE_COUNT.get(), 0 });
    }

    private static void throwOrb(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        ORBS.add(new Orb(p.getUUID(), p.level().dimension(), LightningMagic.hand(p), look.scale(1.4D), 40, false,
                Config.ORB_DAMAGE.get(), Config.ORB_PULL_RADIUS.get()));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.35F, 1.9F);
    }

    /** Salim do Trovão: quem está carregando a bola (desde quando). */
    private static final Map<UUID, Long> CHARGING = new HashMap<>();

    /** Alt 4 (segurar): a bola de raios começa a crescer na frente da mão; soltar a tecla lança. */
    static void salimStart(ServerPlayer p) {
        if (CHARGING.containsKey(p.getUUID())) return;
        if (!LightningMagic.pay(p, LightningSpells.STATIC_FIELD, Config.SALIM_MANA.get(), Config.SALIM_CHARGE.get(), Config.SALIM_COOLDOWN.get())) return;
        CHARGING.put(p.getUUID(), p.level().getGameTime());
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.8F);
    }

    /** Soltou a tecla: a bola sai devagar para a mira, maior e mais forte quanto mais tempo ficou carregando. */
    static void onRelease(ServerPlayer p, int spell) {
        if (spell == LightningSpells.STATIC_FIELD) salimFire(p);
    }

    private static void salimFire(ServerPlayer p) {
        Long start = CHARGING.remove(p.getUUID());
        if (start == null) return;
        double k = Math.min(1.0D, (p.level().getGameTime() - start) / (double) Config.SALIM_CHARGE_TICKS.get());
        double damage = Config.SALIM_MIN_DAMAGE.get() + (Config.SALIM_MAX_DAMAGE.get() - Config.SALIM_MIN_DAMAGE.get()) * k;
        double radius = 2.5D + (Config.SALIM_RADIUS.get() - 2.5D) * k;
        ORBS.add(new Orb(p.getUUID(), p.level().dimension(), salimPos(p, k), p.getViewVector(1.0F).scale(0.55D), 100, true, damage, radius));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.6F, 1.2F + (float) k * 0.4F);
    }

    /** Onde fica a bola enquanto carrega: um pouco à frente da mão (mais longe quanto maior). */
    private static Vec3 salimPos(ServerPlayer p, double k) {
        return LightningMagic.hand(p).add(p.getViewVector(1.0F).scale(0.8D + k * 0.8D));
    }

    private static void orbTick(MinecraftServer server) {
        // carregando o Salim: a bola cresce faiscando; carregada demais, sai sozinha
        for (UUID id : new ArrayList<>(CHARGING.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || !TimeMagic.lightning(p)) {
                CHARGING.remove(id);
                continue;
            }
            long held = p.level().getGameTime() - CHARGING.get(id);
            double k = Math.min(1.0D, held / (double) Config.SALIM_CHARGE_TICKS.get());
            Vec3 at = salimPos(p, k);
            ServerLevel level = (ServerLevel) p.level();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4 + (int) (k * 10), 0.15D + k * 0.35D, 0.15D + k * 0.35D,
                    0.15D + k * 0.35D, 0.05D);
            if (held % 3 == 0) {
                Vec3 r = new Vec3(level.getRandom().nextDouble() - 0.5D, level.getRandom().nextDouble() - 0.5D, level.getRandom().nextDouble() - 0.5D)
                        .normalize().scale(0.3D + k * 0.8D);
                LightningMagic.drawBolt(p, at, at.add(r), 0.03F);
            }
            if (held >= Config.SALIM_CHARGE_TICKS.get() + 60) salimFire(p);
        }
        // rajada: um orbe a cada 4 ticks
        for (UUID id : new ArrayList<>(BARRAGE.keySet())) {
            int[] b = BARRAGE.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || b[0] <= 0) {
                BARRAGE.remove(id);
                continue;
            }
            if (b[1]++ % 4 == 0) {
                throwOrb(p);
                b[0]--;
            }
        }
        for (Iterator<Orb> it = ORBS.iterator(); it.hasNext(); ) {
            Orb o = it.next();
            ServerLevel level = server.getLevel(o.dim);
            ServerPlayer p = server.getPlayerList().getPlayer(o.owner);
            if (level == null || p == null || --o.life <= 0) {
                if (level != null && p != null) burst(level, p, o);
                it.remove();
                continue;
            }
            Vec3 next = o.pos.add(o.vel);
            boolean hit = false;
            HitResult wall = level.clip(new ClipContext(o.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (wall.getType() != HitResult.Type.MISS) {
                next = wall.getLocation();
                hit = true;
            }
            double size = o.big ? 0.4D + o.radius * 0.12D : 0.3D;
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(o.pos, next).inflate(size),
                    e -> e != p && e.isAlive() && !e.isSpectator() && !(e instanceof Player pl && !p.canHarmPlayer(pl))).isEmpty()) hit = true;
            Vec3 zone = ChronoZone.clipLight(level, o.pos, next, p);
            if (zone != null) {                                              // a Zona do Tempo de outro desfaz o orbe
                ChronoZone.frozenLight(level, zone, o.vel);
                it.remove();
                continue;
            }
            o.pos = next;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.pos.x, o.pos.y, o.pos.z, o.big ? 12 : 4, size, size, size, 0.05D);
            if (o.big && level.getGameTime() % 2 == 0) {
                Vec3 r = new Vec3(level.getRandom().nextDouble() - 0.5D, level.getRandom().nextDouble() - 0.5D, level.getRandom().nextDouble() - 0.5D)
                        .normalize().scale(size * 1.6D);
                LightningMagic.drawBolt(p, o.pos, o.pos.add(r), 0.05F);
            }
            if (hit) {
                burst(level, p, o);
                it.remove();
            }
        }
    }

    /** O orbe estoura: o pequeno colapsa e puxa; a bola grande explode empurrando para fora. */
    private static void burst(ServerLevel level, ServerPlayer p, Orb o) {
        double r = o.radius;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(o.pos, o.pos).inflate(r),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.distanceToSqr(o.pos) <= r * r)) {
            if (e instanceof Player pl && !p.canHarmPlayer(pl)) continue;
            LightningMagic.shock(p, e, o.damage);
            Vec3 d = o.pos.subtract(e.position().add(0, e.getBbHeight() * 0.5D, 0));
            if (d.lengthSqr() > 1.0E-4D) {
                Vec3 v = o.big ? d.normalize().scale(-0.8D).add(0, 0.35D, 0) : d.normalize().scale(Math.min(1.0D, d.length() * 0.25D));
                e.push(v.x, v.y, v.z);
                e.needsSync = true;
            }
            LightningMagic.drawBolt(p, o.pos, e.position().add(0, e.getBbHeight() * 0.55D, 0), 0.05F);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.pos.x, o.pos.y, o.pos.z, o.big ? 80 : 25, r * 0.4D, r * 0.4D, r * 0.4D, 0.5D);
        if (o.big) {
            level.sendParticles(ParticleTypes.EXPLOSION, o.pos.x, o.pos.y, o.pos.z, 3, 0.6D, 0.6D, 0.6D, 0);
            level.playSound(null, o.pos.x, o.pos.y, o.pos.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 1.1F);
        } else {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, o.pos.x, o.pos.y, o.pos.z, 30, r * 0.4D, r * 0.4D, r * 0.4D, 0.4D);
            level.playSound(null, o.pos.x, o.pos.y, o.pos.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.7F, 1.7F);
        }
    }

    // ---------- Nadaras Relâmpago: círculos mágicos em volta ----------

    private record Nadaras(UUID owner, long born) {
    }

    private static final List<Nadaras> NADARAS = new ArrayList<>();

    /** Shift 5: círculos mágicos aparecem em volta do mago, cada um atira raios no inimigo mais perto. */
    static void nadaras(ServerPlayer p) {
        if (!LightningMagic.pay(p, LightningSpells.STORM, Config.NADARAS_MANA.get(), Config.NADARAS_CHARGE.get(), Config.NADARAS_COOLDOWN.get())) return;
        NADARAS.add(new Nadaras(p.getUUID(), p.level().getGameTime()));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.8F);
    }

    /** Centro do círculo {@code i} (de {@code n}) em volta do mago, girando devagar. */
    private static Vec3 circle(ServerPlayer p, int i, int n, long t) {
        double a = i * Math.PI * 2 / n + t * 0.03D;
        return p.position().add(Math.cos(a) * 2.6D, 1.6D + 0.6D * Math.sin(i * 1.7D), Math.sin(a) * 2.6D);
    }

    private static void nadarasTick(MinecraftServer server) {
        int n = Config.NADARAS_CIRCLES.get();
        for (Iterator<Nadaras> it = NADARAS.iterator(); it.hasNext(); ) {
            Nadaras nd = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(nd.owner());
            if (p == null || !p.isAlive()) {
                it.remove();
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            long age = level.getGameTime() - nd.born();
            if (age > 60) {
                it.remove();
                continue;
            }
            for (int i = 0; i < n; i++) {
                Vec3 c = circle(p, i, n, level.getGameTime());
                Vec3 out = c.subtract(p.position().add(0, c.y - p.getY(), 0)).normalize();
                Vec3 side = new Vec3(-out.z, 0, out.x);
                if (age % 2 == 0) {                                          // o círculo mágico em pé, virado para fora
                    for (int j = 0; j < 12; j++) {
                        double a = j * Math.PI * 2 / 12 + age * 0.2D;
                        Vec3 pt = c.add(side.scale(Math.cos(a) * 0.7D)).add(0, Math.sin(a) * 0.7D, 0);
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
                    }
                }
                // cada círculo atira três vezes, em momentos diferentes
                if (age >= 10 && (age + i * 4) % 16 == 0) {
                    LivingEntity t = nearestEnemy(p, c, 16.0D);
                    if (t != null) {
                        Vec3 to = t.position().add(0, t.getBbHeight() * 0.55D, 0);
                        LightningMagic.drawBolt(p, c, to, 0.08F);
                        LightningMagic.shock(p, t, Config.NADARAS_DAMAGE.get(), false);
                        level.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.35F, 1.9F);
                    }
                }
            }
        }
    }

    private static LivingEntity nearestEnemy(ServerPlayer p, Vec3 from, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(r),
                        e -> e != p && e.isAlive() && !e.isSpectator() && (e instanceof net.minecraft.world.entity.monster.Enemy
                                || e instanceof Mob m && m.getTarget() == p) && p.hasLineOfSight(e))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(from))).orElse(null);
    }

    // ---------- tick e limpeza ----------

    static void tick(MinecraftServer server) {
        if (!HOMING.isEmpty()) homingTick(server);
        if (!STRIKES.isEmpty()) strikeTick(server);
        if (!ORBS.isEmpty() || !CHARGING.isEmpty() || !BARRAGE.isEmpty()) orbTick(server);
        if (!NADARAS.isEmpty()) nadarasTick(server);
    }

    static void forget(UUID player) {
        CHARGING.remove(player);
        BARRAGE.remove(player);
    }

    static void clear() {
        HOMING.clear();
        STRIKES.clear();
        ORBS.clear();
        CHARGING.clear();
        BARRAGE.clear();
        NADARAS.clear();
    }

    /** Antimagia: some com raios teleguiados, esferas e raios do céu a caminho na área anulada. Devolve quantos. */
    static int negate(ServerLevel level, Vec3 center, double r) {
        int n = 0;
        double r2 = r * r;
        for (Iterator<Homing> it = HOMING.iterator(); it.hasNext(); ) {
            Homing h = it.next();
            if (h.dim == level.dimension() && h.pos.distanceToSqr(center) <= r2) {
                it.remove();
                n++;
            }
        }
        for (Iterator<Orb> it = ORBS.iterator(); it.hasNext(); ) {
            Orb o = it.next();
            if (o.dim == level.dimension() && o.pos.distanceToSqr(center) <= r2) {
                it.remove();
                n++;
            }
        }
        for (Iterator<Strike> it = STRIKES.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            if (s.dim() == level.dimension() && s.at().distanceToSqr(center) <= r2) {
                it.remove();
                n++;
            }
        }
        return n;
    }
}
