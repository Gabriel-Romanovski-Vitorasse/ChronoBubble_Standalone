package com.gabriel.chronobubble;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Antimagia na Magia Espacial: cortes em tensão, cubos, celas, orbes, barreiras, portais abrindo e o Terço do Céu
 * que encostam na área anulada se desfazem. Chamado pela {@link Negation#area}.
 */
final class SpatialNegate {
    private SpatialNegate() {
    }

    static int negate(ServerLevel level, Vec3 c, double r) {
        return SpatialCut.negate(level, c, r) + SpaceCube.negate(level, c, r) + ArchangelOrbs.negate(level, c, r)
                + SpatialDominion.negate(level, c, r) + SpatialMarks.negate(level, c, r) + HeavenThird.negate(level, c, r);
    }
}
