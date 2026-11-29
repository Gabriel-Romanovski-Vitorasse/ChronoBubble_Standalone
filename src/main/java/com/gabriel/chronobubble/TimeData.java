package com.gabriel.chronobubble;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Mana e Time de um jogador (salvos com ele, copiados ao morrer e enviados só para ele mesmo). */
public record TimeData(float mana, int time) {
    public static final TimeData EMPTY = new TimeData(0.0F, 0);

    public static final MapCodec<TimeData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.fieldOf("mana").forGetter(TimeData::mana),
            Codec.INT.fieldOf("time").forGetter(TimeData::time)
    ).apply(i, TimeData::new));

    public static final StreamCodec<ByteBuf, TimeData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, TimeData::mana,
            ByteBufCodecs.VAR_INT, TimeData::time,
            TimeData::new);

    public TimeData withMana(float m) {
        return new TimeData(m, time);
    }

    public TimeData withTime(int t) {
        return new TimeData(mana, t);
    }
}
