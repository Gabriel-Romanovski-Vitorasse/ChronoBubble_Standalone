package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Altar dos Grimórios, no topo da Torre dos Grimórios. Clique direito: o altar sorteia um grimório da tag
 * {@code chrono_bubble:grimoires} ("o grimório escolhe o mago"). Cada jogador recebe um só, para sempre (fica salvo
 * nele, mesmo depois de morrer). Para ter grimórios novos no futuro, basta colocá-los na tag.
 */
public class GrimoireAltarBlock extends Block {
    public static final TagKey<Item> GRIMOIRES = TagKey.create(net.minecraft.core.registries.Registries.ITEM, ChronoBubble.id("grimoires"));

    public GrimoireAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (Boolean.TRUE.equals(p.getData(ChronoBubble.GRIMOIRE_RECEIVED)) || TimeMagic.get(p).awakened()) {
            p.sendOverlayMessage(Component.translatable("msg.chrono_bubble.altar_already").withStyle(ChatFormatting.GRAY));
            return InteractionResult.SUCCESS;
        }
        ServerLevel server = (ServerLevel) level;
        Item chosen = BuiltInRegistries.ITEM.getRandomElementOf(GRIMOIRES, server.getRandom())
                .map(Holder::value).orElse(ChronoBubble.TIME_GRIMOIRE.get());
        ItemStack stack = new ItemStack(chosen);
        p.setData(ChronoBubble.GRIMOIRE_RECEIVED, Boolean.TRUE);
        if (!p.getInventory().add(stack)) {
            server.addFreshEntity(new ItemEntity(server, pos.getX() + 0.5D, pos.getY() + 1.2D, pos.getZ() + 0.5D, stack));
        }
        server.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.6F);
        server.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.6F);
        server.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5D, pos.getY() + 1.5D, pos.getZ() + 0.5D, 80, 0.5D, 0.6D, 0.5D, 1.0D);
        server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 1.5D, pos.getZ() + 0.5D, 20, 0.3D, 0.5D, 0.3D, 0.05D);
        p.sendSystemMessage(Component.translatable("msg.chrono_bubble.altar_chosen", stack.getHoverName()).withStyle(ChatFormatting.GOLD));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5D, pos.getY() + 2.0D, pos.getZ() + 0.5D,
                    random.nextGaussian() * 0.6D, -1.0D - random.nextDouble(), random.nextGaussian() * 0.6D);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.2D + random.nextDouble() * 0.6D, pos.getY() + 1.1D,
                    pos.getZ() + 0.2D + random.nextDouble() * 0.6D, 0.0D, 0.02D, 0.0D);
        }
    }
}
