package com.gabriel.chronobubble;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Forma de Sapo (Feitiço do Sapo em jogadores): encolhe, deixa mais lento e faz pular mais alto. Enquanto durar, o
 * jogador é desenhado como um sapo e não ataca, não quebra blocos, não usa itens nem lança magias
 * ({@link TransmutationMagic}). Leite tira.
 */
public class FrogFormEffect extends MobEffect {
    public FrogFormEffect() {
        super(MobEffectCategory.HARMFUL, 0x6DBA4A);
        addAttributeModifier(Attributes.SCALE, ChronoBubble.id("frog_scale"), -0.7D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, ChronoBubble.id("frog_speed"), -0.2D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.JUMP_STRENGTH, ChronoBubble.id("frog_jump"), 0.6D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
