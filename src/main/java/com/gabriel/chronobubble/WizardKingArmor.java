package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Conjunto do Rei Mago (estrela, manto, vestes e botas): armadura comum com bônus para a magia do tempo (veja {@link TimeMagic}). */
public class WizardKingArmor extends Item {
    public WizardKingArmor(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        if (stack.is(ChronoBubble.WIZARD_KING_STAR.get())) {
            builder.accept(Component.translatable("item.chrono_bubble.wizard_king_star.desc", Config.STAR_TIME_REGEN.get()).withStyle(ChatFormatting.AQUA));
        } else if (stack.is(ChronoBubble.WIZARD_KING_BOOTS.get())) {
            builder.accept(Component.translatable("item.chrono_bubble.wizard_king_boots.desc").withStyle(ChatFormatting.AQUA));
        } else if (stack.is(ChronoBubble.WIZARD_KING_ROBE.get())) {
            builder.accept(Component.translatable("item.chrono_bubble.wizard_king_robe.desc",
                    Math.round(Config.ROBE_MANA_BONUS.get()), Math.round(Config.ROBE_REGEN_BONUS.get() * 100.0D)).withStyle(ChatFormatting.AQUA));
        } else {
            builder.accept(Component.translatable("item.chrono_bubble.wizard_king_leggings.desc",
                    Math.round(Config.LEGS_TIME_DISCOUNT.get() * 100.0D)).withStyle(ChatFormatting.AQUA));
        }
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.needs_magic").withStyle(ChatFormatting.GRAY));
    }
}
