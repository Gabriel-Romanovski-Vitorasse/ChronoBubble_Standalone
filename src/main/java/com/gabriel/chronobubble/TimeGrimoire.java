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
 * Grimório (do Tempo ou do Relâmpago; veja {@link Magic}). Vem do altar da Torre dos Grimórios. Usar (botão direito)
 * pela primeira vez desperta a magia dele para sempre (continua depois de morrer). Depois disso, usar o grimório abre o
 * menu das magias. Quem já tem outra magia não consegue usar este grimório. O grimório não some ao ser usado.
 */
public class TimeGrimoire extends Item {
    /** O cliente troca isto por "abrir o menu das magias" (o item é comum aos dois lados). */
    public static Runnable openMenu = () -> {
    };

    /** A magia que este grimório desperta ({@link Magic}). */
    public final String magic;

    public TimeGrimoire(Item.Properties properties, String magic) {
        super(properties);
        this.magic = magic;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        String has = TimeMagic.magic(player);
        if (level.isClientSide()) {
            if (has.equals(magic)) openMenu.run();
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer p) {
            if (has.isEmpty()) awaken(p, magic);
            else if (!has.equals(magic)) p.sendOverlayMessage(Component.translatable("msg.chrono_bubble.grimoire_not_yours").withStyle(ChatFormatting.GRAY));
        }
        return InteractionResult.SUCCESS;
    }

    /** Desperta a magia do tempo (comando e testes). */
    public static void awaken(ServerPlayer p) {
        awaken(p, Magic.TIME);
    }

    /** Desperta uma magia: som, partículas, mensagem e o dado salvo no jogador. */
    public static void awaken(ServerPlayer p, String magic) {
        TimeMagic.setMagic(p, magic);
        ServerLevel level = (ServerLevel) p.level();
        boolean bolt = Magic.LIGHTNING.equals(magic);
        if (Magic.STAR.equals(magic)) {                                     // estrela: brilho roxo e fogos de estrela
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.8F);
            level.sendParticles(ParticleTypes.FIREWORK, p.getX(), p.getY() + 1.5D, p.getZ(), 40, 0.5D, 0.6D, 0.5D, 0.15D);
            level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFC9A8FF), p.getX(), p.getY() + 1.0D, p.getZ(), 1, 0, 0, 0, 0);
        }
        boolean anti = Magic.ANTIMAGIC.equals(magic);
        if (anti) {                                                         // antimagia: fuma\u00e7a negra e um rugido grave
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5F, 0.6F);
            level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.0D, p.getZ(), 80, 0.6D, 1.0D, 0.6D, 0.1D);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 0.5D, p.getZ(), 40, 0.8D, 0.4D, 0.8D, 0.02D);
        }
        boolean spatial = Magic.SPATIAL.equals(magic);
        if (spatial) {                                                      // espa\u00e7o: vidro se partindo e um brilho ciano
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
            level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFF7FE8FF), p.getX(), p.getY() + 1.0D, p.getZ(), 1, 0, 0, 0, 0);
        }
        if (Magic.LIGHT.equals(magic)) {                                    // luz: clar\u00e3o dourado
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.4F);
            level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8), p.getX(), p.getY() + 1.0D, p.getZ(), 1, 0, 0, 0, 0);
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 0.7F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), bolt ? SoundEvents.LIGHTNING_BOLT_THUNDER : SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, bolt ? 0.5F : 1.0F, bolt ? 1.6F : 0.6F);
        level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.0D, p.getZ(), 80, 0.6D, 0.9D, 0.6D, 1.0D);
        level.sendParticles(bolt ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(),
                bolt ? 60 : 20, 0.4D, 0.6D, 0.4D, bolt ? 0.4D : 0.05D);
        if (anti) TimeMagic.set(p, TimeMagic.get(p).withBlackEnergy(AntimagicConfig.ANTI_MAX_ENERGY.get()));   // a Energia Negra começa cheia
        p.sendSystemMessage(Component.translatable("msg.chrono_bubble.awakened_" + magic).withStyle(bolt ? ChatFormatting.YELLOW : Magic.LIGHT.equals(magic) ? ChatFormatting.GOLD
                : Magic.STAR.equals(magic) ? ChatFormatting.LIGHT_PURPLE : spatial ? ChatFormatting.DARK_AQUA : anti ? ChatFormatting.DARK_RED : ChatFormatting.AQUA));
        p.sendSystemMessage(Component.translatable("msg.chrono_bubble.awakened_hint").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.chrono_bubble." + magic + "_grimoire.desc").withStyle(ChatFormatting.GRAY));
        if (Magic.ANTIMAGIC.equals(magic)) builder.accept(Component.translatable("item.chrono_bubble.antimagic_grimoire.warning").withStyle(ChatFormatting.RED));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
