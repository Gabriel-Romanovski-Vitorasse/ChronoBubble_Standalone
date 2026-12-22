package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

/** Estante da Ordem: uma das quatro da biblioteca esconde a Chave Arcana; as outras mordem. Depois de um tempo, enche de novo. */
public final class OrderBookshelfBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty SEARCHED = BooleanProperty.create("searched");
    private static final ResourceKey<DamageType> BITE = ResourceKey.create(Registries.DAMAGE_TYPE, ChronoBubble.id("bookshelf_bite"));
    private static final int REACH = 13;

    public OrderBookshelfBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SEARCHED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SEARCHED);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (state.getValue(SEARCHED)) {
            Messages.bar(p, ChatFormatting.GRAY, "shelf_empty");
            return InteractionResult.SUCCESS;
        }
        server.setBlock(pos, state.setValue(SEARCHED, true), Block.UPDATE_ALL);
        server.scheduleTick(pos, this, DungeonConfig.SHELF_RESET_MINUTES.get() * 1200);
        GlobalPos dungeon = DungeonGuard.dungeonAt(server, pos);
        if (hasKey(server, pos, dungeon)) {
            ItemStack key = new ItemStack(DungeonContent.ARCANE_KEY.get());
            if (dungeon != null) key.set(DungeonContent.DUNGEON.get(), dungeon);
            if (!p.getInventory().add(key)) Block.popResource(server, p.blockPosition(), key);
            server.playSound(null, pos, SoundEvents.VAULT_INSERT_ITEM, SoundSource.BLOCKS, 1.0F, 1.2F);
            Messages.bar(p, ChatFormatting.GOLD, "shelf_key");
        } else {
            p.hurtServer(server, new DamageSource(server.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BITE)),
                    DungeonConfig.SHELF_DAMAGE.get().floatValue());
            server.playSound(null, pos, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.BLOCKS, 0.7F, 1.4F);
            Messages.bar(p, ChatFormatting.RED, "shelf_bite");
        }
        return InteractionResult.SUCCESS;
    }

    /** Esta é a estante da chave? As da sala entram em ordem de posição, e a masmorra sorteia uma. */
    private boolean hasKey(ServerLevel level, BlockPos pos, GlobalPos dungeon) {
        List<BlockPos> shelves = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-REACH, 0, -REACH), pos.offset(REACH, 0, REACH))) {
            if (level.getBlockState(at).is(this)) shelves.add(at.immutable());
        }
        shelves.sort(null);
        BlockPos id = dungeon == null ? shelves.getFirst() : dungeon.pos();
        return shelves.indexOf(pos) == DungeonRules.keyShelf(level.getSeed(), id.asLong(), shelves.size());
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SEARCHED)) level.setBlock(pos, state.setValue(SEARCHED, false), Block.UPDATE_ALL);
    }
}
