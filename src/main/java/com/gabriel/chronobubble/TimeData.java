package com.gabriel.chronobubble;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Recursos e magia de um jogador (salvos com ele, copiados ao morrer e enviados só para ele mesmo).
 * <ul>
 *   <li>{@code mana}: de todas as magias;</li>
 *   <li>{@code time}: recurso da magia do tempo;</li>
 *   <li>{@code magic}: a magia que o grimório despertou ({@link Magic}; vazio = nenhuma). Fica para sempre;</li>
 *   <li>{@code charge}: Carga, recurso da magia do relâmpago.</li>
 * </ul>
 * Mundos antigos tinham só {@code awakened}: quem tinha {@code awakened = true} passa a ter a magia do tempo.
 */
public record TimeData(float mana, int time, String magic, int charge) {
    public static final TimeData EMPTY = new TimeData(0.0F, 0, Magic.NONE, 0);

    public static final MapCodec<TimeData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.fieldOf("mana").forGetter(TimeData::mana),
            Codec.INT.fieldOf("time").forGetter(TimeData::time),
            Codec.BOOL.optionalFieldOf("awakened", false).forGetter(TimeData::awakened),
            Codec.STRING.optionalFieldOf("magic", Magic.NONE).forGetter(TimeData::magic),
            Codec.INT.optionalFieldOf("charge", 0).forGetter(TimeData::charge)
    ).apply(i, (mana, time, awakened, magic, charge) ->
            new TimeData(mana, time, magic.isEmpty() && awakened ? Magic.TIME : magic, charge)));

    public static final StreamCodec<ByteBuf, TimeData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, TimeData::mana,
            ByteBufCodecs.VAR_INT, TimeData::time,
            ByteBufCodecs.STRING_UTF8, TimeData::magic,
            ByteBufCodecs.VAR_INT, TimeData::charge,
            TimeData::new);

    /** Já despertou alguma magia? */
    public boolean awakened() {
        return !magic.isEmpty();
    }

    public TimeData withMana(float m) {
        return new TimeData(m, time, magic, charge);
    }

    public TimeData withTime(int t) {
        return new TimeData(mana, t, magic, charge);
    }

    public TimeData withMagic(String m) {
        return new TimeData(mana, time, m, charge);
    }

    public TimeData withCharge(int c) {
        return new TimeData(mana, time, magic, c);
    }
}
