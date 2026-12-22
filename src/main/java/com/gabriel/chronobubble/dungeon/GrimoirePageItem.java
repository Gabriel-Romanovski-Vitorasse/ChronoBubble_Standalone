package com.gabriel.chronobubble.dungeon;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** Uma das cinco páginas do diário de Sir Aldren, já lida pelo Arquivista. Botão direito mostra o texto. */
public final class GrimoirePageItem extends Item {
    public static final String[] ROMAN = { "I", "II", "III", "IV", "V" };

    public GrimoirePageItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(int page) {
        ItemStack stack = new ItemStack(DungeonContent.GRIMOIRE_PAGE.get());
        stack.set(DungeonContent.PAGE.get(), page);
        return stack;
    }

    /** Que página é (0 a 4), ou -1 se não é uma. */
    public static int page(ItemStack stack) {
        return stack.is(DungeonContent.GRIMOIRE_PAGE.get()) ? Math.clamp(stack.getOrDefault(DungeonContent.PAGE.get(), 0), 0, ArchivistRules.PAGES - 1) : -1;
    }

    /** Quantas cópias de cada página o jogador tem. */
    public static int[] copies(Player p) {
        int[] copies = new int[ArchivistRules.PAGES];
        for (ItemStack s : p.getInventory()) if (page(s) >= 0) copies[page(s)] += s.getCount();
        return copies;
    }

    public static Component text(int page) {
        return Component.translatable("archivist.chrono_bubble.page_" + (page + 1));
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId(), ROMAN[Math.max(0, page(stack))]);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) p.sendSystemMessage(text(Math.max(0, page(p.getItemInHand(hand)))).copy().withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable(getDescriptionId() + ".lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
