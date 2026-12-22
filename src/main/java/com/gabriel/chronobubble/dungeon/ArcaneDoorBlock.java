package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Porta Arcana do cofre: a Chave Arcana da mesma masmorra a desfaz de vez (e é gasta). */
public final class ArcaneDoorBlock extends Block {
    public static final BooleanProperty KEYHOLE = BooleanProperty.create("keyhole");

    public ArcaneDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(KEYHOLE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KEYHOLE);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(DungeonContent.ARCANE_KEY.get())) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!Objects.equals(stack.get(DungeonContent.DUNGEON.get()), DungeonGuard.dungeonAt(server, pos))) {
            Messages.bar(p, ChatFormatting.RED, "vault_wrong_key");
            return InteractionResult.SUCCESS;
        }
        List<BlockPos> door = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -4, -3), pos.offset(3, 4, 3))) {
            if (server.getBlockState(at).is(this)) door.add(at.immutable());
        }
        stack.consume(1, p);
        DungeonGuard.dissolve(server, door);
        server.playSound(null, pos, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.0F, 0.8F);
        Messages.bar(p, ChatFormatting.GOLD, "vault_open");
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) Messages.bar(p, ChatFormatting.GOLD, "vault_locked");
        return InteractionResult.SUCCESS;
    }
}
