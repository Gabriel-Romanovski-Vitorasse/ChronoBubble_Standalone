package com.gabriel.chronobubble;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
 * Uma das espadas do Grimório Negro (Antimagia). Sai do grimório quando o mago aperta o slot dela e volta para ele
 * quando troca de espada, quando é jogada no chão ou quando quem segura não tem a Antimagia. O dano e a velocidade
 * são de cada espada: a Matadora (o cutelo) é a mais pesada e a Katana Retalhadora a mais rápida.
 */
public class AntimagicSwordItem extends Item {
    /** Qual espada é (o slot da combat bar: {@link AntimagicMagic#SLAYER} etc.). */
    public final int sword;

    public AntimagicSwordItem(Properties props, int sword, double damage, double speed) {
        super(props.stacksTo(1).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build()));
        this.sword = sword;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        // fora da mão de um mago da Antimagia, ou fora da mão (guardada na mochila), a espada volta para o grimório;
        // no criativo ela fica (para testar e montar coleções)
        if (!(owner instanceof Player p) || !p.isCreative() && (!TimeMagic.antimagic(p) || slot != EquipmentSlot.MAINHAND)) {
            stack.setCount(0);
            level.sendParticles(ParticleTypes.SMOKE, owner.getX(), owner.getY() + 1.0D, owner.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
        }
    }
}
