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
import static com.gabriel.chronobubble.StarMagic.*;
import static com.gabriel.chronobubble.StarOrbit.*;
import static com.gabriel.chronobubble.StarShield.*;
import static com.gabriel.chronobubble.StarConjunction.*;
import static com.gabriel.chronobubble.StarGarden.*;

/** Quartis (Lança e Chicote): gastam estrelas (separado de {@link StarMagic}). */
public final class StarQuartiles {
    private StarQuartiles() {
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
    static List<Star> takeStars(ServerPlayer p, int n, Vec3 to) {
        double r = StarConfig.QUARTILE_RANGE.get();
        List<Star> mine = starsOf(p);
        mine.removeIf(s -> s.at.distanceToSqr(p.position()) > r * r);
        if (mine.size() < n) {
            Messages.bar(p, ChatFormatting.GRAY, "star_need", n, mine.size());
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
    static Vec3 aimTarget(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F), end = eye.add(dir.scale(range));
        HitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, end,
                p.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0D), e -> e instanceof LivingEntity && e != p && e.isAlive(), range * range);
        return hit != null ? hit.getLocation() : end;
    }

    /** Dano em tudo que estiver no feixe de {@code from} a {@code to} (largura {@code width}). */
    static int beamDamage(ServerPlayer p, Vec3 from, Vec3 to, double width, float damage) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 1.0E-3D) return 0;
        Vec3 dir = d.scale(1.0D / len);
        int hits = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(width + 1.0D),
                e -> e != p && e.isAlive() && Combat.canHurt(p, e))) {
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
    static void hasta(ServerPlayer p, boolean major) {
        int n = major ? quartileCost(p) * 2 : quartileCost(p);
        if (starsInReach(p) < n) {
            Messages.bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        if (!pay(p, major ? HASTA + 20 : HASTA, HASTA, major ? StarConfig.HASTA_MAJOR_MANA.get() : StarConfig.HASTA_MANA.get(),
                major ? StarConfig.HASTA_MAJOR_COOLDOWN.get() : StarConfig.HASTA_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        // a luz das estrelas converge num ponto na frente do mago e sai como uma lança para a mira
        Vec3 origin = p.getEyePosition().add(p.getViewVector(1.0F).scale(1.6D)).add(0, 0.3D, 0);
        takeStars(p, n, origin);
        Vec3 target = aimTarget(p, StarConfig.HASTA_RANGE.get());
        Vec3 end = origin.add(target.subtract(origin).normalize().scale(StarConfig.HASTA_RANGE.get()));
        HitResult wall = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        float damage = Config.f(StarConfig.HASTA_DAMAGE) * brilliance(p) * (major ? 2.0F : 1.0F);
        beamDamage(p, origin, end, major ? 1.2D : 0.7D, damage);
        fx(level, new Payloads.StarFx(FX_LANCE, major ? 1 : 0, p.getId(), origin, end, major ? 0xFFFFFF : COLORS[nextColor % COLORS.length], major ? 16 : 12));
        level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, major ? 50 : 25, 0.4D, 0.4D, 0.4D, 0.15D);
        Fx.sound(level, origin, SoundEvents.BEACON_DEACTIVATE, 1.0F, 1.8F);
        Fx.sound(level, origin, SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.8F, 1.6F);
        if (major) Fx.sound(level, end, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2F, 0.7F);
    }

    /** Shift: cada uma das 4 estrelas atira num inimigo diferente perto da mira. */
    static void hastaSplit(ServerPlayer p) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            Messages.bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        Vec3 aim = aimTarget(p, StarConfig.HASTA_RANGE.get());
        List<LivingEntity> targets = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(aim, aim).inflate(8.0D),
                e -> e != p && e.isAlive() && Combat.canHurt(p, e) && !(e instanceof Player)));
        if (targets.isEmpty()) {
            Messages.bar(p, ChatFormatting.GRAY, "star_no_target");
            return;
        }
        if (!pay(p, HASTA + 10, HASTA, StarConfig.HASTA_MANA.get(), StarConfig.HASTA_COOLDOWN.get())) return;
        targets.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(aim)));
        List<Star> used = takeStars(p, n, null);
        float damage = Config.f(StarConfig.HASTA_SPLIT_DAMAGE) * brilliance(p);
        for (int i = 0; i < used.size(); i++) {
            Star s = used.get(i);
            LivingEntity e = targets.get(i % targets.size());
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5D, 0);
            e.hurtServer(level, p.damageSources().indirectMagic(p, p), damage);
            fx(level, new Payloads.StarFx(FX_LANCE, 2, p.getId(), s.at, c, s.color, 10));
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 8, 0.2D, 0.3D, 0.2D, 0.06D);
        }
        Fx.sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 1.8F);
    }

    static int starsInReach(ServerPlayer p) {
        double r = StarConfig.QUARTILE_RANGE.get();
        int n = 0;
        for (Star s : starsOf(p)) if (s.at.distanceToSqr(p.position()) <= r * r) n++;
        return n;
    }

    /** Quartil Flagelo: um chicote de luz varre um arco na frente (Shift: puxa quem acertar para você). */
    static void whip(ServerPlayer p, boolean pull) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            Messages.bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        if (!pay(p, pull ? FLAGELLUM + 10 : FLAGELLUM, FLAGELLUM, StarConfig.WHIP_MANA.get(), StarConfig.WHIP_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 hand = p.getEyePosition().subtract(0, 0.35D, 0);
        takeStars(p, n, hand);
        double r = StarConfig.WHIP_RADIUS.get();
        Vec3 look = p.getViewVector(1.0F).multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4D) look = new Vec3(0, 0, 1);
        look = look.normalize();
        float damage = Config.f(StarConfig.WHIP_DAMAGE) * brilliance(p);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r, 2.5D, r),
                e -> e != p && e.isAlive() && Combat.canHurt(p, e))) {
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
        Fx.sound(level, hand, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.4F);
        Fx.sound(level, hand, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 2.0F);
    }

    /** Alt: o chicote laça o alvo da mira e o prende por alguns segundos. */
    static final Map<UUID, Bound> BOUND = new HashMap<>();

    record Bound(UUID owner, ResourceKey<Level> dim, long until) {
    }

    static void lasso(ServerPlayer p) {
        int n = quartileCost(p);
        if (starsInReach(p) < n) {
            Messages.bar(p, ChatFormatting.GRAY, "star_need", n, starsInReach(p));
            return;
        }
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        double range = StarConfig.LASSO_RANGE.get();
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, eye.add(dir.scale(range)),
                p.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0D),
                e -> e instanceof LivingEntity le && le != p && le.isAlive() && Combat.canHurt(p, le), range * range);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
            Messages.bar(p, ChatFormatting.GRAY, "star_no_target");
            return;
        }
        if (target instanceof com.gabriel.chronobubble.dungeon.VoidKnight || target instanceof com.gabriel.chronobubble.contract.GrimoireDemon) {
            Messages.bar(p, ChatFormatting.GRAY, "star_boss");
            return;
        }
        if (!pay(p, FLAGELLUM + 20, FLAGELLUM, StarConfig.WHIP_MANA.get(), StarConfig.WHIP_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 c = target.position().add(0, target.getBbHeight() * 0.5D, 0);
        takeStars(p, n, c);
        int ticks = StarConfig.LASSO_SECONDS.get() * 20;
        BOUND.put(target.getUUID(), new Bound(p.getUUID(), level.dimension(), level.getGameTime() + ticks));
        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, ticks, 9, false, false), p);
        target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
        target.needsSync = true;
        fx(level, new Payloads.StarFx(FX_LASSO, target.getId(), p.getId(), c, c, COLORS[nextColor % COLORS.length], ticks));
        Fx.sound(level, c, SoundEvents.CHAIN_PLACE, 1.0F, 1.4F);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "star_lasso", target.getDisplayName(), StarConfig.LASSO_SECONDS.get());
    }

    /** Laçados: ficam parados (sem andar nem pular) e um anel de estrelas gira em volta deles. */
    static void lassoTick(MinecraftServer server) {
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
}
