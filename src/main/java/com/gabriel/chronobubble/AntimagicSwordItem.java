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
    /** Dano a mais (o golpe tem 1 a mais: o punho). */
    public final double damage;
    /** Modificador da velocidade de ataque. */
    public final double speed;

    public AntimagicSwordItem(Properties props, int sword, double damage, double speed) {
        super(props.stacksTo(1).component(net.minecraft.core.component.DataComponents.ATTACK_ANIMATION, swing(speed))
                .component(net.minecraft.core.component.DataComponents.INTERACT_ANIMATION, swing(speed)).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build()));
        this.sword = sword;
        this.damage = damage;
        this.speed = speed;
    }

    /**
     * O balanço do braço dura quase o mesmo tempo da recarga entre golpes: a Matadora (pesada) balança devagar e a
     * katana rápido, sem o golpe "pular" no fim.
     */
    private static net.minecraft.world.item.component.SwingAnimation swing(double speed) {
        int cooldown = Math.round(20.0F / (float) Math.max(0.5D, 4.0D + speed));
        int ticks = Math.max(6, Math.min(14, Math.round(cooldown * 0.5F)));
        return new net.minecraft.world.item.component.SwingAnimation(net.minecraft.world.item.SwingAnimationType.WHACK, ticks);
    }

    /**
     * Clique direito com a espada na mão esquerda (Forma Negra): ataca com ela. Cada espada tem a sua recarga, pela
     * velocidade dela.
     */
    @Override
    public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level, Player player, net.minecraft.world.InteractionHand hand) {
        if (hand != net.minecraft.world.InteractionHand.OFF_HAND) return net.minecraft.world.InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) return net.minecraft.world.InteractionResult.FAIL;
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) AntimagicMagic.offhandAttack(sp, this);
        player.getCooldowns().addCooldown(stack, offhandCooldown());
        return net.minecraft.world.InteractionResult.SUCCESS;                 // o cliente balança o braço esquerdo
    }

    /** Ticks entre dois golpes da mão esquerda (a velocidade da espada: 4 + o modificador, golpes por segundo). */
    public int offhandCooldown() {
        return Math.max(4, Math.round(20.0F / (float) Math.max(0.5D, 4.0D + speed)));
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        // fora da mão de um mago da Antimagia, ou fora da mão (guardada na mochila), a espada volta para o grimório;
        // no criativo ela fica (para testar e montar coleções)
        // na Forma Negra, a segunda espada fica na mão esquerda
        boolean hand = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND && owner instanceof Player bp && AntimagicMagic.blackForm(bp);
        if (!(owner instanceof Player p) || !p.isCreative() && (!TimeMagic.antimagic(p) || !hand)) {
            stack.setCount(0);
            level.sendParticles(ParticleTypes.SMOKE, owner.getX(), owner.getY() + 1.0D, owner.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
        }
    }
}
