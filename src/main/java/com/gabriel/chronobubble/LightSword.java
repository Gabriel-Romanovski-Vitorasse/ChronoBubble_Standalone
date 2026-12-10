package com.gabriel.chronobubble;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Espada de luz (Espadas do Julgamento): voa reto, sem gravidade, e fere o primeiro que acertar. É um projétil de
 * verdade (e não só partículas), então a Zona do Tempo consegue segurá-la como uma flecha.
 */
public class LightSword extends ThrowableItemProjectile {
    private static final int MAX_LIFE_TICKS = 80;
    /** Tamanho do desenho (1 = espada normal; as da chuva s\u00e3o maiores). Vai para o cliente. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Float> SCALE = net.minecraft.network.syncher.SynchedEntityData
            .defineId(LightSword.class, net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
    /** Estilo do desenho: 0 = espada, 1 = lan\u00e7a de luz (Flecha de Luz). Vai para o cliente. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> STYLE = net.minecraft.network.syncher.SynchedEntityData
            .defineId(LightSword.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    /** Dano ao acertar (definido por quem lança). */
    float damage = 5.0F;
    /** Lan\u00e7a: quantos ticks ainda fica parada no ar antes de disparar, e para onde vai. */
    private int hover;
    private net.minecraft.world.phys.Vec3 aim;
    /** Lan\u00e7a segurada (tecla da Flecha de Luz apertada): fica parada, seguindo o mago, at\u00e9 ele soltar. */
    private boolean held;
    /** Tick em que foi disparada (a vida conta a partir da\u00ed). */
    private int launchedAt;

    public LightSword(EntityType<? extends LightSword> type, Level level) {
        super(type, level);
    }

    public LightSword(Level level, LivingEntity owner, double x, double y, double z, float damage) {
        super(ChronoBubble.LIGHT_SWORD_ENTITY.get(), x, y, z, level, new net.minecraft.world.item.ItemStack(ChronoBubble.LIGHT_SWORD.get()));
        setOwner(owner);
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SCALE, 1.0F);
        builder.define(STYLE, 0);
    }

    public float scale() {
        return entityData.get(SCALE);
    }

    public void setScale(float scale) {
        entityData.set(SCALE, scale);
    }

    public boolean spear() {
        return entityData.get(STYLE) == 1;
    }

    /** Vira lan\u00e7a segurada: n\u00e3o se mexe nem some at\u00e9 {@link #launch}. */
    public void hold() {
        hold(true);
    }

    /** Segurada no ar (lan\u00e7a ou espada), parada at\u00e9 {@link #launch}; quem segura a move com {@link #aimFrom}. */
    public void hold(boolean spear) {
        entityData.set(STYLE, spear ? 1 : 0);
        held = true;
    }

    /** Lan\u00e7a segurada: muda de lugar e aponta para {@code to}. */
    public void aimFrom(net.minecraft.world.phys.Vec3 at, net.minecraft.world.phys.Vec3 to) {
        setPos(at.x, at.y, at.z);
        setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        net.minecraft.world.phys.Vec3 d = to.subtract(at);
        setYRot((float) (net.minecraft.util.Mth.atan2(d.x, d.z) * net.minecraft.util.Mth.RAD_TO_DEG));
        setXRot((float) (net.minecraft.util.Mth.atan2(d.y, d.horizontalDistance()) * net.minecraft.util.Mth.RAD_TO_DEG));
    }

    /** Solta a lan\u00e7a segurada em dire\u00e7\u00e3o a {@code to}. */
    public void launch(net.minecraft.world.phys.Vec3 to, float speed, float damage) {
        held = false;
        hover = 0;
        launchedAt = tickCount;
        this.damage = damage;
        net.minecraft.world.phys.Vec3 d = to.subtract(position());
        shoot(d.x, d.y, d.z, speed, 0.0F);
    }

    /** Vira lan\u00e7a de luz: fica {@code hoverTicks} parada no ar, j\u00e1 apontando para {@code to}, e ent\u00e3o dispara. */
    public void makeSpear(net.minecraft.world.phys.Vec3 to, int hoverTicks) {
        entityData.set(STYLE, 1);
        this.aim = to;
        this.hover = hoverTicks;
        net.minecraft.world.phys.Vec3 d = to.subtract(position());
        setYRot((float) (net.minecraft.util.Mth.atan2(d.x, d.z) * net.minecraft.util.Mth.RAD_TO_DEG));
        setXRot((float) (net.minecraft.util.Mth.atan2(d.y, d.horizontalDistance()) * net.minecraft.util.Mth.RAD_TO_DEG));
        yRotO = getYRot();
        xRotO = getXRot();
    }

    @Override
    protected Item getDefaultItem() {
        return ChronoBubble.LIGHT_SWORD.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0D;
    }

    @Override
    public void tick() {
        // parada (presa na Zona do Tempo), a espada n\u00e3o deve virar para o norte: guarda para onde apontava
        float yRot = getYRot(), xRot = getXRot();
        if (held && !level().isClientSide()) setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (hover > 0 && !level().isClientSide()) {                         // lan\u00e7a esperando: parada, depois dispara
            setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            if (--hover == 0 && aim != null) {
                net.minecraft.world.phys.Vec3 d = aim.subtract(position());
                shoot(d.x, d.y, d.z, 2.2F, 0.0F);
                if (level() instanceof ServerLevel sl) {
                    sl.playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                            net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.8F);
                }
            }
        }
        super.tick();
        if (getDeltaMovement().lengthSqr() < 1.0E-6D) {
            setYRot(yRot);
            setXRot(xRot);
            yRotO = yRot;
            xRotO = xRot;
        }
        if (level() instanceof ServerLevel level) {
            if (held ? tickCount > 20 * 20 : tickCount - launchedAt > MAX_LIFE_TICKS) discard();   // segurada: no m\u00e1ximo 20 s
            else if (tickCount % 2 == 0) level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 1, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        if (e == getOwner()) return false;                                   // as lan\u00e7as nascem atr\u00e1s do mago e passam por ele
        if (!super.canHitEntity(e)) return false;
        if (getOwner() instanceof ServerPlayer p) {
            if (e instanceof Player victim && !p.canHarmPlayer(victim)) return false;
            if (e instanceof net.minecraft.world.entity.OwnableEntity pet && p.equals(pet.getOwner())) return false;
        }
        return true;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(level() instanceof ServerLevel level) || !(hit.getEntity() instanceof LivingEntity target) || target == getOwner()) return;
        Entity owner = getOwner();
        LightStored.lightDamage(target, damageSources().indirectMagic(this, owner == null ? this : owner), damage,
                owner instanceof ServerPlayer p ? p : null);
        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 10, 0.2D, 0.3D, 0.2D, 0.1D);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.WAX_OFF, getX(), getY(), getZ(), 6, 0.2D, 0.2D, 0.2D, 0.0D);
            discard();
        }
    }
}
