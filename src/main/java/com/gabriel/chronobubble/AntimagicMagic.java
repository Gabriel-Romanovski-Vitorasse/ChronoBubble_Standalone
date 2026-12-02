package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Antimagia (o Grimório Negro de cinco folhas). Quem tem não tem mana nem outra magia: no lugar, a Energia Negra
 * (guardada em {@link TimeData#charge()}), que enche lutando e cai devagar parado. Etapa 1:
 * <ul>
 *   <li>teclas 1 a 4: a espada daquele slot sai do grimório para a mão (apertar de novo guarda); trocar de espada
 *   guarda a outra. As variações com Shift e Alt de cada espada vêm na etapa 2;</li>
 *   <li>tecla 5: Modo Negro (liga/desliga): força, velocidade e pulo, gastando Energia Negra por segundo.</li>
 * </ul>
 */
public final class AntimagicMagic {
    public static final int SLAYER = 0, DWELLER = 1, DESTROYER = 2, SLASHER = 3, BLACK_FORM = 4;
    /** Nomes das magias (ícones e textos), na ordem dos slots. */
    public static final String[] NAMES = { "demon_slayer", "demon_dweller", "demon_destroyer", "demon_slasher", "black_form" };
    /** Último tick de combate de cada mago (para a Energia Negra começar a cair). */
    private static final Map<UUID, Long> LAST_FIGHT = new HashMap<>();
    /** Quem está no Modo Negro. */
    private static final Set<UUID> BLACK = new HashSet<>();
    private static final DustParticleOptions DARK = new DustParticleOptions(0x1A1420, 1.4F);

    private AntimagicMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener(AntimagicMagic::onDamage);
        bus.addListener(AntimagicMagic::onDemonHit);
        AntimagicArts.register(bus);
        bus.addListener((ItemTossEvent e) -> {                       // jogada no chão, volta para o grimório
            if (e.getEntity().getItem().getItem() instanceof AntimagicSwordItem) e.getEntity().discard();
        });
    }

    public static boolean has(net.minecraft.world.entity.player.Player p) {
        return TimeMagic.antimagic(p);
    }

    static Supplier<? extends Item> swordItem(int sword) {
        return switch (sword) {
            case SLAYER -> ChronoBubble.DEMON_SLAYER_SWORD;
            case DWELLER -> ChronoBubble.DEMON_DWELLER_SWORD;
            case DESTROYER -> ChronoBubble.DEMON_DESTROYER_SWORD;
            default -> ChronoBubble.DEMON_SLASHER_KATANA;
        };
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        if (spell == BLACK_FORM) {
            toggleBlackForm(p);
            return;
        }
        if (mode != Payloads.NORMAL) {
            AntimagicArts.cast(p, spell, mode == Payloads.ALT);
            return;
        }
        summon(p, spell);
    }

    // ---------------------------------------------------------------- espadas

    /** Tira a espada do grimório para a mão (ou guarda, se ela já está na mão). */
    private static void summon(ServerPlayer p, int sword) {
        Item item = swordItem(sword).get();
        ItemStack held = p.getMainHandItem();
        ServerLevel level = (ServerLevel) p.level();
        if (held.is(item)) {                                         // a mesma espada: guarda
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1.0D, p.getZ(), 15, 0.3D, 0.5D, 0.3D, 0.02D);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.8F, 0.6F);
            return;
        }
        Inventory inv = p.getInventory();
        boolean swap = held.getItem() instanceof AntimagicSwordItem;
        if (!held.isEmpty() && !swap && inv.getFreeSlot() < 0) {
            bar(p, ChatFormatting.GRAY, "antimagic_hands_full");
            return;
        }
        clearSwords(p);                                              // só uma espada fora do grimório por vez
        held = p.getMainHandItem();
        if (!held.isEmpty()) inv.add(held.copyAndClear());           // o que estava na mão vai para a mochila
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        level.sendParticles(DARK, p.getX(), p.getY() + 1.1D, p.getZ(), 30, 0.35D, 0.5D, 0.35D, 0.0D);
        level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.1D, p.getZ(), 8, 0.3D, 0.4D, 0.3D, 0.02D);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.3F, 0.5F);
        bar(p, ChatFormatting.DARK_RED, "antimagic_sword_" + NAMES[sword]);
    }

    /** Garante a espada na mão (tira do grimório se precisar). Devolve false se não deu (mochila cheia). */
    static boolean ensureHeld(ServerPlayer p, int sword) {
        Item item = swordItem(sword).get();
        if (!p.getMainHandItem().is(item)) summon(p, sword);
        return p.getMainHandItem().is(item);
    }

    /** Some com todas as espadas da Antimagia do inventário (e do cursor). */
    static void clearSwords(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof AntimagicSwordItem) inv.setItem(i, ItemStack.EMPTY);
        }
        if (p.containerMenu.getCarried().getItem() instanceof AntimagicSwordItem) p.containerMenu.setCarried(ItemStack.EMPTY);
    }

    // ---------------------------------------------------------------- Energia Negra

    static int energy(net.minecraft.world.entity.player.Player p) {
        return TimeMagic.get(p).charge();
    }

    static void addEnergy(ServerPlayer p, int amount) {
        TimeData d = TimeMagic.get(p);
        int max = Config.ANTI_MAX_ENERGY.get();
        int now = Math.max(0, Math.min(max, d.charge() + amount));
        if (now != d.charge()) TimeMagic.set(p, d.withCharge(now));
    }

    /** Golpes dados com uma espada da Antimagia e golpes recebidos enchem a Energia Negra. */
    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getSource().getEntity() instanceof ServerPlayer p && has(p) && p.getMainHandItem().getItem() instanceof AntimagicSwordItem
                && event.getSource().getDirectEntity() == p) {
            addEnergy(p, Config.ANTI_HIT_GAIN.get());
            LAST_FIGHT.put(p.getUUID(), p.level().getGameTime());
            // o golpe corta a magia do alvo (efeitos, sustentados, golens) e o que estiver colado nele (zona, forma de luz...)
            var target = event.getEntity();
            Negation.area((ServerLevel) p.level(), target.position().add(0, target.getBbHeight() * 0.5D, 0), 1.2D, p);
        }
        if (event.getEntity() instanceof ServerPlayer p && has(p) && event.getHealthDamage() > 0.0F) {
            addEnergy(p, Config.ANTI_HURT_GAIN.get());
            LAST_FIGHT.put(p.getUUID(), p.level().getGameTime());
        }
    }

    /** Seres "demoníacos" (Nether, End e, depois, os demônios do mod): as espadas da Antimagia batem mais forte neles. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> DEMONIC =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, ChronoBubble.id("demonic"));
    /** Chefes demoníacos: o bônus é menor (senão caem rápido demais). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> DEMONIC_BOSS =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, ChronoBubble.id("demonic_boss"));

    /** Golpe de espada da Antimagia num ser demoníaco: dano multiplicado (o dobro; chefes, 1,5x). Jogadores não contam. */
    private static void onDemonHit(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || event.getSource().getDirectEntity() != p) return;
        if (!(p.getMainHandItem().getItem() instanceof AntimagicSwordItem)) return;
        var type = event.getEntity().getType().builtInRegistryHolder();
        if (!type.is(DEMONIC)) return;
        float mult = Config.f(type.is(DEMONIC_BOSS) ? Config.ANTI_BOSS_MULTIPLIER : Config.ANTI_DEMON_MULTIPLIER);
        event.setAmount(event.getAmount() * mult);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.DAMAGE_INDICATOR, event.getEntity().getX(),
                event.getEntity().getY() + event.getEntity().getBbHeight() * 0.6D, event.getEntity().getZ(), 3, 0.2D, 0.2D, 0.2D, 0.1D);
    }

    // ---------------------------------------------------------------- Modo Negro

    private static void toggleBlackForm(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (BLACK.remove(p.getUUID())) {
            blackFormOff(p, "antimagic_black_off");
            return;
        }
        if (energy(p) < Config.BLACK_FORM_MIN.get() && !p.isCreative()) {
            bar(p, ChatFormatting.GRAY, "antimagic_black_low", Config.BLACK_FORM_MIN.get());
            return;
        }
        BLACK.add(p.getUUID());
        LAST_FIGHT.put(p.getUUID(), level.getGameTime());
        level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.4D, 0.8D, 0.4D, 0.08D);
        level.sendParticles(DARK, p.getX(), p.getY() + 1.0D, p.getZ(), 60, 0.5D, 0.9D, 0.5D, 0.0D);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.35F, 1.4F);
        bar(p, ChatFormatting.DARK_RED, "antimagic_black_on");
    }

    private static void blackFormOff(ServerPlayer p, String message) {
        BLACK.remove(p.getUUID());
        p.removeEffect(MobEffects.STRENGTH);
        p.removeEffect(MobEffects.SPEED);
        p.removeEffect(MobEffects.JUMP_BOOST);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1.0D, p.getZ(), 25, 0.4D, 0.7D, 0.4D, 0.03D);
        bar(p, ChatFormatting.GRAY, message);
    }

    public static boolean blackForm(net.minecraft.world.entity.player.Player p) {
        return BLACK.contains(p.getUUID());
    }

    static void tick(MinecraftServer server) {
        AntimagicArts.tick(server);
        long t = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!has(p)) {
                if (BLACK.contains(p.getUUID())) blackFormOff(p, "antimagic_black_off");
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            if (BLACK.contains(p.getUUID())) {
                if (t % 4 == 0) {                                             // aura negra
                    level.sendParticles(DARK, p.getX(), p.getY() + 1.0D, p.getZ(), 4, 0.35D, 0.7D, 0.35D, 0.0D);
                    if (t % 8 == 0) level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.6D, p.getZ(), 1, 0.3D, 0.3D, 0.3D, 0.0D);
                }
                if (t % 20 == 0) {
                    p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 40, Config.BLACK_FORM_STRENGTH.get() - 1, false, false, true));
                    p.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, Config.BLACK_FORM_SPEED.get() - 1, false, false, true));
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 40, 0, false, false, true));
                    if (!p.isCreative()) addEnergy(p, -Config.BLACK_FORM_COST.get());
                    LAST_FIGHT.put(p.getUUID(), level.getGameTime());
                    if (energy(p) <= 0 && !p.isCreative()) blackFormOff(p, "antimagic_black_empty");
                }
                continue;
            }
            if (t % 20 == 0) {                                                // parado, a Energia Negra cai devagar
                long last = LAST_FIGHT.getOrDefault(p.getUUID(), 0L);
                if (level.getGameTime() - last > Config.ANTI_IDLE_SECONDS.get() * 20L) addEnergy(p, -Config.ANTI_DECAY.get());
            }
        }
    }

    static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    static void forget(UUID player) {
        AntimagicArts.forget(player);
        LAST_FIGHT.remove(player);
        BLACK.remove(player);
    }

    static void clear() {
        AntimagicArts.clear();
        LAST_FIGHT.clear();
        BLACK.clear();
    }
}
