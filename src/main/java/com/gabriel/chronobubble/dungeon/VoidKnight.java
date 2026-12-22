package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.MagicCut;
import com.gabriel.chronobubble.Payloads;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * O Cavaleiro do Vazio. Não é salvo no mundo: quem o põe no trono, começa e termina a luta é a {@link KnightArena}. Fora
 * de uma masmorra (ovo do criativo) ele luta em volta de onde nasceu. Todo golpe avisa antes ({@link KnightAttack}); o
 * cliente desenha a pose a partir do golpe, que é sincronizado, e os avisos no chão chegam em {@link Payloads.KnightFx}.
 */
public final class VoidKnight extends Monster {
    public static final int SLEEP = 0, WAKE = 1, FIGHT = 2, CHANGE = 3;
    public static final int WAKE_TICKS = 80, CHANGE_TICKS = 40, DEATH_TICKS = 50, VANISH = 8;
    private static final int WAVE_TICKS = 18, STUCK_FROM = 22, OUT_OF_REACH = 100;
    private static final double WAVE_REACH = 9.0D, LUNGE_REACH = 10.0D;
    public static final ResourceKey<DamageType> VOID = ResourceKey.create(Registries.DAMAGE_TYPE, ChronoBubble.id("void_knight"));

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(VoidKnight.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(VoidKnight.class, EntityDataSerializers.INT);
    /** Golpe em curso (ordinal), ou -1. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(VoidKnight.class, EntityDataSerializers.INT);
    /** Quando o estado e o golpe atuais começaram (tempo do mundo), para quem chega no meio. */
    private static final EntityDataAccessor<Integer> STATE_AT = SynchedEntityData.defineId(VoidKnight.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACK_AT = SynchedEntityData.defineId(VoidKnight.class, EntityDataSerializers.INT);

    /** Uma lâmina do Vazio voando. */
    private static final class Blade {
        Vec3 at;
        final Vec3 step;
        int left;

        Blade(Vec3 at, Vec3 step, int left) {
            this.at = at;
            this.step = step;
            this.left = left;
        }
    }

    private KnightArena arena;
    /** Centro (no chão) e raio do lugar da luta: ele nunca sai daqui. */
    private Vec3 center;
    private double radius = 16.0D;

    private int stateTicks, attackTick, gap = 20, unreached;
    /** Com muitos jogadores a vida passa do limite do jogo: o resto vira resistência. */
    private double toughness = 1.0D;
    private boolean forced, dashed, spokeCut;
    private KnightAttack last;
    private final Map<KnightAttack, Long> ready = new EnumMap<>(KnightAttack.class);
    private Vec3 aim = new Vec3(0, 0, 1), spot = Vec3.ZERO;
    private final List<Vec3> circles = new ArrayList<>();
    private final List<Blade> blades = new ArrayList<>();
    private final Set<UUID> struck = new HashSet<>();
    private ServerBossEvent bar;
    /** No cliente: em que tick (tickCount) o estado e o golpe atuais começaram. */
    private int stateSince, attackSince;

    public VoidKnight(EntityType<? extends VoidKnight> type, Level level) {
        super(type, level);
        xpReward = 50;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400.0D).add(Attributes.ARMOR, 10.0D)
                .add(Attributes.ATTACK_DAMAGE, 10.0D).add(Attributes.MOVEMENT_SPEED, 0.29D).add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D).add(Attributes.STEP_HEIGHT, 1.1D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(STATE, SLEEP).define(PHASE, 1).define(ATTACK, -1).define(STATE_AT, 0).define(ATTACK_AT, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE_AT.equals(key)) stateSince = tickCount - BossRules.elapsed((int) level().getGameTime(), entityData.get(STATE_AT));
        if (ATTACK_AT.equals(key)) attackSince = tickCount - BossRules.elapsed((int) level().getGameTime(), entityData.get(ATTACK_AT));
    }

    public int state() {
        return entityData.get(STATE);
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    /** O golpe em curso, ou null. */
    public KnightAttack attack() {
        int i = entityData.get(ATTACK);
        return i < 0 || i >= KnightAttack.values().length ? null : KnightAttack.values()[i];
    }

    public float stateTime(float partial) {
        return tickCount - stateSince + partial;
    }

    public float attackTime(float partial) {
        return tickCount - attackSince + partial;
    }

    private void state(int s) {
        entityData.set(STATE, s);
        entityData.set(STATE_AT, (int) level().getGameTime(), true);
        stateTicks = 0;
    }

    // ---------------------------------------------------------------- chamados pela arena

    /** Dorme no trono: sem peso, sem colisão e invulnerável. */
    void sleep(KnightArena arena, Vec3 throne, float yaw, Vec3 center, double radius) {
        this.arena = arena;
        this.center = center;
        this.radius = radius;
        snapTo(throne.x, throne.y, throne.z, yaw, 0.0F);
        face(yaw);
        noPhysics = true;
        setNoGravity(true);
        state(SLEEP);
    }

    void wake() {
        state(WAKE);
        say("wake");
        sound(SoundEvents.WARDEN_EMERGE, 1.2F, 0.7F);
    }

    /** Levanta-se do trono ({@code from}) até o chão da arena ({@code to}), nos ticks finais do despertar. */
    void standUp(int tick, Vec3 from, Vec3 to) {
        double k = Math.clamp((tick - 40) / (double) (WAKE_TICKS - 40), 0.0D, 1.0D);
        Vec3 at = from.lerp(to, k * k * (3 - 2 * k));
        setPos(at.x, at.y, at.z);
    }

    void fight(int fighters) {
        noPhysics = false;
        setNoGravity(false);
        var max = getAttribute(Attributes.MAX_HEALTH);
        double wanted = BossRules.health(BossConfig.HEALTH.get(), BossConfig.HEALTH_PER_PLAYER.get(), fighters);
        if (max != null) max.setBaseValue(wanted);
        toughness = BossRules.toughness(wanted, getMaxHealth());
        entityData.set(PHASE, 1);
        super.setHealth(getMaxHealth());
        state(FIGHT);
        say("phase1");
    }

    // ---------------------------------------------------------------- vida

    /** Nenhum golpe pula o fim de uma fase, venha por onde vier; fora da luta a vida não desce. */
    @Override
    public void setHealth(float health) {
        if (level().isClientSide() || forced || health >= getHealth()) super.setHealth(health);
        else if (state() == FIGHT) super.setHealth(Math.min(getHealth(), BossRules.capped(BossRules.soften(getHealth(), health, toughness), phase(), getMaxHealth())));
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(level, source);
        // de fora do lugar da luta (da porta para lá) nada o atinge: ele também não alcança ninguém lá
        if (source.getEntity() instanceof ServerPlayer p && !holds(p)) return true;
        return state() != FIGHT || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        forced = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);            // /kill e o vazio do mundo valem sempre
        try {
            boolean stuck = attack() == KnightAttack.SLAM && attackTick >= STUCK_FROM;
            return super.hurtServer(level, source, stuck ? damage * 1.25F : damage);
        } finally {
            forced = false;
        }
    }

    @Override
    public void die(DamageSource source) {
        if (dead || isRemoved()) return;
        super.die(source);
        if (!dead || !(level() instanceof ServerLevel)) return;                 // um evento cancelou a morte
        say("defeat");
        hideBar();
        blades.clear();
        entityData.set(ATTACK, -1);
        clearFx(true);
        if (arena != null && (state() == FIGHT || state() == CHANGE)) arena.victory();      // /kill nele dormindo não é vitória
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (!(level() instanceof ServerLevel level)) return;
        if (deathTime % 3 == 0) level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.8D, getZ(), 10, 0.6D, 1.2D, 0.6D, 0.05D);
        if (deathTime >= DEATH_TICKS && !isRemoved()) {
            sound(SoundEvents.WITHER_DEATH, 0.8F, 0.6F);
            remove(RemovalReason.KILLED);
        }
    }

    /** Vale para todo jeito de sair do mundo, inclusive o chunk que descarrega. */
    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (reason.shouldDestroy()) clearFx(true);
        hideBar();
    }

    /** Quem deixa de vê-lo (morreu, viajou) perde a barra na hora, mesmo que ele pare de ser processado. */
    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (bar != null) bar.removePlayer(player);
    }

    // ---------------------------------------------------------------- o que não funciona nele

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        for (var magic : List.of(ChronoBubble.STASIS, ChronoBubble.FROG_FORM, ChronoBubble.GIANT, ChronoBubble.TINY, ChronoBubble.SHRUNK, ChronoBubble.DISGUISE))
            if (effect.is(magic)) return false;
        return super.canBeAffected(effect);
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void checkDespawn() {
        if (arena == null && level().getDifficulty() == Difficulty.PEACEFUL) discard();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WARDEN_DEATH;
    }

    // ---------------------------------------------------------------- a luta

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        stateTicks++;
        if (center == null) {                                                   // ovo do criativo: luta onde nasceu
            center = position();
            fight(1);
        }
        if (state() == SLEEP || state() == WAKE) return;
        stayInside();
        List<ServerPlayer> foes = foes(level);
        showBar(level);
        blades(level, foes);
        if (state() == CHANGE) {
            getNavigation().stop();
            if (stateTicks >= CHANGE_TICKS) state(FIGHT);
            return;
        }
        if (BossRules.phaseOver(getHealth(), phase(), getMaxHealth())) {
            nextPhase(level);
            return;
        }
        if (phase() == 3 && level.getGameTime() % 40 == 0) fx(Payloads.KnightFx.CRACK, center.add(0, 14.5D, 0), Vec3.ZERO, 2.6F, 0.0F, 50);
        KnightAttack now = attack();
        if (now != null) {
            getNavigation().stop();
            strike(level, now, ++attackTick, foes);
            if (attackTick >= now.total(phase())) {
                entityData.set(ATTACK, -1);
                gap = phase() < 3 ? 16 + random.nextInt(12) : 12 + random.nextInt(9);
            }
            return;
        }
        ServerPlayer target = nearest(foes);
        if (target == null) {
            getNavigation().stop();
            unreached = 0;
            return;
        }
        double dist = distanceTo(target);
        turn(target.position().subtract(position()), 14.0F);
        if (tickCount % 8 == 0) {
            if (dist > 2.6D) getNavigation().moveTo(target, 1.0D);
            else getNavigation().stop();
        }
        unreached = dist > 5.0D ? unreached + 1 : 0;
        if (--gap > 0) return;
        KnightAttack next = unreached >= OUT_OF_REACH ? KnightAttack.BLADES
                : BossRules.choose(phase(), dist, a -> level.getGameTime() >= ready.getOrDefault(a, 0L), last, random.nextDouble());
        if (next != null) begin(level, next, target, foes);
    }

    private void nextPhase(ServerLevel level) {
        clearFx(false);
        entityData.set(PHASE, phase() + 1);
        entityData.set(ATTACK, -1);
        gap = 10;
        last = null;
        state(CHANGE);
        say(phase() == 2 ? "phase2" : "phase3");
        sound(SoundEvents.WITHER_SPAWN, 0.7F, phase() == 2 ? 1.3F : 0.9F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.8D, getZ(), 40, 0.7D, 1.2D, 0.7D, 0.2D);
    }

    private void begin(ServerLevel level, KnightAttack a, ServerPlayer target, List<ServerPlayer> foes) {
        last = a;
        attackTick = 0;
        if (a == KnightAttack.BLADES) unreached = 0;
        ready.put(a, level.getGameTime() + a.cooldown);
        struck.clear();
        dashed = false;
        entityData.set(ATTACK, a.ordinal());
        entityData.set(ATTACK_AT, (int) level.getGameTime(), true);
        Vec3 to = flat(target.position().subtract(position()));
        if (to.lengthSqr() > 1.0E-4D) aim = to.normalize();
        turn(aim, 360.0F);
        switch (a) {
            case SLASH -> fx(Payloads.KnightFx.FAN, position(), aim, 5.0F, 65.0F, a.hit);
            case LUNGE -> fx(Payloads.KnightFx.LINE, position(), aim, (float) LUNGE_REACH, 1.3F, a.hit);
            case SLAM -> fx(Payloads.KnightFx.CIRCLE, position(), Vec3.ZERO, 2.0F, 0.0F, a.hit);
            case STEP -> spot = target.position();
            case RIFT -> {
                spot = grounded(target.position());
                fx(Payloads.KnightFx.RIFT, spot, Vec3.ZERO, 7.0F, 4.0F, a.hit);
            }
            case MAGIC_CUT -> fx(Payloads.KnightFx.CUT, center, Vec3.ZERO, (float) radius, 0.0F, a.hit);
            case RAIN -> {
                circles.clear();
                for (ServerPlayer p : foes) if (circles.size() < 3) circles.add(grounded(p.position()));
                while (circles.size() < 6) {
                    double ang = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * (radius - 2.0D);
                    circles.add(center.add(Math.cos(ang) * r, 0, Math.sin(ang) * r));
                }
                for (Vec3 c : circles) fx(Payloads.KnightFx.RAIN, c, Vec3.ZERO, 1.8F, 0.0F, a.hit);
            }
            case BLADES -> {
            }
        }
        sound(a.phase == 1 ? SoundEvents.ARMOR_EQUIP_NETHERITE.value() : SoundEvents.EVOKER_PREPARE_ATTACK, 1.4F, 0.6F);
    }

    /** Um tick do golpe {@code a}. */
    private void strike(ServerLevel level, KnightAttack a, int t, List<ServerPlayer> foes) {
        switch (a) {
            case SLASH -> {
                if (t == a.hit) fan(level, foes, 5.0D, 65.0D);
            }
            case LUNGE -> {
                if (t > a.hit && t <= a.hit + 8) dash(level, foes);
            }
            case SLAM -> {
                if (t == a.hit) {
                    sound(SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.6F);
                    fx(Payloads.KnightFx.WAVE, position(), Vec3.ZERO, (float) WAVE_REACH, 0.0F, WAVE_TICKS);
                }
                if (t > a.hit && t <= a.hit + WAVE_TICKS) {
                    for (ServerPlayer p : foes) {
                        double d = flat(p.position().subtract(position())).length();
                        if (p.onGround() && Math.abs(p.getY() - getY()) < 3.5D && BossRules.waveHits(d, t - a.hit, WAVE_TICKS, WAVE_REACH))
                            hit(level, p, 8.0F, magic());
                    }
                }
            }
            case STEP -> step(level, t, foes);
            case BLADES -> {
                ServerPlayer target = nearest(foes);
                if (t < a.hit && target != null) turn(target.position().subtract(position()), 20.0F);
                if (t == a.hit && target != null) throwBlades(level, target);
            }
            case RIFT -> {
                if (t == a.hit) {                                               // a puxada é no cliente (ClientKnightFx)
                    for (ServerPlayer p : foes) if (p.position().distanceTo(spot) <= 4.0D) hit(level, p, 12.0F, magic());
                    level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WARDEN_SONIC_BOOM, getSoundSource(), 1.0F, 0.8F);
                }
            }
            case MAGIC_CUT -> {
                if (t == a.hit) {
                    MagicCut.cast(level, center, radius + 1.0D, foes, (int) Math.round(BossConfig.MAGIC_CUT_SECONDS.get() * 20.0D));
                    if (!spokeCut) say("magic_cut");
                    spokeCut = true;
                    sound(SoundEvents.GLASS_BREAK, 1.6F, 0.5F);
                }
            }
            case RAIN -> {
                if (t == a.hit) {
                    for (ServerPlayer p : foes) {
                        for (Vec3 c : circles) {
                            if (flat(p.position().subtract(c)).length() > 1.8D) continue;
                            hit(level, p, 8.0F, magic());
                            break;
                        }
                    }
                    for (Vec3 c : circles) level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_BREAK, getSoundSource(), 1.2F, 0.5F);
                }
            }
        }
    }

    private void fan(ServerLevel level, List<ServerPlayer> foes, double range, double half) {
        sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
        for (ServerPlayer p : foes) {
            Vec3 d = p.position().subtract(position());
            if (Math.abs(d.y) < 4.0D && BossRules.inFan(d.x, d.z, aim.x, aim.z, range, half)) hit(level, p, 10.0F, damageSources().mobAttack(this));
        }
    }

    private void dash(ServerLevel level, List<ServerPlayer> foes) {
        if (!dashed) sound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.2F, 0.6F);
        dashed = true;
        Vec3 from = position();
        move(MoverType.SELF, aim.scale(LUNGE_REACH / 8.0D));
        needsSync = true;
        for (ServerPlayer p : foes) {
            Vec3 d = p.position().subtract(from);
            if (!struck.contains(p.getUUID()) && Math.abs(d.y) < 3.5D && BossRules.inLine(d.x, d.z, aim.x, aim.z, position().distanceTo(from) + 1.8D, 1.6D)) {
                struck.add(p.getUUID());
                hit(level, p, 12.0F, damageSources().mobAttack(this));
            }
        }
    }

    /** Passo do Vazio: some, reaparece atrás do alvo e corta. */
    private void step(ServerLevel level, int t, List<ServerPlayer> foes) {
        if (t == 2) sound(SoundEvents.ENDERMAN_TELEPORT, 1.2F, 0.5F);
        if (t == VANISH) {
            ServerPlayer target = nearest(foes);
            if (target != null) {
                Vec3 look = flat(target.getLookAngle());
                if (look.lengthSqr() < 1.0E-4D) look = aim;
                look = look.normalize();
                for (int i = 0; i < 8; i++) {                                   // atrás; se não couber, em volta
                    double turn = Math.toRadians(45.0D * (i % 2 == 0 ? i / 2 : -(i + 1) / 2));
                    Vec3 at = grounded(target.position().add(look.scale(-2.6D).yRot((float) turn)));
                    if (flat(at.subtract(center)).length() > radius - 1.5D || !level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at))) continue;
                    teleportTo(at.x, at.y, at.z);
                    break;
                }
                Vec3 to = flat(target.position().subtract(position()));
                if (to.lengthSqr() > 1.0E-4D) aim = to.normalize();
                turn(aim, 360.0F);
            }
            fx(Payloads.KnightFx.FAN, position(), aim, 4.2F, 60.0F, KnightAttack.STEP.hit - VANISH);
        }
        if (t == KnightAttack.STEP.hit) fan(level, foes, 4.2D, 60.0D);
    }

    private void throwBlades(ServerLevel level, ServerPlayer target) {
        Vec3 from = position().add(0, 1.6D, 0);
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.5D, 0).subtract(from).normalize();
        for (int i = -1; i <= 1; i++) {
            Vec3 step = to.yRot((float) Math.toRadians(28.0D * i)).scale(0.9D);
            HitResult wall = level.clip(new ClipContext(from, from.add(step.scale(36.0D)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            int life = Math.max(1, (int) Math.ceil(wall.getLocation().distanceTo(from) / 0.9D));
            blades.add(new Blade(from, step, life));
            fx(Payloads.KnightFx.BLADE, from, step, 1.4F, 0.0F, life);
        }
        sound(SoundEvents.WITHER_SHOOT, 1.0F, 0.7F);
    }

    private void blades(ServerLevel level, List<ServerPlayer> foes) {
        for (Iterator<Blade> it = blades.iterator(); it.hasNext(); ) {
            Blade b = it.next();
            Vec3 next = b.at.add(b.step);
            for (ServerPlayer p : foes) {
                AABB box = p.getBoundingBox().inflate(0.7D, 0.3D, 0.7D);
                if (!box.contains(b.at) && box.clip(b.at, next).isEmpty()) continue;
                hit(level, p, 7.0F, magic());
                b.left = 0;
                break;
            }
            b.at = next;
            if (--b.left <= 0) it.remove();
        }
    }

    // ---------------------------------------------------------------- apoio

    private DamageSource magic() {
        return new DamageSource(registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(VOID), this);
    }

    private void hit(ServerLevel level, ServerPlayer p, float damage, DamageSource source) {
        p.hurtServer(level, source, damage * Config.f(BossConfig.DAMAGE));
    }

    /** Quem ele pode atacar: jogadores vivos dentro do lugar da luta, fora do criativo. */
    private List<ServerPlayer> foes(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator() && holds(p)) out.add(p);
        }
        return out;
    }

    /** {@code e} está no lugar da luta? (na arena de uma masmorra, a sala inteira, com a passagem) */
    private boolean holds(Entity e) {
        if (arena != null) return arena.holds(e);
        return center == null || Math.abs(e.getY() - center.y) < 20.0D && flat(e.position().subtract(center)).length() <= radius + 1.0D;
    }

    private ServerPlayer nearest(List<ServerPlayer> foes) {
        ServerPlayer best = null;
        for (ServerPlayer p : foes) if (best == null || distanceToSqr(p) < distanceToSqr(best)) best = p;
        return best;
    }

    private void stayInside() {
        Vec3 d = position().subtract(center);
        if (flat(d).length() <= radius + 0.5D && d.y > -2.5D && d.y < 12.0D) return;
        teleportTo(center.x, center.y, center.z);
        setDeltaMovement(Vec3.ZERO);
    }

    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0.0D, v.z);
    }

    /** O mesmo ponto, no chão do lugar da luta. */
    private Vec3 grounded(Vec3 at) {
        return new Vec3(at.x, center.y, at.z);
    }

    private void face(float yaw) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void turn(Vec3 to, float max) {
        if (flat(to).lengthSqr() < 1.0E-4D) return;
        float want = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float diff = net.minecraft.util.Mth.wrapDegrees(want - getYRot());
        face(getYRot() + Math.clamp(diff, -max, max));
    }

    private void sound(SoundEvent s, float volume, float pitch) {
        level().playSound(null, getX(), getY() + 1.8D, getZ(), s, getSoundSource(), volume, pitch);
    }

    /** Uma fala dele ({@code boss.chrono_bubble.<key>}) no chat de quem está perto. */
    private void say(String key) {
        if (!(level() instanceof ServerLevel level)) return;
        Component line = Component.translatable("boss.chrono_bubble.line", getDisplayName(),
                Component.translatable("boss.chrono_bubble." + key).withStyle(ChatFormatting.ITALIC)).withStyle(ChatFormatting.LIGHT_PURPLE);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(this) < 40.0D * 40.0D) p.sendSystemMessage(line);
    }

    private void fx(int kind, Vec3 at, Vec3 dir, float radius, float width, int ticks) {
        if (level() instanceof ServerLevel level) {
            PacketDistributor.sendToPlayersNear(level, null, getX(), getY(), getZ(), 64.0D, new Payloads.KnightFx(kind, at, dir, radius, width, ticks));
        }
    }

    /** Apaga os avisos do golpe que não vai mais acontecer ({@code all}: também as lâminas e a fenda da cúpula). */
    private void clearFx(boolean all) {
        fx(Payloads.KnightFx.CLEAR, position(), Vec3.ZERO, 0.0F, all ? 1.0F : 0.0F, 0);
    }

    private void showBar(ServerLevel level) {
        if (bar == null) bar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        bar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
        for (ServerPlayer p : level.players()) if (near(p)) bar.addPlayer(p);
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (p.level() != level || !near(p)) bar.removePlayer(p);
    }

    private boolean near(ServerPlayer p) {
        return p.distanceToSqr(center) <= 30.0D * 30.0D;
    }

    private void hideBar() {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
    }
}
