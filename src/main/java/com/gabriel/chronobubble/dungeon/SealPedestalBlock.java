package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** Pedestal do Selo: guarda uma das três Pedras de Selo. Com as três da sala no lugar, a Parede Selada se desfaz. */
public final class SealPedestalBlock extends Block {
    public static final EnumProperty<GuardianKind> SEAL = EnumProperty.create("seal", GuardianKind.class);
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    /** Até onde (na horizontal) procurar os outros pedestais e a parede: cobre a sala, virada para qualquer lado. */
    private static final int REACH = 13;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(3, 3, 3, 13, 12, 13), Block.box(1, 12, 1, 15, 16, 15));

    public SealPedestalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SEAL, GuardianKind.SENTINEL).setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SEAL, FILLED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        GuardianKind kind = state.getValue(SEAL);
        if (state.getValue(FILLED) || !stack.is(kind.stone())) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level instanceof ServerLevel server) {
            stack.consume(1, player);
            server.setBlock(pos, state.setValue(FILLED, true), Block.UPDATE_ALL);
            server.playSound(null, pos, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1.0F, 0.9F + 0.15F * kind.ordinal());
            open(server, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            Messages.bar(p, state.getValue(FILLED) ? ChatFormatting.GRAY : ChatFormatting.LIGHT_PURPLE,
                    state.getValue(FILLED) ? "seal_filled" : "seal_needs", new ItemStack(state.getValue(SEAL).stone()).getHoverName());
        }
        return InteractionResult.SUCCESS;
    }

    /** Se as três pedras estão no lugar, desfaz a Parede Selada (de vez). */
    private static void open(ServerLevel level, BlockPos pos) {
        int filled = 0;
        List<BlockPos> wall = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-REACH, 0, -REACH), pos.offset(REACH, 5, REACH))) {
            BlockState s = level.getBlockState(at);
            if (s.is(DungeonContent.SEAL_PEDESTAL.get()) && s.getValue(FILLED)) filled |= 1 << s.getValue(SEAL).ordinal();
            else if (s.is(DungeonContent.SEALED_WALL.get())) wall.add(at.immutable());
        }
        if (!DungeonRules.sealOpens(filled, GuardianKind.values().length) || wall.isEmpty()) return;
        DungeonGuard.dissolve(level, wall);
        level.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.7F, 1.2F);
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().closerThan(pos, 48.0D)) {
                p.sendSystemMessage(Component.translatable("msg.chrono_bubble.seal_open").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            }
        }
    }
}
