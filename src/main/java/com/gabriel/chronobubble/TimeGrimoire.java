package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Grimório do Tempo. Achado em baús de estruturas. Usar (botão direito) pela primeira vez desperta a magia do tempo
 * para sempre (continua depois de morrer). Depois disso, usar o grimório abre o menu das magias. O grimório não
 * some ao ser usado.
 */
public class TimeGrimoire extends Item {
    /** O cliente troca isto por "abrir o menu das magias" (o item é comum aos dois lados). */
    public static Runnable openMenu = () -> {
    };

    public TimeGrimoire(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        boolean already = TimeMagic.awakened(player);
        if (level.isClientSide()) {
            if (already) openMenu.run();
            return InteractionResult.SUCCESS;
        }
        if (!already && player instanceof ServerPlayer p) awaken(p);
        return InteractionResult.SUCCESS;
    }

    /** Desperta a magia: som, partículas, mensagem e o dado salvo no jogador. */
    public static void awaken(ServerPlayer p) {
        TimeMagic.setAwakened(p, true);
        ServerLevel level = (ServerLevel) p.level();
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 0.7F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.6F);
        level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.0D, p.getZ(), 80, 0.6D, 0.9D, 0.6D, 1.0D);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 20, 0.4D, 0.6D, 0.4D, 0.05D);
        p.sendSystemMessage(Component.translatable("msg.chrono_bubble.awakened").withStyle(ChatFormatting.AQUA));
        p.sendSystemMessage(Component.translatable("msg.chrono_bubble.awakened_hint").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.chrono_bubble.time_grimoire.desc").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
