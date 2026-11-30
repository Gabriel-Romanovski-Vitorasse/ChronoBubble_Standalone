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
    /** Dano ao acertar (definido por quem lança). */
    float damage = 5.0F;

    public LightSword(EntityType<? extends LightSword> type, Level level) {
        super(type, level);
    }

    public LightSword(Level level, LivingEntity owner, double x, double y, double z, float damage) {
        super(ChronoBubble.LIGHT_SWORD_ENTITY.get(), x, y, z, level, new net.minecraft.world.item.ItemStack(ChronoBubble.LIGHT_SWORD.get()));
        setOwner(owner);
        this.damage = damage;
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
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (tickCount > MAX_LIFE_TICKS) discard();
            else if (tickCount % 2 == 0) level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 1, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }

    @Override
    protected boolean canHitEntity(Entity e) {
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
        LightMagic.lightDamage(target, damageSources().indirectMagic(this, owner == null ? this : owner), damage,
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
