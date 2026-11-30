package com.gabriel.chronobubble;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;

/** Guardado no sapo: o mob que ele era (salvo inteiro) e o tick do mundo em que ele volta a ser esse mob. */
public record FrogHex(CompoundTag original, long until) {
    public static final MapCodec<FrogHex> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            CompoundTag.CODEC.fieldOf("original").forGetter(FrogHex::original),
            Codec.LONG.fieldOf("until").forGetter(FrogHex::until)
    ).apply(i, FrogHex::new));
}
