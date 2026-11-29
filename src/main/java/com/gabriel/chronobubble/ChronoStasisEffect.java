package com.gabriel.chronobubble;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Chrono Stasis: o tempo do alvo para. Sem andar, sem pular, sem cair; mobs ficam sem IA enquanto durar
 * ({@link ServerEvents}). A bolha e os anéis são desenhados no cliente.
 */
public class ChronoStasisEffect extends MobEffect {
    public ChronoStasisEffect() {
        super(MobEffectCategory.HARMFUL, 0x7FB8FF);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, ChronoBubble.id("stasis_speed"), -1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.JUMP_STRENGTH, ChronoBubble.id("stasis_jump"), -1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.FLYING_SPEED, ChronoBubble.id("stasis_fly"), -1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        mob.setDeltaMovement(Vec3.ZERO);                     // parado no ar, inclusive sem cair
        mob.fallDistance = 0.0F;
        mob.needsSync = true;
        return true;
    }
}
