package com.gabriel.chronobubble;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Reflexo de Luz (magia da luz): enquanto durar, os pr\u00f3ximos golpes s\u00e3o desviados ({@link LightMagic}). */
public class LightReflexEffect extends MobEffect {
    public LightReflexEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xFFE27A);
    }
}
