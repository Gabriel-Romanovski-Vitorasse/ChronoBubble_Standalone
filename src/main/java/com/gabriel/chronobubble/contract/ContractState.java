package com.gabriel.chronobubble.contract;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Salvo no jogador: para onde ele volta (só enquanto está no grimório) e quando pode tentar de novo (tempo do mundo). */
public record ContractState(Optional<Place> back, long retry) {
    public static final ContractState NONE = new ContractState(Optional.empty(), 0L);

    /** De onde ele veio, com que vida, e se a derrota por sair do jogo já foi contada. */
    public record Place(ResourceKey<Level> level, Vec3 at, float yaw, float pitch, float health, boolean settled) {
        static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("level").forGetter(Place::level), Vec3.CODEC.fieldOf("at").forGetter(Place::at),
                Codec.FLOAT.fieldOf("yaw").forGetter(Place::yaw), Codec.FLOAT.fieldOf("pitch").forGetter(Place::pitch),
                Codec.FLOAT.fieldOf("health").forGetter(Place::health), Codec.BOOL.fieldOf("settled").forGetter(Place::settled)).apply(i, Place::new));

        Place settle() {
            return new Place(level, at, yaw, pitch, health, true);
        }
    }

    public static final com.mojang.serialization.MapCodec<ContractState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Place.CODEC.optionalFieldOf("back").forGetter(ContractState::back), Codec.LONG.fieldOf("retry").forGetter(ContractState::retry)).apply(i, ContractState::new));
}
