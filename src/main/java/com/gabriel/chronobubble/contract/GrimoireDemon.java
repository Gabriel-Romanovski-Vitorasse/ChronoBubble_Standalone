package com.gabriel.chronobubble.contract;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.dungeon.BossRules;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * O Sem-Nome, o demônio do Grimório Negro. Só existe durante um {@link GrimoireDuel} e só enfrenta o jogador dele. Não
 * morre: com a vida no fim, ajoelha e oferece o contrato. Anda e salta por conta própria (sem gravidade nem colisão),
 * sempre na altura do chão da ilha. Todo golpe avisa antes ({@link DemonAttack}).
 */
public final class GrimoireDemon extends Monster {
    public static final int INTRO = 0, FIGHT = 1, CHANGE = 2, KNEEL = 3, SEAL = 4;
    public static final int INTRO_TICKS = 96, CHANGE_TICKS = 60, KNEEL_TICKS = 48, SEAL_TICKS = 90;
    public static final ResourceKey<DamageType> NAMELESS = ResourceKey.create(Registries.DAMAGE_TYPE, ChronoBubble.id("nameless"));

    private static final int REFUSE_TICKS = 600, LOAD_WAIT = 200;
    private static final double REFUSE_FAR = 6.0D, KEEP = 4.0D, ROAM = 9.0D, LAND = 11.0D;
    private static final double CLAW_REACH = 3.5D, FAN_REACH = 5.0D, SLAM_RADIUS = 4.0D, CUT_REACH = 10.0D, DASH = 8.0D, RAIN_RADIUS = 1.4D;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(GrimoireDemon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PART = SynchedEntityData.defineId(GrimoireDemon.class, EntityDataSerializers.INT);
    /** Golpe em curso (ordinal), ou -1. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(GrimoireDemon.class, EntityDataSerializers.INT);

    private GrimoireDuel duel;
    /** Centro da ilha, na altura dos pés. */
    private Vec3 center = Vec3.ZERO;
    private int stateTicks, attackTick, gap = 20, away, waited, side = 1, sideTicks;
    private float stored;
    private DemonAttack last;
    private final Map<DemonAttack, Long> ready = new EnumMap<>(DemonAttack.class);
    private Vec3 aim = new Vec3(0, 0, 1), from = Vec3.ZERO, to = Vec3.ZERO, spot = Vec3.ZERO;
    private ServerBossEvent bar;
    /** No cliente: em que tick (tickCount) o estado e o golpe atuais começaram. */
    private int stateSince, attackSince;

    public GrimoireDemon(EntityType<? extends GrimoireDemon> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 300.0D).add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(STATE, INTRO).define(PART, 1).define(ATTACK, -1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key)) stateSince = tickCount;
        if (ATTACK.equals(key)) attackSince = tickCount;
    }

    public int state() {
        return entityData.get(STATE);
    }

    public int part() {
        return entityData.get(PART);
    }

    boolean fighting() {
        return state() == FIGHT;
    }

    /** O golpe em curso, ou null. */
    public DemonAttack attack() {
        int i = entityData.get(ATTACK);
        return i < 0 || i >= DemonAttack.values().length ? null : DemonAttack.values()[i];
    }

    public float stateTime(float partial) {
        return tickCount - stateSince + partial;
    }

    public float attackTime(float partial) {
        return tickCount - attackSince + partial;
    }

    private void state(int s) {
        entityData.set(STATE, s);
        stateTicks = 0;
    }

    /** Chega no centro da ilha, de frente para o jogador. */
    void begin(GrimoireDuel duel, Vec3 center) {
        this.duel = duel;
        this.center = center;
        snapTo(center.x, center.y, center.z, 0.0F, 0.0F);
        face(0.0F);
        var max = getAttribute(Attributes.MAX_HEALTH);
        if (max != null) max.setBaseValue(ContractConfig.HEALTH.get());
        super.setHealth(getMaxHealth());
    }

    // ---------------------------------------------------------------- vida

    /** Nenhum golpe pula a troca de parte nem a hora de ajoelhar, venha por onde vier; fora da luta a vida não desce. */
    @Override
    public void setHealth(float health) {
        if (level().isClientSide() || health >= getHealth()) super.setHealth(health);
        else if (fighting()) super.setHealth(Math.min(getHealth(), ContractRules.capped(health, part(), getMaxHealth())));
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return !fighting() || !(source.getEntity() instanceof ServerPlayer p) || duel == null || p != duel.player();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (isInvulnerableTo(level, source)) return false;
        DemonAttack a = attack();
        if (a == DemonAttack.DWELLER && attackTick >= DemonAttack.GUARD_FROM && attackTick < a.hit) {
            stored = damage;                                                    // a guarda engole o golpe e devolve num corte
            duel.fx(Payloads.KnightFx.CLEAR, position(), Vec3.ZERO, 0.0F, 0.0F, 0);
            sound(SoundEvents.SHIELD_BLOCK.value(), 1.2F, 0.6F);
            begin(DemonAttack.RETURN, duel.player());
            return false;
        }
        return super.hurtServer(level, source, a != null && a.open(attackTick) ? damage * 1.25F : damage);
    }

    /** O {@code /kill} encerra a luta sem punir ninguém: ele some, e o jogador volta. */
    @Override
    public void kill(ServerLevel level) {
        discard();
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (bar != null) bar.removeAllPlayers();
        bar = null;
    }

    // ---------------------------------------------------------------- o que não funciona nele

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void travel(Vec3 input) {
        setDeltaMovement(Vec3.ZERO);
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
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    // ---------------------------------------------------------------- o contrato

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (state() != KNEEL) return InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p && duel != null && p == duel.player() && !duel.over() && stateTicks >= KNEEL_TICKS) {
            p.setData(ChronoBubble.DEVIL_CONTRACT, Boolean.TRUE);
            state(SEAL);
            sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2F, 0.5F);
            sound(SoundEvents.WITHER_SPAWN, 0.4F, 1.5F);
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- a luta

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        ServerPlayer p = duel == null ? null : duel.player();
        if (duel == null) discard();                                            // não existe fora de uma luta
        if (p == null || p.level() != level || duel.over()) return;
        showBar(p);
        // a chegada espera o jogador ver a ilha (com limite, para nunca prender ninguém)
        if (state() == INTRO && stateTicks == 0 && !p.connection.hasClientLoaded() && ++waited < LOAD_WAIT) return;
        stateTicks++;
        switch (state()) {
            case INTRO -> {
                if (stateTicks == 1) entityData.set(STATE, INTRO, true);        // o cliente conta a animação daqui
                if (stateTicks == 32) sound(SoundEvents.ENDER_DRAGON_FLAP, 1.2F, 0.6F);
                if (stateTicks == 66) laugh();
                if (stateTicks == 80) GrimoireDuel.say(p, "contract_part1");
                if (stateTicks >= INTRO_TICKS) state(FIGHT);
            }
            case CHANGE -> {
                if (stateTicks == 32) sound(SoundEvents.WITHER_SPAWN, 0.7F, 1.2F);
                if (stateTicks >= CHANGE_TICKS) state(FIGHT);
            }
            case KNEEL -> {
                turn(p.position().subtract(position()), 6.0F);
                if (stateTicks == KNEEL_TICKS) com.gabriel.chronobubble.common.Messages.bar(p, net.minecraft.ChatFormatting.DARK_RED, "contract_offer");
                away = distanceTo(p) > REFUSE_FAR ? away + 1 : 0;
                if (away >= REFUSE_TICKS) duel.end(GrimoireDuel.Outcome.REFUSED);
            }
            case SEAL -> {
                if (stateTicks >= SEAL_TICKS) duel.end(GrimoireDuel.Outcome.SEALED);
            }
            default -> fight(level, p);
        }
    }

    private void fight(ServerLevel level, ServerPlayer p) {
        if (ContractRules.partOver(getHealth(), part(), getMaxHealth())) {
            nextPart(p);
            return;
        }
        DemonAttack now = attack();
        if (now != null) {
            strike(now, ++attackTick, p);
            if (attackTick < now.total) return;
            at(new Vec3(getX(), center.y, getZ()));
            entityData.set(ATTACK, -1);
            gap = part() == 1 ? 16 : 10;
            DemonAttack combo = ContractRules.next(part(), now);
            if (combo != null) begin(combo, p);
            return;
        }
        double dist = flat(p.position().subtract(position())).length();
        stroll(p, dist);
        if (--gap > 0) return;
        DemonAttack next = ContractRules.choose(part(), dist, a -> level.getGameTime() >= ready.getOrDefault(a, 0L), last, random.nextDouble());
        if (next != null) begin(next, p);
    }

    private void nextPart(ServerPlayer p) {
        duel.fx(Payloads.KnightFx.CLEAR, position(), Vec3.ZERO, 0.0F, 1.0F, 0);
        entityData.set(ATTACK, -1);
        gap = 10;
        last = null;
        at(new Vec3(getX(), center.y, getZ()));
        if (part() == 1) {
            entityData.set(PART, 2);
            ready.put(DemonAttack.RAIN, level().getGameTime() + CHANGE_TICKS + 60);
            state(CHANGE);
            GrimoireDuel.say(p, "contract_part2");
        } else {
            duel.calm();
            state(KNEEL);
            GrimoireDuel.say(p, "contract_end");
        }
    }

    /** Entre os golpes: de lado, em volta do jogador, a uns 4 blocos. */
    private void stroll(ServerPlayer p, double dist) {
        Vec3 d = flat(p.position().subtract(position()));
        turn(d, 14.0F);
        if (d.lengthSqr() < 1.0E-4D) return;
        if (--sideTicks <= 0) {
            side = random.nextBoolean() ? 1 : -1;
            sideTicks = 30 + random.nextInt(30);
        }
        Vec3 fwd = d.normalize();
        Vec3 step = fwd.scale(Math.clamp((dist - KEEP) * 0.12D, -0.12D, 0.2D)).add(new Vec3(-fwd.z, 0, fwd.x).scale(0.11D * side));
        Vec3 next = within(position().add(step), ROAM);
        if (next.distanceToSqr(position()) < 1.0E-3D) side = -side;
        at(new Vec3(next.x, center.y, next.z));
    }

    private void begin(DemonAttack a, ServerPlayer p) {
        last = a;
        attackTick = 0;
        ready.put(a, level().getGameTime() + a.cooldown);
        Vec3 d = flat(p.position().subtract(position()));
        if (d.lengthSqr() > 1.0E-4D) aim = d.normalize();
        turn(aim, 360.0F);
        from = position();
        entityData.set(ATTACK, a.ordinal());
        switch (a) {
            case CLAW -> warn(Payloads.KnightFx.FAN, from, CLAW_REACH, 50.0F, a.hit);
            case DESTROYER -> warn(Payloads.KnightFx.FAN, from, FAN_REACH, 60.0F, a.hit);
            case SLASHER -> {
                to = within(from.add(aim.scale(DASH)), LAND);
                warn(Payloads.KnightFx.LINE, from, DASH + 0.6D, 1.0F, a.hit);
            }
            case RETURN -> warn(Payloads.KnightFx.LINE, from, CUT_REACH, 1.0F, a.hit);
            case SLAYER -> {
                spot = grounded(p);
                to = within(spot.subtract(aim.scale(1.4D)), LAND);
                warn(Payloads.KnightFx.CIRCLE, spot, SLAM_RADIUS, 0.0F, a.hit);
            }
            case DWELLER -> duel.fx(Payloads.KnightFx.GUARD, from, Vec3.ZERO, 1.6F, 0.0F, a.hit);
            case RAIN -> {
            }
        }
        sound(a == DemonAttack.CLAW ? SoundEvents.PHANTOM_BITE : SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.2F, 0.6F);
    }

    /** Um tick do golpe {@code a}. */
    private void strike(DemonAttack a, int t, ServerPlayer p) {
        switch (a) {
            case CLAW -> {
                if (t == a.hit || t == a.hit + 8) {
                    fan(p, CLAW_REACH, 50.0D, 5.0F);
                    if (t == a.hit) warn(Payloads.KnightFx.FAN, from, CLAW_REACH, 50.0F, 8);
                }
            }
            case DESTROYER -> {
                if (t == a.hit) fan(p, FAN_REACH, 60.0D, 9.0F);
            }
            case SLAYER -> {
                if (t >= 12 && t <= a.hit) {
                    double k = (t - 12) / (double) (a.hit - 12);
                    at(from.lerp(to, k).add(0, 2.4D * 4.0D * k * (1.0D - k), 0));
                }
                if (t == a.hit) {
                    sound(SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.7F);
                    if (inCircle(p, spot, SLAM_RADIUS)) hit(p, 12.0F);
                }
            }
            case SLASHER -> {
                if (t == a.hit) {
                    sound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.2F, 0.7F);
                    line(p, DASH + 0.6D, 9.0F);
                }
                if (t >= a.hit && t <= a.hit + 3) at(from.lerp(to, (t - a.hit) / 3.0D));
            }
            case RETURN -> {
                if (t == a.hit) {
                    sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.5F);
                    duel.fx(Payloads.KnightFx.BLADE | Payloads.KnightFx.RED, from.add(0, 1.2D, 0), aim.scale(1.1D), 1.1F, 0.0F, 9);
                    line(p, CUT_REACH, ContractRules.returned(stored));
                }
            }
            case DWELLER -> {
                if (t == a.hit) sound(SoundEvents.WITCH_DRINK, 1.0F, 0.5F);
            }
            case RAIN -> rain(t, a, p);
        }
    }

    /** Sobe, manda uma espada por vez para onde o jogador está e desce cansado. */
    private void rain(int t, DemonAttack a, ServerPlayer p) {
        double up = t <= 8 ? t / 8.0D : t < 80 ? 1.0D : Math.max(0.0D, (90 - t) / 10.0D);
        at(new Vec3(from.x, center.y + 3.2D * up, from.z));
        if (t < 80) turn(p.position().subtract(position()), 10.0F);
        for (int i = 0; i < 4; i++) {
            int fall = a.hit + DemonAttack.RAIN_STEP * i;
            if (t == fall - 14) {
                spot = grounded(p);
                warn(Payloads.KnightFx.CIRCLE, spot, RAIN_RADIUS, 0.0F, 14);
                duel.fx(Payloads.KnightFx.SWORD, spot, Vec3.ZERO, DemonAttack.RAIN_BACK - fall, i, 14);
            }
            if (t == fall) {
                level().playSound(null, spot.x, spot.y, spot.z, SoundEvents.TRIDENT_HIT_GROUND, getSoundSource(), 1.4F, 0.6F);
                if (inCircle(p, spot, RAIN_RADIUS)) hit(p, 7.0F);
            }
        }
    }

    private void fan(ServerPlayer p, double range, double half, float damage) {
        sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.6F);
        Vec3 d = p.position().subtract(position());
        if (Math.abs(d.y) < 3.0D && BossRules.inFan(d.x, d.z, aim.x, aim.z, range, half)) hit(p, damage);
    }

    private void line(ServerPlayer p, double range, float damage) {
        Vec3 d = p.position().subtract(from);
        if (Math.abs(d.y) < 3.0D && BossRules.inLine(d.x, d.z, aim.x, aim.z, range, 1.0D)) hit(p, damage);
    }

    private static boolean inCircle(ServerPlayer p, Vec3 at, double radius) {
        return Math.abs(p.getY() - at.y) < 3.0D && flat(p.position().subtract(at)).length() <= radius;
    }

    /** Cada golpe conta, mesmo logo depois de outro. */
    private void hit(ServerPlayer p, float damage) {
        hurt(p, damage * Config.f(ContractConfig.DAMAGE));
    }

    /** O mesmo, sem o multiplicador da config (a queda da ilha). */
    void hurt(ServerPlayer p, float damage) {
        p.damageCooldownTime = 0;
        p.hurtServer(p.level(), new DamageSource(registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(NAMELESS), this), damage);
    }

    // ---------------------------------------------------------------- apoio

    private void warn(int kind, Vec3 at, double radius, float width, int ticks) {
        duel.fx(kind | Payloads.KnightFx.RED, at, aim, (float) radius, width, ticks);
    }

    private void at(Vec3 v) {
        setPos(v.x, v.y, v.z);
    }

    /** O mesmo ponto, trazido para dentro do raio {@code r} da ilha. */
    private Vec3 within(Vec3 at, double r) {
        Vec3 d = flat(at.subtract(center));
        double n = d.length();
        return n <= r ? at : new Vec3(center.x + d.x * r / n, at.y, center.z + d.z * r / n);
    }

    private Vec3 grounded(ServerPlayer p) {
        return new Vec3(p.getX(), center.y, p.getZ());
    }

    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0.0D, v.z);
    }

    private void face(float yaw) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void turn(Vec3 to, float max) {
        if (flat(to).lengthSqr() < 1.0E-4D) return;
        float want = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        face(getYRot() + Math.clamp(Mth.wrapDegrees(want - getYRot()), -max, max));
    }

    private void laugh() {
        sound(SoundEvents.WITCH_CELEBRATE, 1.2F, 0.5F);
    }

    private void sound(SoundEvent s, float volume, float pitch) {
        level().playSound(null, getX(), getY() + 1.5D, getZ(), s, getSoundSource(), volume, pitch);
    }

    private void showBar(ServerPlayer p) {
        if (bar == null) bar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
        if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
    }
}
