package com.gabriel.chronobubble.dungeon;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.function.Consumer;

/** Espada do Cavaleiro: parte do golpe ignora encantamentos de proteção e atravessa as barreiras mágicas do mod. */
public final class VoidKnightSword extends Item {
    public static final float PIERCE = 0.3F;

    public VoidKnightSword(Properties properties) {
        super(properties);
    }

    static void register(IEventBus bus) {
        bus.addListener((LivingIncomingDamageEvent e) -> {
            if (pierces(e.getSource())) e.addReductionModifier(DamageContainer.Reduction.ENCHANTMENTS, (container, reduced) -> reduced * (1.0F - PIERCE));
        });
    }

    public static boolean pierces(DamageSource source) {
        if (!source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.MOB_ATTACK)) return false;       // feitiço de quem a segura não conta
        ItemStack weapon = source.getWeaponItem();
        return weapon != null && weapon.getItem() instanceof VoidKnightSword;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable(getDescriptionId() + ".lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        builder.accept(Component.translatable(getDescriptionId() + ".pierce", Math.round(PIERCE * 100.0F)).withStyle(ChatFormatting.DARK_PURPLE));
    }
}
