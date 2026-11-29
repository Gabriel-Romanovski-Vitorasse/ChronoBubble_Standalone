package com.gabriel.chronobubble;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Esfera de Chrono Stasis arremessada (Shift + tecla de Chrono Stasis): voa reto e congela quem acertar. */
public class StasisOrb extends ThrowableProjectile {
    private static final int MAX_LIFE_TICKS = 60;

    public StasisOrb(EntityType<? extends StasisOrb> type, Level level) {
        super(type, level);
    }

    public StasisOrb(Level level, LivingEntity owner) {
        super(ChronoBubble.STASIS_ORB.get(), owner.getX(), owner.getEyeY() - 0.1D, owner.getZ(), level);
        setOwner(owner);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0D;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > MAX_LIFE_TICKS) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level().isClientSide()) return;
        Entity e = hit.getEntity();
        if (!(e instanceof LivingEntity target) || e == getOwner()) return;
        if (!target.hasEffect(ChronoBubble.STASIS)) {
            target.addEffect(new MobEffectInstance(ChronoBubble.STASIS, ServerEvents.stasisTicks()), getOwner());
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide()) discard();
    }
}
