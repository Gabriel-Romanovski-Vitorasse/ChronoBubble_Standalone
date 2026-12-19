package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Fx;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Os golpes especiais das espadas da Antimagia (Shift e Alt de cada slot). Apertar o golpe de uma espada que não está
 * na mão tira ela do grimório primeiro.
 * <ul>
 *   <li><b>Matadora</b> — Shift: postura de bloqueio (por alguns segundos, feitiços e projéteis vindos de frente se
 *   desfazem); Alt: golpe no chão que anula toda magia em volta e fere quem está perto;</li>
 *   <li><b>Habitadora</b> — Shift: absorver (o próximo feitiço ou projétil que acertar fica guardado na espada);
 *   Alt: devolver o que guardou como um corte negro à distância, mais forte;</li>
 *   <li><b>Destruidora</b> — Shift: cortar a magia de um aliado (Stasis, sapo, tamanho, disfarce, sustentados e
 *   efeitos ruins); Alt: corte em leque que fere e quebra escudos, sinos, zonas e golens na frente;</li>
 *   <li><b>Katana Retalhadora</b> — Shift: onda de corte negra que atravessa até 3 inimigos; Alt: saque (avança em
 *   linha reta cortando tudo no caminho).</li>
 * </ul>
 * Cada golpe gasta Energia Negra (metade no Modo Negro) e tem recarga.
 */
public final class AntimagicArts {
    private static final DustParticleOptions DARK = new DustParticleOptions(0x1A1420, 0.9F);
    private static final DustParticleOptions RED = new DustParticleOptions(0x8A1020, 0.7F);
    private static final Cooldowns COOLDOWNS = new Cooldowns();
    /** Postura de bloqueio da Matadora: até quando. */
    private static final Map<UUID, Long> GUARD = new HashMap<>();
    /** Habitadora pronta para absorver: até quando. */
    private static final Map<UUID, Long> ABSORB = new HashMap<>();
    /** O que a Habitadora guardou (dano). */
    private static final Map<UUID, Float> STORED = new HashMap<>();

    private AntimagicArts() {
    }

    static void register(IEventBus bus) {
        bus.addListener(AntimagicArts::onIncoming);
    }

    static void cast(ServerPlayer p, int sword, boolean alt) {
        if (!AntimagicMagic.ensureHeld(p, sword)) return;
        switch (sword) {
            case AntimagicMagic.SLAYER -> {
                if (alt) slam(p);
                else guard(p);
            }
            case AntimagicMagic.DWELLER -> {
                if (alt) release(p);
                else absorb(p);
            }
            case AntimagicMagic.DESTROYER -> {
                if (alt) fan(p);
                else cutAlly(p);
            }
            default -> {
                if (alt) draw(p);
                else wave(p);
            }
        }
    }

    // ---------------------------------------------------------------- Matadora

    private static void guard(ServerPlayer p) {
        if (!pay(p, 1, AntimagicConfig.GUARD_COST.get(), 20)) return;
        long until = p.level().getGameTime() + AntimagicConfig.GUARD_SECONDS.get() * 20L;
        GUARD.put(p.getUUID(), until);
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, AntimagicConfig.GUARD_SECONDS.get() * 20, 1, false, false, true));
        Fx.sound(p, SoundEvents.ANVIL_PLACE, 0.6F, 0.6F);
        Messages.bar(p, ChatFormatting.DARK_RED, "anti_guard", AntimagicConfig.GUARD_SECONDS.get());
    }

    private static void slam(ServerPlayer p) {
        if (!pay(p, 2, AntimagicConfig.SLAM_COST.get(), AntimagicConfig.SLAM_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double r = AntimagicConfig.SLAM_RADIUS.get();
        Vec3 c = p.position();
        int undone = Negation.area(level, c.add(0, 1.0D, 0), r, p);
        double hr = r * 0.6D;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(hr, 2.0D, hr), e -> isTarget(p, e))) {
            if (e.distanceToSqr(p) > hr * hr) continue;
            e.hurtServer(level, p.damageSources().playerAttack(p), Config.f(AntimagicConfig.SLAM_DAMAGE));
            Vec3 push = e.position().subtract(c).normalize().scale(0.8D);
            e.push(push.x, 0.35D, push.z);
        }
        for (int i = 0; i < 48; i++) {                                            // anel negro no chão
            double a = Math.PI * 2 * i / 48;
            level.sendParticles(DARK, c.x + Math.cos(a) * r, c.y + 0.2D, c.z + Math.sin(a) * r, 2, 0.1D, 0.1D, 0.1D, 0.0D);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3D, c.z, 2, 0.5D, 0.1D, 0.5D, 0.0D);
        Fx.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.6F);
        Fx.sound(p, SoundEvents.ANVIL_LAND, 0.8F, 0.5F);
        Messages.bar(p, ChatFormatting.DARK_RED, "anti_slam", undone);
    }

    // ---------------------------------------------------------------- Habitadora

    private static void absorb(ServerPlayer p) {
        if (!pay(p, 3, AntimagicConfig.ABSORB_COST.get(), 20)) return;
        ABSORB.put(p.getUUID(), p.level().getGameTime() + AntimagicConfig.ABSORB_SECONDS.get() * 20L);
        Fx.sound(p, SoundEvents.ENDER_EYE_DEATH, 0.8F, 0.5F);
        Messages.bar(p, ChatFormatting.DARK_RED, "anti_absorb", AntimagicConfig.ABSORB_SECONDS.get());
    }

    private static void release(ServerPlayer p) {
        Float stored = STORED.get(p.getUUID());
        if (stored == null || stored <= 0.0F) {
            Messages.bar(p, ChatFormatting.GRAY, "anti_release_empty");
            return;
        }
        if (!pay(p, 4, AntimagicConfig.RELEASE_COST.get(), AntimagicConfig.RELEASE_COOLDOWN.get())) return;
        STORED.remove(p.getUUID());
        float dmg = Math.max(6.0F, stored * Config.f(AntimagicConfig.RELEASE_MULTIPLIER));
        int hit = slash(p, AntimagicConfig.RELEASE_RANGE.get(), dmg, 99, true);
        Fx.sound(p, SoundEvents.WITHER_SHOOT, 0.8F, 0.6F);
        Messages.bar(p, ChatFormatting.DARK_RED, "anti_release", String.format(java.util.Locale.ROOT, "%.0f", dmg), hit);
    }

    // ---------------------------------------------------------------- Destruidora

    private static void cutAlly(ServerPlayer p) {
        if (!pay(p, 5, AntimagicConfig.CUT_COST.get(), AntimagicConfig.CUT_COOLDOWN.get())) return;
        LivingEntity target = TimeRot.targetInSight(p, AntimagicConfig.CUT_RANGE.get());
        if (target == null || !(target instanceof Player || target instanceof OwnableEntity pet && p.equals(pet.getOwner()))) target = p;
        ServerLevel level = (ServerLevel) p.level();
        int n = Negation.entity(target);
        for (MobEffectInstance e : new ArrayList<>(target.getActiveEffects())) {
            if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                target.removeEffect(e.getEffect());
                n++;
            }
        }
        target.clearFire();
        Negation.puff(level, target.position().add(0, target.getBbHeight() * 0.5D, 0));
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 2, 0.3D, 0.3D, 0.3D, 0.0D);
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.6F);
        if (n > 0) AntimagicMagic.addEnergy(p, n * AntimagicConfig.ANTI_NEGATE_GAIN.get());
        Messages.bar(p, ChatFormatting.DARK_RED, "anti_cut", target.getDisplayName(), n);
    }

    private static void fan(ServerPlayer p) {
        if (!pay(p, 6, AntimagicConfig.FAN_COST.get(), AntimagicConfig.FAN_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double r = AntimagicConfig.FAN_RADIUS.get();
        Vec3 look = p.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        Vec3 eye = p.position().add(0, 1.0D, 0);
        int undone = Negation.area(level, eye.add(flat.scale(r * 0.5D)), r * 0.6D, p);
        int hit = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> isTarget(p, e))) {
            Vec3 to = e.position().subtract(p.position());
            Vec3 toFlat = new Vec3(to.x, 0, to.z);
            if (toFlat.lengthSqr() > r * r || toFlat.lengthSqr() > 1.0E-4D && toFlat.normalize().dot(flat) < 0.5D) continue;   // 120 graus
            e.hurtServer(level, p.damageSources().playerAttack(p), Config.f(AntimagicConfig.FAN_DAMAGE));
            hit++;
        }
        for (int i = -6; i <= 6; i++) {                                          // o leque negro
            double a = Math.toRadians(i * 10);
            Vec3 dir = new Vec3(flat.x * Math.cos(a) - flat.z * Math.sin(a), 0, flat.x * Math.sin(a) + flat.z * Math.cos(a));
            for (double d = 1.0D; d <= r; d += 1.0D) {
                Vec3 at = eye.add(dir.scale(d));
                level.sendParticles(DARK, at.x, at.y, at.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
            }
            if (i % 3 == 0) {
                Vec3 at = eye.add(dir.scale(r * 0.6D));
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.5F);
        Messages.bar(p, ChatFormatting.DARK_RED, "anti_fan", hit, undone);
    }

    // ---------------------------------------------------------------- Katana Retalhadora

    private static void wave(ServerPlayer p) {
        if (!pay(p, 7, AntimagicConfig.WAVE_COST.get(), AntimagicConfig.WAVE_COOLDOWN.get())) return;
        float dmg = Config.f(AntimagicConfig.WAVE_DAMAGE);
        slash(p, AntimagicConfig.WAVE_RANGE.get(), dmg, 3, true);
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.4F);
    }

    private static void draw(ServerPlayer p) {
        if (!pay(p, 8, AntimagicConfig.DRAW_COST.get(), AntimagicConfig.DRAW_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double dist = AntimagicConfig.DRAW_DISTANCE.get() + (AntimagicMagic.blackForm(p) ? 4.0D : 0.0D);
        Vec3 from = p.position();
        Vec3 dest = dashTarget(p, dist);
        if (dest == null) {
            Messages.bar(p, ChatFormatting.GRAY, "anti_dash_blocked");
            return;
        }
        AABB path = p.getBoundingBox().expandTowards(dest.subtract(from)).inflate(0.8D);
        Set<LivingEntity> hit = new HashSet<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, e -> isTarget(p, e))) hit.add(e);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        for (LivingEntity e : hit) {
            e.hurtServer(level, p.damageSources().playerAttack(p), Config.f(AntimagicConfig.DRAW_DAMAGE));
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 1, 0, 0, 0, 0);
            level.sendParticles(RED, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 3, 0.2D, 0.3D, 0.2D, 0.0D);
        }
        for (double t = 0; t <= 1.0D; t += 0.05D) {                              // rastro negro
            Vec3 at = from.lerp(dest, t).add(0, 1.0D, 0);
            level.sendParticles(DARK, at.x, at.y, at.z, 1, 0.1D, 0.3D, 0.1D, 0.0D);
        }
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.8F);
        Fx.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7F, 1.6F);
        Messages.bar(p, ChatFormatting.DARK_RED, "anti_dash", hit.size());
    }

    private static Vec3 dashTarget(ServerPlayer p, double dist) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, Math.max(-0.3D, Math.min(0.4D, look.y)), look.z);
        if (flat.lengthSqr() < 1.0E-4D) return null;
        flat = flat.normalize();
        Vec3 start = p.position().add(0.0D, 0.1D, 0.0D);
        Vec3 mid = start.add(0.0D, p.getEyeHeight() * 0.5D, 0.0D);
        HitResult wall = p.level().clip(new ClipContext(mid, mid.add(flat.scale(dist)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double max = wall.getType() == HitResult.Type.MISS ? dist : wall.getLocation().distanceTo(mid) - 0.8D;
        for (double d = max; d >= 1.0D; d -= 0.5D) {
            Vec3 at = start.add(flat.scale(d));
            if (p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position())))) return at;
        }
        return null;
    }

    // ---------------------------------------------------------------- comum

    /**
     * Um corte negro que voa reto até {@code range} blocos (para numa parede): fere até {@code maxHits} criaturas no
     * caminho e desfaz a magia que encontra. Devolve quantas acertou.
     */
    private static int slash(ServerPlayer p, double range, float damage, int maxHits, boolean negate) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition();
        Vec3 dir = p.getViewVector(1.0F);
        HitResult wall = level.clip(new ClipContext(eye, eye.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double len = wall.getType() == HitResult.Type.MISS ? range : wall.getLocation().distanceTo(eye);
        Set<LivingEntity> done = new HashSet<>();
        for (double d = 1.0D; d <= len; d += 0.75D) {
            Vec3 at = eye.add(dir.scale(d));
            if (d > 2.0D) level.sendParticles(DARK, at.x, at.y, at.z, 1, 0.08D, 0.08D, 0.08D, 0.0D);   // longe do rosto
            if (((int) (d / 0.75D)) % 3 == 0) level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            if (negate && ((int) (d / 0.75D)) % 2 == 0) Negation.area(level, at, 1.2D, p);
            if (done.size() >= maxHits) continue;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(0.6D), e -> isTarget(p, e))) {
                if (done.size() >= maxHits || !done.add(e)) continue;
                e.hurtServer(level, p.damageSources().playerAttack(p), damage);
                level.sendParticles(RED, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 3, 0.2D, 0.3D, 0.2D, 0.0D);
            }
        }
        return done.size();
    }

    /** Postura de bloqueio e absorção: feitiços e projéteis que chegam são desfeitos (ou guardados). */
    private static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !AntimagicMagic.has(p)) return;
        DamageSource src = event.getSource();
        boolean magic = src.is(DamageTypeTags.IS_PROJECTILE) || src.is(DamageTypeTags.WITCH_RESISTANT_TO)
                || src.getDirectEntity() instanceof AbstractHurtingProjectile || src.getDirectEntity() instanceof StasisOrb;
        if (!magic) return;
        long now = p.level().getGameTime();
        ServerLevel level = (ServerLevel) p.level();
        Long absorbUntil = ABSORB.get(p.getUUID());
        if (absorbUntil != null && now < absorbUntil && AntimagicMagic.holds(p, ChronoBubble.DEMON_DWELLER_SWORD.get())) {
            event.setCanceled(true);
            ABSORB.remove(p.getUUID());
            float stored = Math.min(Config.f(AntimagicConfig.ABSORB_CAP), STORED.getOrDefault(p.getUUID(), 0.0F) + event.getAmount());
            STORED.put(p.getUUID(), stored);
            if (src.getDirectEntity() != null && src.getDirectEntity() != src.getEntity()) src.getDirectEntity().discard();
            Negation.puff(level, p.position().add(0, 1.0D, 0));
            Fx.sound(p, SoundEvents.ENDER_EYE_DEATH, 1.0F, 0.4F);
            AntimagicMagic.addEnergy(p, AntimagicConfig.ANTI_NEGATE_GAIN.get());
            Messages.bar(p, ChatFormatting.DARK_RED, "anti_absorbed", String.format(java.util.Locale.ROOT, "%.0f", stored));
            return;
        }
        Long guardUntil = GUARD.get(p.getUUID());
        if (guardUntil != null && now < guardUntil && AntimagicMagic.holds(p, ChronoBubble.DEMON_SLAYER_SWORD.get())) {
            Vec3 from = src.getSourcePosition();
            if (from == null) return;
            Vec3 to = from.subtract(p.getEyePosition());
            Vec3 look = p.getViewVector(1.0F);
            if (to.lengthSqr() > 1.0E-4D && to.normalize().dot(look) < 0.25D) return;     // só de frente (~75 graus)
            event.setCanceled(true);
            if (src.getDirectEntity() != null && src.getDirectEntity() != src.getEntity()) src.getDirectEntity().discard();
            Vec3 at = p.getEyePosition().add(look.scale(0.8D));
            Negation.puff(level, at);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 4, 0.2D, 0.2D, 0.2D, 0.2D);
            Fx.sound(p, SoundEvents.ANVIL_PLACE, 0.7F, 1.4F);
            AntimagicMagic.addEnergy(p, AntimagicConfig.ANTI_NEGATE_GAIN.get());
        }
    }

    /** A cada tick: a postura de bloqueio desfaz projéteis mágicos que chegam de frente. */
    static void tick(MinecraftServer server) {
        if (GUARD.isEmpty()) return;
        for (UUID id : new ArrayList<>(GUARD.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || p.level().getGameTime() >= GUARD.get(id) || !AntimagicMagic.holds(p, ChronoBubble.DEMON_SLAYER_SWORD.get())) {
                GUARD.remove(id);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
            List<Entity> near = level.getEntities(p, p.getBoundingBox().inflate(3.0D),
                    e -> e instanceof StasisOrb || e instanceof LightSword || e instanceof AbstractHurtingProjectile);
            for (Entity e : near) {
                Vec3 to = e.position().subtract(eye);
                if (to.lengthSqr() > 1.0E-4D && to.normalize().dot(look) < 0.25D) continue;
                Negation.puff(level, e.position());
                e.discard();
                AntimagicMagic.addEnergy(p, AntimagicConfig.ANTI_NEGATE_GAIN.get());
            }
            if (level.getGameTime() % 3 == 0) {                                 // a lâmina de pé, na frente
                Vec3 at = eye.add(look.scale(0.9D));
                AntimagicMagic.others(level, p, DARK, at.x, at.y - 0.3D, at.z, 2, 0.25D, 0.5D, 0.25D, 0.0D);
            }
        }
    }

    /** Alvo de um golpe: vivo, não é o próprio mago e pode ser ferido por ele. */
    private static boolean isTarget(ServerPlayer p, LivingEntity e) {
        return e != p && e.isAlive() && Combat.canHurt(p, e);
    }

    private static boolean pay(ServerPlayer p, int key, int cost, int cooldown) {
        if (!COOLDOWNS.ready(p, key)) return false;
        int real = AntimagicMagic.blackForm(p) ? cost / 2 : cost;               // Modo Negro: metade da energia
        if (!p.isCreative() && AntimagicMagic.energy(p) < real) {
            Messages.bar(p, ChatFormatting.GRAY, "anti_no_energy", real);
            return false;
        }
        if (!p.isCreative()) AntimagicMagic.addEnergy(p, -real);
        COOLDOWNS.start(p, key, cooldown);
        return true;
    }

    static void forget(UUID id) {
        COOLDOWNS.forget(id);
        GUARD.remove(id);
        ABSORB.remove(id);
        STORED.remove(id);
    }

    static void clear() {
        COOLDOWNS.clear();
        GUARD.clear();
        ABSORB.clear();
        STORED.clear();
    }
}
