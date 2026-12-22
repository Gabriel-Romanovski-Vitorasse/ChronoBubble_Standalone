package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.Config;
import com.gabriel.chronobubble.Magic;
import com.gabriel.chronobubble.TimeMagic;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** Poção de Mana: enche parte da mana. Não serve para quem não tem mana (sem magia, ou com a Antimagia). */
public final class ManaPotionItem extends Item {
    public ManaPotionItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        String magic = TimeMagic.magic(player);
        boolean none = Magic.NONE.equals(magic) || Magic.ANTIMAGIC.equals(magic);
        if (none || TimeMagic.get(player).mana() >= TimeMagic.maxMana(player)) {
            if (player instanceof ServerPlayer p) Messages.bar(p, ChatFormatting.GRAY, none ? "mana_potion_none" : "mana_potion_full");
            return InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer p) {
            var d = TimeMagic.get(p);
            TimeMagic.set(p, d.withMana(Math.max(d.mana(), Math.min(TimeMagic.maxMana(p), d.mana() + Config.f(ArchivistConfig.POTION_MANA)))));
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable(getDescriptionId() + ".lore", Math.round(ArchivistConfig.POTION_MANA.get())).withStyle(ChatFormatting.BLUE));
    }
}
