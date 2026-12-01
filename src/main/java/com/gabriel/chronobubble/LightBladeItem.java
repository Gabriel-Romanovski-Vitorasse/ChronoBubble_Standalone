package com.gabriel.chronobubble;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.jspecify.annotations.Nullable;

/**
 * Espada de Luz empunhada (Alt da Flecha de Luz): aparece na mão do mago da luz por um tempo e some sozinha. O dano
 * base vem da config ({@code blade_damage}) e é multiplicado pela Radiância na hora do golpe ({@link LightMagic}): mais
 * forte de dia e na luz, mais fraca no escuro. Não dá para guardar: some se acabar o tempo, se for jogada no chão ou se
 * quem segura não tiver mais a magia da luz.
 */
public class LightBladeItem extends Item {
    public LightBladeItem(Properties props) {
        super(props.stacksTo(1).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 5.0D, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.2D, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    /** Uma espada nova que dura {@code ticks} a partir de agora. */
    public static ItemStack make(long now, int ticks) {
        ItemStack stack = new ItemStack(ChronoBubble.LIGHT_BLADE.get());
        stack.set(ChronoBubble.LIGHT_BLADE_UNTIL.get(), now + ticks);
        return stack;
    }

    public static boolean expired(ItemStack stack, long now) {
        Long until = stack.get(ChronoBubble.LIGHT_BLADE_UNTIL.get());
        return until == null || now >= until;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (owner instanceof Player pl && LightMagic.bladeTick(pl, stack, level.getGameTime())) return;   // vai para a bainha
        if (expired(stack, level.getGameTime()) || !(owner instanceof Player p) || !TimeMagic.light(p)) {
            stack.setCount(0);
            if (owner instanceof Player pl) LightMagic.scabbardGone(pl);
            level.sendParticles(ParticleTypes.END_ROD, owner.getX(), owner.getY() + 1.0D, owner.getZ(), 20, 0.3D, 0.5D, 0.3D, 0.05D);
            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 1.6F);
            if (owner instanceof Player p) p.sendOverlayMessage(Component.translatable("msg.chrono_bubble.light_blade_gone"));
        } else if (level.getGameTime() % 4 == 0 && slot == EquipmentSlot.MAINHAND) {
            level.sendParticles(ParticleTypes.END_ROD, owner.getX(), owner.getY() + 1.0D, owner.getZ(), 1, 0.4D, 0.4D, 0.4D, 0.01D);
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
