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

    /**
     * O tick da magia espacial percorre as listas que o desfazer muda. Um golpe da Antimagia que cai no meio dele
     * (um corte ferindo um mago com espinhos, por exemplo) espera o fim do tick para não quebrar o laço.
     */
    static final com.gabriel.chronobubble.common.DeferWhileBusy TICK = new com.gabriel.chronobubble.common.DeferWhileBusy();

    static int negate(ServerLevel level, Vec3 c, double r) {
        int orbs = ArchangelOrbs.negate(level, c, r);           // só marca os orbes: seguro a qualquer hora
        SpatialCracks.negate(level, c, r);
        int[] rest = new int[1];
        boolean now = TICK.runOrDefer(() -> rest[0] = SpatialCut.negate(level, c, r) + SpaceCube.negate(level, c, r)
                + SpatialDominion.negate(level, c, r) + SpatialMarks.negate(level, c, r) + HeavenThird.negate(level, c, r));
        return orbs + (now ? rest[0] : 0);
    }
}
