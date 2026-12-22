package com.gabriel.chronobubble.contract;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Uma ilha de pedra negra em cinco pétalas, dentro do grimório. Cada luta tem a sua, longe das outras. */
final class GrimoireIsland {
    static final int SPACING = 1024, FLOOR = 64, REACH = 15, DEPTH = 5;
    /** Blocos sem queda nem aviso aos vizinhos: ninguém mexe aqui. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final ServerLevel level;
    /** O bloco do meio do chão. */
    private final BlockPos middle;
    /** O centro, na altura dos pés. */
    final Vec3 center;

    GrimoireIsland(ServerLevel level, int slot) {
        this.level = level;
        this.middle = new BlockPos(slot * SPACING, FLOOR - 1, 0);
        this.center = Vec3.atBottomCenterOf(middle.above());
    }

    /** Põe a ilha inteira (e tira o que uma luta interrompida deixou). */
    void build() {
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                for (int y = 1; y <= 8; y++) set(x, y, z, Blocks.AIR.defaultBlockState());
                column(x, z, true);
            }
        }
    }

    /** Apaga ou devolve uma pétala. */
    void petal(int petal, boolean there) {
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) if (ContractRules.petal(x, z) == petal) column(x, z, there);
    }

    private void column(int x, int z, boolean there) {
        double in = ContractRules.edge(x, z) - Math.hypot(x, z);
        int deep = in < 0.0D ? 0 : Math.min(DEPTH, 1 + (int) (in * 0.6D));
        for (int y = 0; y < DEPTH; y++) set(x, -y, z, there && y < deep ? stone(x, z, y, in) : Blocks.AIR.defaultBlockState());
    }

    private static BlockState stone(int x, int z, int y, double in) {
        if (y > 0) return ((x * 7 + z * 13 + y * 5 & 3) == 0 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState();
        double r = Math.hypot(x, z);
        if (r <= ContractRules.CORE) return (r > ContractRules.CORE - 1.0D ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
        if (in < 1.0D) return Blocks.OBSIDIAN.defaultBlockState();
        boolean seam = ContractRules.petal(x, z) != ContractRules.petal(x + 1, z) || ContractRules.petal(x, z) != ContractRules.petal(x, z + 1);
        if (seam) return Blocks.OBSIDIAN.defaultBlockState();                   // a emenda entre as pétalas
        return ((x * 11 + z * 5 & 7) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE).defaultBlockState();
    }

    private void set(int x, int y, int z, BlockState state) {
        BlockPos pos = middle.offset(x, y, z);
        if (level.getBlockState(pos) != state) level.setBlock(pos, state, FLAGS);
    }
}
