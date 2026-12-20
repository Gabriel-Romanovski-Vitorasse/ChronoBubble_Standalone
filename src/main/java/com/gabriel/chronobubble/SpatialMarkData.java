package com.gabriel.chronobubble;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * Os pontos marcados da Magia Espacial (até 3), salvos no jogador, copiados ao morrer e mandados só a ele (o menu lê
 * daqui). {@code selected} é o ponto escolhido para o portal (-1 = nenhum).
 */
public record SpatialMarkData(List<Mark> marks, int selected) {
    /** Um ponto: a dimensão (id, ex. "minecraft:overworld") e o bloco ({@code BlockPos.asLong}). */
    public record Mark(String dim, long pos) {
        static final Codec<Mark> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("dim").forGetter(Mark::dim),
                Codec.LONG.fieldOf("pos").forGetter(Mark::pos)).apply(i, Mark::new));
        static final StreamCodec<ByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Mark::dim, ByteBufCodecs.LONG, Mark::pos, Mark::new);
    }

    public static final int MAX = 3;
    public static final SpatialMarkData EMPTY = new SpatialMarkData(List.of(), -1);

    public static final MapCodec<SpatialMarkData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Mark.CODEC.listOf().fieldOf("marks").forGetter(SpatialMarkData::marks),
            Codec.INT.optionalFieldOf("selected", -1).forGetter(SpatialMarkData::selected)
    ).apply(i, (m, s) -> new SpatialMarkData(List.copyOf(m.subList(0, Math.min(MAX, m.size()))), MarkRules.select(s, Math.min(MAX, m.size())))));

    public static final StreamCodec<ByteBuf, SpatialMarkData> STREAM_CODEC = StreamCodec.composite(
            Mark.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), SpatialMarkData::marks,
            ByteBufCodecs.VAR_INT.map(i -> i - 1, i -> i + 1), SpatialMarkData::selected,
            SpatialMarkData::new);

    public SpatialMarkData withAdded(Mark m) {
        List<Mark> list = new ArrayList<>(marks);
        list.add(m);
        return new SpatialMarkData(List.copyOf(list), selected < 0 ? list.size() - 1 : selected);
    }

    public SpatialMarkData withDeleted(int index) {
        List<Mark> list = new ArrayList<>(marks);
        list.remove(index);
        return new SpatialMarkData(List.copyOf(list), MarkRules.afterDelete(selected, index));
    }

    public SpatialMarkData withSelected(int index) {
        return new SpatialMarkData(marks, MarkRules.select(index, marks.size()));
    }

    /** O ponto escolhido, ou null. */
    public Mark chosen() {
        return selected >= 0 && selected < marks.size() ? marks.get(selected) : null;
    }
}
