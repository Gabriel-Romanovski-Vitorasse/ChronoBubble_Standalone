package com.gabriel.chronobubble;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Efeitos do Tamanho (transmutação). Todos mudam a escala do corpo (e com ela a caixa de colisão):
 * <ul>
 *   <li>Gigante: 2x, alcança mais longe, bate mais forte, sobe degraus maiores, anda mais devagar;</li>
 *   <li>Minúsculo: um quarto do tamanho, um pouco mais rápido (passa em buracos pequenos, difícil de acertar);</li>
 *   <li>Encolhido (alvo): menor e quase sem dano.</li>
 * </ul>
 * Leite tira, como qualquer efeito.
 */
public class SizeEffect extends MobEffect {
    private SizeEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    public static SizeEffect giant() {
        SizeEffect e = new SizeEffect(MobEffectCategory.BENEFICIAL, 0xC48A3A);
        e.addAttributeModifier(Attributes.SCALE, ChronoBubble.id("giant_scale"), 1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        e.addAttributeModifier(Attributes.ENTITY_INTERACTION_RANGE, ChronoBubble.id("giant_reach"), 2.0D, AttributeModifier.Operation.ADD_VALUE);
        e.addAttributeModifier(Attributes.BLOCK_INTERACTION_RANGE, ChronoBubble.id("giant_block_reach"), 2.0D, AttributeModifier.Operation.ADD_VALUE);
        e.addAttributeModifier(Attributes.ATTACK_DAMAGE, ChronoBubble.id("giant_damage"), 0.5D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        e.addAttributeModifier(Attributes.STEP_HEIGHT, ChronoBubble.id("giant_step"), 0.6D, AttributeModifier.Operation.ADD_VALUE);
        e.addAttributeModifier(Attributes.SAFE_FALL_DISTANCE, ChronoBubble.id("giant_fall"), 3.0D, AttributeModifier.Operation.ADD_VALUE);
        e.addAttributeModifier(Attributes.MOVEMENT_SPEED, ChronoBubble.id("giant_speed"), -0.15D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        return e;
    }

    public static SizeEffect tiny() {
        SizeEffect e = new SizeEffect(MobEffectCategory.BENEFICIAL, 0x8FD6E8);
        e.addAttributeModifier(Attributes.SCALE, ChronoBubble.id("tiny_scale"), -0.75D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        e.addAttributeModifier(Attributes.MOVEMENT_SPEED, ChronoBubble.id("tiny_speed"), 0.1D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        return e;
    }

    public static SizeEffect shrunk() {
        SizeEffect e = new SizeEffect(MobEffectCategory.HARMFUL, 0x9B6FD1);
        e.addAttributeModifier(Attributes.SCALE, ChronoBubble.id("shrunk_scale"), -0.6D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        e.addAttributeModifier(Attributes.ATTACK_DAMAGE, ChronoBubble.id("shrunk_damage"), -0.7D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        return e;
    }
}
