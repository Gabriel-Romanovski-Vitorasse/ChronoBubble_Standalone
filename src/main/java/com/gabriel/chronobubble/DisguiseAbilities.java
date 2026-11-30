package com.gabriel.chronobubble;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

import java.util.List;
import java.util.Set;

/**
 * O que cada disfarce dá (Disfarce, transmutação). Os poderes de movimento que dependem do jogador (aranha escala
 * paredes, voadores sobem segurando o pulo) ficam no cliente; os que são efeitos do jogo ficam aqui.
 */
public final class DisguiseAbilities {
    /** Aranhas: escalam paredes (no cliente). */
    public static final Set<String> CLIMBERS = Set.of("minecraft:spider", "minecraft:cave_spider");
    /** Voadores: caem devagar e sobem segurando o pulo (no cliente). */
    public static final Set<String> FLYERS = Set.of("minecraft:bat", "minecraft:phantom", "minecraft:parrot", "minecraft:bee",
            "minecraft:allay", "minecraft:vex", "minecraft:ghast", "minecraft:happy_ghast", "minecraft:blaze", "minecraft:breeze");
    private static final Set<String> SWIMMERS = Set.of("minecraft:cod", "minecraft:salmon", "minecraft:tropical_fish", "minecraft:pufferfish",
            "minecraft:squid", "minecraft:glow_squid", "minecraft:axolotl", "minecraft:dolphin", "minecraft:guardian", "minecraft:turtle",
            "minecraft:tadpole", "minecraft:drowned");
    private static final Set<String> FLOATERS = Set.of("minecraft:chicken");
    private static final Set<String> RUNNERS = Set.of("minecraft:horse", "minecraft:donkey", "minecraft:mule", "minecraft:camel",
            "minecraft:llama", "minecraft:trader_llama", "minecraft:wolf", "minecraft:fox", "minecraft:ocelot", "minecraft:cat");
    private static final Set<String> JUMPERS = Set.of("minecraft:rabbit", "minecraft:goat", "minecraft:frog", "minecraft:slime",
            "minecraft:magma_cube");
    private static final Set<String> MONSTERS = Set.of("minecraft:zombie", "minecraft:husk", "minecraft:drowned", "minecraft:skeleton",
            "minecraft:stray", "minecraft:bogged", "minecraft:creeper", "minecraft:spider", "minecraft:cave_spider", "minecraft:enderman",
            "minecraft:witch", "minecraft:pillager", "minecraft:vindicator", "minecraft:evoker", "minecraft:blaze", "minecraft:ghast",
            "minecraft:phantom", "minecraft:slime", "minecraft:magma_cube", "minecraft:silverfish", "minecraft:endermite",
            "minecraft:guardian", "minecraft:piglin_brute", "minecraft:zombified_piglin", "minecraft:wither_skeleton", "minecraft:breeze",
            "minecraft:vex", "minecraft:ravager", "minecraft:hoglin", "minecraft:zoglin", "minecraft:creaking");

    private DisguiseAbilities() {
    }

    /** Efeitos que acompanham o disfarce (e saem com ele). */
    public static List<Holder<MobEffect>> passives(String type) {
        if (SWIMMERS.contains(type)) return List.of(MobEffects.WATER_BREATHING, MobEffects.DOLPHINS_GRACE);
        if (FLYERS.contains(type) || FLOATERS.contains(type)) return List.of(MobEffects.SLOW_FALLING);
        if (RUNNERS.contains(type)) return List.of(MobEffects.SPEED);
        if (JUMPERS.contains(type)) return List.of(MobEffects.JUMP_BOOST);
        return List.of();
    }

    /** Disfarce de monstro: os monstros ignoram o jogador. */
    public static boolean isMonster(String type) {
        return MONSTERS.contains(type);
    }
}
