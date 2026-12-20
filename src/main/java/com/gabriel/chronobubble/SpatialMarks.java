package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Os pontos marcados: o que o menu pede (marcar onde o mago está, escolher, apagar). O servidor confere tudo: a magia
 * do jogador, o índice e o limite de pontos.
 */
final class SpatialMarks {
    static final int MARK = 0, SELECT = 1, DELETE = 2;

    private SpatialMarks() {
    }

    static SpatialMarkData of(ServerPlayer p) {
        return p.getData(ChronoBubble.SPATIAL_MARKS);
    }

    static void action(ServerPlayer p, int action, int index) {
        if (!Magic.SPATIAL.equals(TimeMagic.magic(p))) return;
        SpatialMarkData d = of(p);
        switch (action) {
            case MARK -> {
                if (!MarkRules.canAdd(d.marks().size(), SpatialMarkData.MAX)) {
                    Messages.bar(p, ChatFormatting.GRAY, "spatial_marks_full", SpatialMarkData.MAX);
                    return;
                }
                String dim = p.level().dimension().identifier().toString();
                p.setData(ChronoBubble.SPATIAL_MARKS, d.withAdded(new SpatialMarkData.Mark(dim, p.blockPosition().asLong())));
                Messages.bar(p, ChatFormatting.AQUA, "spatial_marked", p.blockPosition().getX(), p.blockPosition().getY(), p.blockPosition().getZ());
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
            }
            case SELECT -> {
                if (MarkRules.select(index, d.marks().size()) < 0) return;
                p.setData(ChronoBubble.SPATIAL_MARKS, d.withSelected(index));
            }
            case DELETE -> {
                if (MarkRules.select(index, d.marks().size()) < 0) return;
                p.setData(ChronoBubble.SPATIAL_MARKS, d.withDeleted(index));
            }
            default -> {
            }
        }
    }
}
