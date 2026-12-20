package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Combat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A mira da Magia Espacial: a criatura ou o ponto para onde o mago olha (paredes param a mira). */
final class SpatialAim {
    private SpatialAim() {
    }

    /** Até onde a mira vai antes de bater num bloco. */
    static double reach(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getViewVector(1.0F).scale(range));
        BlockHitResult hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? range : hit.getLocation().distanceTo(eye);
    }

    /** A criatura na mira (que o mago pode ferir), até {@code range} e antes de qualquer parede; null se não há. */
    static LivingEntity entity(ServerPlayer p, double range) {
        double reach = reach(p, range);
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        var hit = ProjectileUtil.getEntityHitResult(p, eye, eye.add(dir.scale(reach)), p.getBoundingBox().expandTowards(dir.scale(reach)).inflate(1.0D),
                e -> e instanceof LivingEntity le && le != p && le.isAlive() && Combat.canHurt(p, le), reach * reach);
        return hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
    }

    /** O ponto da mira: o bloco atingido (o próprio bloco), senão o fim do alcance. */
    static Vec3 point(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getViewVector(1.0F).scale(range));
        BlockHitResult hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? end : Vec3.atCenterOf(hit.getBlockPos());
    }
}
