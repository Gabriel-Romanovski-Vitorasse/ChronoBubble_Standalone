package com.gabriel.chronobubble;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Disfarce (transmutação): enquanto durar, o jogador é desenhado como o mob que copiou e ganha a habilidade dele
 * ({@link TransmutationMagic}). Qual mob fica guardado no jogador ({@code ChronoBubble.DISGUISE_TYPE}).
 */
public class DisguiseEffect extends MobEffect {
    public DisguiseEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xB57EDC);
    }
}
