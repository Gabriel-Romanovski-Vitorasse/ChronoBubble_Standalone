package com.gabriel.chronobubble.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Runa do Guardião, no chão da câmara: invoca o guardião quando alguém chega perto (veja {@link GuardianRuneBlockEntity}). */
public final class GuardianRuneBlock extends Block implements EntityBlock {
    public static final EnumProperty<GuardianKind> GUARDIAN = EnumProperty.create("guardian", GuardianKind.class);
    /** Guardião derrotado: a runa está apagada até o tempo passar. */
    public static final BooleanProperty SPENT = BooleanProperty.create("spent");

    public GuardianRuneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GUARDIAN, GuardianKind.SENTINEL).setValue(SPENT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GUARDIAN, SPENT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GuardianRuneBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return (l, pos, s, be) -> {
            if (be instanceof GuardianRuneBlockEntity rune) rune.serverTick((ServerLevel) l, pos, s);
        };
    }
}
