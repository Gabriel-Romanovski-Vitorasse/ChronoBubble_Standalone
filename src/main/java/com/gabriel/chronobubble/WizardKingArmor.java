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
        String piece = stack.is(ChronoBubble.WIZARD_KING_STAR.get()) ? "star" : stack.is(ChronoBubble.WIZARD_KING_ROBE.get()) ? "robe"
                : stack.is(ChronoBubble.WIZARD_KING_BOOTS.get()) ? "boots" : "leggings";
        String k = "item.chrono_bubble.wizard_king_" + piece + ".";
        // o que vale para todas as magias
        if (piece.equals("robe")) {
            builder.accept(Component.translatable(k + "all", Math.round(CoreConfig.ROBE_MANA_BONUS.get()), Math.round(CoreConfig.ROBE_REGEN_BONUS.get() * 100.0D))
                    .withStyle(ChatFormatting.AQUA));
        } else if (piece.equals("boots")) {
            builder.accept(Component.translatable(k + "all").withStyle(ChatFormatting.AQUA));
        }
        // o b\u00f4nus de cada magia, com a cor dela
        int discount = (int) Math.round(CoreConfig.LEGS_TIME_DISCOUNT.get() * 100.0D);
        Object arg = switch (piece) {
            case "star" -> CoreConfig.STAR_TIME_REGEN.get();
            case "leggings" -> discount;
            case "robe" -> CoreConfig.ROBE_SHOCK_DAMAGE.get();
            default -> "";
        };
        builder.accept(Component.translatable(k + "time", arg).withStyle(ChatFormatting.DARK_AQUA));
        builder.accept(Component.translatable(k + "lightning", arg).withStyle(ChatFormatting.YELLOW));
        builder.accept(Component.translatable(k + "light", arg).withStyle(ChatFormatting.GOLD));
        builder.accept(Component.translatable(k + "transmutation", arg).withStyle(ChatFormatting.GREEN));
        builder.accept(Component.translatable(k + "star", arg).withStyle(ChatFormatting.LIGHT_PURPLE));
        builder.accept(Component.translatable(k + "spatial").withStyle(ChatFormatting.BLUE));
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.set").withStyle(ChatFormatting.LIGHT_PURPLE));
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.set_time").withStyle(ChatFormatting.DARK_AQUA));
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.set_lightning").withStyle(ChatFormatting.YELLOW));
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.set_light").withStyle(ChatFormatting.GOLD));
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.set_transmutation").withStyle(ChatFormatting.GREEN));
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.set_star").withStyle(ChatFormatting.LIGHT_PURPLE));
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.set_spatial").withStyle(ChatFormatting.BLUE));
        builder.accept(Component.translatable("item.chrono_bubble.wizard_king.needs_magic").withStyle(ChatFormatting.GRAY));
    }
}
