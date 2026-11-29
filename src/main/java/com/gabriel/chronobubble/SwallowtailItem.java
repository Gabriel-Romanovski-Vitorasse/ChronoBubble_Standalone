package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;

/**
 * Swallowtail: artefato que armazena Time (veio do ChronoBubble 1.16.5). Clique direito guarda Time nele; Shift + clique
 * direito devolve. O Time guardado é o que paga a Ressurreição do Tempo ({@link TimeResurrection}).
 */
public class SwallowtailItem extends Item {
    public SwallowtailItem(Item.Properties properties) {
        super(properties);
    }

    public static int stored(ItemStack stack) {
        Integer v = stack.get(ChronoBubble.STORED_TIME.get());
        return v == null ? 0 : v;
    }

    public static void setStored(ItemStack stack, int value) {
        int cap = Config.SWALLOW_CAPACITY.get();
        int v = Math.max(0, Math.min(cap, value));
        stack.set(ChronoBubble.STORED_TIME.get(), v);
        // o modelo do item muda conforme enche (items/swallowtail.json lê este número)
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(v / (float) Math.max(1, cap)), List.of(), List.of(), List.of()));
    }

    /** Soma do Time guardado em todas as Swallowtails que o jogador carrega (inventário, armadura e mão secundária). */
    public static int totalStored(Player p) {
        int total = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof SwallowtailItem) total += stored(s);
        }
        return total;
    }

    /** Esvazia todas as Swallowtails do jogador e devolve quanto Time havia. */
    public static int drainAll(Player p) {
        int total = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!(s.getItem() instanceof SwallowtailItem) || stored(s) <= 0) continue;
            total += stored(s);
            setStored(s, 0);
        }
        return total;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        if (!TimeMagic.awakened(p)) {
            bar(p, ChatFormatting.GRAY, "not_awakened");
            return InteractionResult.FAIL;
        }
        int cap = Config.SWALLOW_CAPACITY.get(), step = Config.SWALLOW_TRANSFER.get();
        int have = stored(stack);
        TimeData d = TimeMagic.get(p);
        boolean withdraw = p.isShiftKeyDown();
        int amount = withdraw ? Math.min(step, Math.min(have, Config.MAX_TIME.get() - d.time()))
                : Math.min(step, Math.min(d.time(), cap - have));
        if (amount <= 0) {
            bar(p, ChatFormatting.GRAY, withdraw ? (have <= 0 ? "swallow_empty" : "swallow_player_full")
                    : (have >= cap ? "swallow_full" : "swallow_no_time"));
            return InteractionResult.FAIL;
        }
        setStored(stack, have + (withdraw ? -amount : amount));
        TimeMagic.set(p, d.withTime(d.time() + (withdraw ? amount : -amount)));
        p.getCooldowns().addCooldown(stack, 4);
        bar(p, withdraw ? ChatFormatting.GREEN : ChatFormatting.AQUA, withdraw ? "swallow_withdraw" : "swallow_deposit",
                stored(stack), cap, amount);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.7F, withdraw ? 1.5F : 0.8F);
        ((ServerLevel) level).sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.2D, p.getZ(), 12, 0.4D, 0.4D, 0.4D, 0.5D);
        return InteractionResult.SUCCESS;
    }

    private static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("msg.chrono_bubble.swallow_tip_stored", stored(stack), Config.SWALLOW_CAPACITY.get()).withStyle(ChatFormatting.AQUA));
        builder.accept(Component.translatable("msg.chrono_bubble.swallow_tip_deposit", Config.SWALLOW_TRANSFER.get()).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("msg.chrono_bubble.swallow_tip_withdraw", Config.SWALLOW_TRANSFER.get()).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("msg.chrono_bubble.swallow_tip_resurrection", Config.RESURRECTION_MIN_TIME.get()).withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stored(stack) >= Config.RESURRECTION_MIN_TIME.get();
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stored(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * stored(stack) / Math.max(1, Config.SWALLOW_CAPACITY.get()));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return stored(stack) >= Config.RESURRECTION_MIN_TIME.get() ? 0xFFD98A : 0x4FD0FF;
    }
}
