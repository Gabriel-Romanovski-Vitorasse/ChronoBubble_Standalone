package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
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
import net.minecraft.world.phys.Vec3;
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
    /** Aviso para o cliente desenhar a Forma Negra ({@link Payloads.Aura}). */
    public static final int AURA_BLACK_FORM = 10, AURA_UNION = 11;
    /** Quem está na Forma União (as 4 espadas, asas e voo). */
    private static final Set<UUID> UNION = new HashSet<>();
    private static final net.minecraft.resources.Identifier UNION_FLIGHT = ChronoBubble.id("union_flight");
    /** Nomes das magias (ícones e textos), na ordem dos slots. */
    public static final String[] NAMES = { "demon_slayer", "demon_dweller", "demon_destroyer", "demon_slasher", "black_form" };
    /** Último tick de combate de cada mago (para a Energia Negra começar a cair). */
    private static final Map<UUID, Long> LAST_FIGHT = new HashMap<>();
    /** Quem está no Modo Negro. */
    private static final Set<UUID> BLACK = new HashSet<>();
    private static final DustParticleOptions DARK = new DustParticleOptions(0x1A1420, 0.8F);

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
            if (mode == Payloads.SHIFT) toggleUnion(p);
            else toggleBlackForm(p);
            return;
        }
        if (mode != Payloads.NORMAL) {
            AntimagicArts.cast(p, spell, mode == Payloads.ALT);
            return;
        }
        summon(p, spell);
    }

    // ---------------------------------------------------------------- espadas

    /** Espadas saindo do grimório (a animação): quem, qual espada e em que tick ela chega na mão. */
    private static final Map<UUID, long[]> DRAWS = new HashMap<>();
    /** Quanto dura a animação de puxar a espada do grimório (o cliente usa o mesmo número). */
    public static final int DRAW_TICKS = 14;

    /**
     * Tecla da espada: se ela já está na mão, guarda; se está na mão esquerda (Forma Negra), troca de mão; senão, o
     * Grimório Negro aparece aberto na frente e a espada sai de dentro dele (a animação), indo para a mão no fim.
     */
    private static void summon(ServerPlayer p, int sword) {
        Item item = swordItem(sword).get();
        ServerLevel level = (ServerLevel) p.level();
        if (p.getMainHandItem().is(item)) {                          // a mesma espada: guarda
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1.0D, p.getZ(), 15, 0.3D, 0.5D, 0.3D, 0.02D);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.8F, 0.6F);
            return;
        }
        if (p.getOffhandItem().is(item)) {                           // na mão esquerda: troca de mão
            ItemStack main = p.getMainHandItem().copy();
            p.setItemInHand(InteractionHand.MAIN_HAND, p.getOffhandItem().copy());
            p.setItemInHand(InteractionHand.OFF_HAND, main.getItem() instanceof AntimagicSwordItem ? main : ItemStack.EMPTY);
            if (!main.isEmpty() && !(main.getItem() instanceof AntimagicSwordItem)) p.getInventory().add(main);
            return;
        }
        if (DRAWS.containsKey(p.getUUID())) return;                  // já tem uma saindo
        if (!roomFor(p)) {
            Messages.bar(p, ChatFormatting.GRAY, "antimagic_hands_full");
            return;
        }
        DRAWS.put(p.getUUID(), new long[] { sword, level.getGameTime() + DRAW_TICKS });
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.SwordDraw(p.getId(), sword));
        Vec3 book = bookPos(p);
        for (int i = 0; i < 12; i++) {                                // círculo vermelho em volta do livro (só para os outros)
            double a = Math.PI * 2 * i / 12;
            others(level, p, RED_RING, book.x + Math.cos(a) * 0.6D, book.y - 0.2D, book.z + Math.sin(a) * 0.6D, 1, 0, 0, 0, 0);
        }
        level.playSound(null, book.x, book.y, book.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.6F);
        level.playSound(null, book.x, book.y, book.z, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.3F, 0.5F);
    }

    private static final DustParticleOptions RED_RING = new DustParticleOptions(0xB01828, 0.6F);

    /** Onde o livro aparece: no chão, um pouco à frente (o cliente faz a mesma conta). */
    public static Vec3 bookPos(net.minecraft.world.entity.Entity p) {
        double yaw = Math.toRadians(p instanceof net.minecraft.world.entity.LivingEntity l ? l.yBodyRot : p.getYRot());
        return p.position().add(-Math.sin(yaw) * DRAW_FRONT, Config.GRIMOIRE_HEIGHT.get(), Math.cos(yaw) * DRAW_FRONT);
    }

    /** Distância do grimório na frente do mago enquanto a espada sai dele (blocos). */
    public static final double DRAW_FRONT = 1.0D;

    /** Cabe a espada? (a mão livre, outra espada para trocar, a Forma Negra ou espaço na mochila para o que está na mão) */
    private static boolean roomFor(ServerPlayer p) {
        ItemStack held = p.getMainHandItem();
        return held.isEmpty() || held.getItem() instanceof AntimagicSwordItem || p.getInventory().getFreeSlot() >= 0;
    }

    /**
     * A espada chega na mão. Fora da Forma Negra, só uma fica fora do grimório; na Forma Negra, a que estava na mão
     * direita passa para a esquerda (duas espadas).
     */
    private static void place(ServerPlayer p, int sword) {
        Item item = swordItem(sword).get();
        ServerLevel level = (ServerLevel) p.level();
        ItemStack held = p.getMainHandItem();
        if (!roomFor(p)) {
            Messages.bar(p, ChatFormatting.GRAY, "antimagic_hands_full");
            return;
        }
        boolean dual = blackForm(p) && held.getItem() instanceof AntimagicSwordItem && !held.is(item);
        if (dual) {
            ItemStack off = p.getOffhandItem();
            if (!off.isEmpty() && !(off.getItem() instanceof AntimagicSwordItem)) {
                if (p.getInventory().getFreeSlot() < 0) {
                    Messages.bar(p, ChatFormatting.GRAY, "antimagic_hands_full");
                    return;
                }
                p.getInventory().add(off.copyAndClear());
            }
            p.setItemInHand(InteractionHand.OFF_HAND, held.copy());
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        } else {
            clearSwords(p);                                          // só uma espada fora do grimório por vez
            held = p.getMainHandItem();
            if (!held.isEmpty()) p.getInventory().add(held.copyAndClear());   // o que estava na mão vai para a mochila
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        }
        others(level, p, DARK, p.getX(), p.getY() + 1.1D, p.getZ(), 6, 0.3D, 0.4D, 0.3D, 0.0D);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
        Messages.bar(p, ChatFormatting.DARK_RED, "antimagic_sword_" + NAMES[sword]);
    }

    /** Golpes de combo: o último golpe de cada mão e se o golpe que está chegando é o da mão esquerda. */
    private static final Map<UUID, Long> LAST_MAIN = new HashMap<>(), LAST_OFF = new HashMap<>();
    private static final Set<UUID> OFFHAND_HIT = new HashSet<>();

    /** Golpe da mão esquerda (clique direito na Forma Negra): acerta quem está na mira, no alcance normal. */
    static void offhandAttack(ServerPlayer p, AntimagicSwordItem sword) {
        if (!blackForm(p) && !p.isCreative()) return;
        var target = TimeRot.targetInSight(p, p.entityInteractionRange());
        if (target == null || target instanceof net.minecraft.world.entity.player.Player victim && !p.canHarmPlayer(victim)
                || target instanceof net.minecraft.world.entity.OwnableEntity pet && p.equals(pet.getOwner())) return;
        ServerLevel level = (ServerLevel) p.level();
        target.damageCooldownTime = 0;                              // senão o golpe logo depois do da direita não conta
        OFFHAND_HIT.add(p.getUUID());
        target.hurtServer(level, p.damageSources().playerAttack(p), (float) (sword.damage + 1.0D));
        OFFHAND_HIT.remove(p.getUUID());
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 0.9F);
    }

    /** Garante a espada numa das mãos (para os golpes especiais: sem animação). Devolve false se não deu. */
    static boolean ensureHeld(ServerPlayer p, int sword) {
        Item item = swordItem(sword).get();
        if (holds(p, item)) return true;
        DRAWS.remove(p.getUUID());
        place(p, sword);
        return holds(p, item);
    }

    /** Está com essa espada numa das mãos? */
    static boolean holds(net.minecraft.world.entity.player.Player p, Item item) {
        return p.getMainHandItem().is(item) || p.getOffhandItem().is(item);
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
        return TimeMagic.get(p).blackEnergy();
    }

    /** Está com a Energia Negra cheia? */
    public static boolean full(ServerPlayer p) {
        return energy(p) >= AntimagicConfig.ANTI_MAX_ENERGY.get();
    }

    /** Lutou (bateu, apanhou ou ficou na Forma Negra) nos últimos {@code ticks}? */
    public static boolean fought(ServerPlayer p, int ticks) {
        return p.level().getGameTime() - LAST_FIGHT.getOrDefault(p.getUUID(), AntimagicRules.NEVER) < ticks;
    }

    static void addEnergy(ServerPlayer p, int amount) {
        TimeData d = TimeMagic.get(p);
        int max = AntimagicConfig.ANTI_MAX_ENERGY.get();
        int now = AntimagicRules.clampEnergy(d.blackEnergy(), amount, max);
        if (now != d.blackEnergy()) TimeMagic.set(p, d.withBlackEnergy(now));
    }

    /** Golpes dados com uma espada da Antimagia e golpes recebidos enchem a Energia Negra. */
    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getSource().getEntity() instanceof ServerPlayer p && has(p) && p.getMainHandItem().getItem() instanceof AntimagicSwordItem
                && event.getSource().getDirectEntity() == p) {
            addEnergy(p, AntimagicConfig.ANTI_HIT_GAIN.get());
            LAST_FIGHT.put(p.getUUID(), p.level().getGameTime());
            // o golpe corta a magia do alvo (efeitos, sustentados, golens) e o que estiver colado nele (zona, forma de luz...)
            var target = event.getEntity();
            Negation.area((ServerLevel) p.level(), target.position().add(0, target.getBbHeight() * 0.5D, 0), 1.2D, p);
        }
        if (event.getEntity() instanceof ServerPlayer p && has(p) && event.getHealthDamage() > 0.0F) {
            addEnergy(p, AntimagicConfig.ANTI_HURT_GAIN.get());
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
        // combo: alternar as mãos (direita depois da esquerda, ou o contrário) em pouco tempo dá dano a mais
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) {
            long now = p.level().getGameTime();
            boolean offhand = OFFHAND_HIT.remove(p.getUUID());
            long last = offhand ? LAST_MAIN.getOrDefault(p.getUUID(), AntimagicRules.NEVER)
                    : LAST_OFF.getOrDefault(p.getUUID(), AntimagicRules.NEVER);
            (offhand ? LAST_OFF : LAST_MAIN).put(p.getUUID(), now);
            if (AntimagicRules.isCombo(blackForm(p), now, last, AntimagicConfig.COMBO_WINDOW.get())) {
                event.setAmount(event.getAmount() * AntimagicRules.comboMultiplier(Config.f(AntimagicConfig.COMBO_BONUS)));
                var t = event.getEntity();
                ((ServerLevel) p.level()).sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY() + t.getBbHeight() * 0.7D, t.getZ(), 1, 0, 0, 0, 0);
                ((ServerLevel) p.level()).sendParticles(RED_RING, t.getX(), t.getY() + t.getBbHeight() * 0.6D, t.getZ(), 3, 0.25D, 0.25D, 0.25D, 0.0D);
            }
        }
        var type = event.getEntity().getType().builtInRegistryHolder();
        if (!type.is(DEMONIC)) return;
        float mult = AntimagicRules.demonMultiplier(true, type.is(DEMONIC_BOSS),
                Config.f(AntimagicConfig.ANTI_DEMON_MULTIPLIER), Config.f(AntimagicConfig.ANTI_BOSS_MULTIPLIER));
        event.setAmount(event.getAmount() * mult);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.DAMAGE_INDICATOR, event.getEntity().getX(),
                event.getEntity().getY() + event.getEntity().getBbHeight() * 0.6D, event.getEntity().getZ(), 3, 0.2D, 0.2D, 0.2D, 0.1D);
    }

    // ---------------------------------------------------------------- Modo Negro

    private static void toggleBlackForm(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (UNION.contains(p.getUUID())) {                           // da União volta direto ao normal
            unionOff(p, "antimagic_union_off");
            return;
        }
        if (BLACK.remove(p.getUUID())) {
            blackFormOff(p, "antimagic_black_off");
            return;
        }
        if (energy(p) < AntimagicConfig.BLACK_FORM_MIN.get() && !p.isCreative()) {
            Messages.bar(p, ChatFormatting.GRAY, "antimagic_black_low", AntimagicConfig.BLACK_FORM_MIN.get());
            return;
        }
        BLACK.add(p.getUUID());
        aura(p, true);
        LAST_FIGHT.put(p.getUUID(), level.getGameTime());
        others(level, p, ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.0D, p.getZ(), 12, 0.4D, 0.8D, 0.4D, 0.05D);
        level.sendParticles(DARK, p.getX(), p.getY() + 1.0D, p.getZ(), 16, 0.6D, 0.9D, 0.6D, 0.0D);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.35F, 1.4F);
        Messages.bar(p, ChatFormatting.DARK_RED, "antimagic_black_on");
    }

    private static void blackFormOff(ServerPlayer p, String message) {
        BLACK.remove(p.getUUID());
        aura(p, false);
        p.removeEffect(MobEffects.STRENGTH);
        p.removeEffect(MobEffects.SPEED);
        p.removeEffect(MobEffects.JUMP_BOOST);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1.0D, p.getZ(), 8, 0.4D, 0.7D, 0.4D, 0.02D);
        Messages.bar(p, ChatFormatting.GRAY, message);
    }

    private static void aura(ServerPlayer p, boolean on) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Aura(p.getId(), AURA_BLACK_FORM, on));
    }

    /** Quem começa a ver este jogador fica sabendo se ele está na Forma Negra. */
    static void sendState(ServerPlayer viewer, net.minecraft.world.entity.Entity target) {
        if (UNION.contains(target.getUUID())) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(target.getId(), AURA_UNION, true));
        }
        if (BLACK.contains(target.getUUID())) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(target.getId(), AURA_BLACK_FORM, true));
        }
    }

    /** Na Forma Negra ou na União (as duas deixam ter uma espada em cada mão). */
    public static boolean blackForm(net.minecraft.world.entity.player.Player p) {
        return BLACK.contains(p.getUUID()) || UNION.contains(p.getUUID());
    }

    public static boolean union(net.minecraft.world.entity.player.Player p) {
        return UNION.contains(p.getUUID());
    }

    // ---------------------------------------------------------------- Forma União

    private static void toggleUnion(ServerPlayer p) {
        if (UNION.contains(p.getUUID())) {
            unionOff(p, "antimagic_union_off");
            return;
        }
        if (!Boolean.TRUE.equals(p.getData(ChronoBubble.DEVIL_CONTRACT))) {
            com.gabriel.chronobubble.contract.GrimoireDuel.press(p);         // sem o contrato, é o demônio que responde
            return;
        }
        if (energy(p) < AntimagicConfig.UNION_MIN.get() && !p.isCreative()) {
            Messages.bar(p, ChatFormatting.GRAY, "antimagic_black_low", AntimagicConfig.UNION_MIN.get());
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        if (BLACK.remove(p.getUUID())) aura(p, false);              // a Forma Negra vira União
        UNION.add(p.getUUID());
        LAST_FIGHT.put(p.getUUID(), level.getGameTime());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Aura(p.getId(), AURA_UNION, true));
        setFlight(p, true);
        others(level, p, ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.0D, p.getZ(), 20, 0.6D, 1.0D, 0.6D, 0.08D);
        level.sendParticles(DARK, p.getX(), p.getY() + 1.0D, p.getZ(), 24, 1.0D, 1.0D, 1.0D, 0.0D);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5F, 0.9F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.0F, 0.7F);
        Messages.bar(p, ChatFormatting.DARK_RED, "antimagic_union_on");
    }

    private static void unionOff(ServerPlayer p, String message) {
        UNION.remove(p.getUUID());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Aura(p.getId(), AURA_UNION, false));
        setFlight(p, false);
        p.removeEffect(MobEffects.STRENGTH);
        p.removeEffect(MobEffects.SPEED);
        p.removeEffect(MobEffects.JUMP_BOOST);
        p.removeEffect(MobEffects.RESISTANCE);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1.0D, p.getZ(), 10, 0.5D, 0.8D, 0.5D, 0.02D);
        Messages.bar(p, ChatFormatting.GRAY, message);
    }

    private static void setFlight(ServerPlayer p, boolean on) {
        var inst = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT);
        if (inst == null) return;
        boolean has = inst.hasModifier(UNION_FLIGHT);
        if (on && !has) {
            inst.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(UNION_FLIGHT, 1.0D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        } else if (!on && has) {
            inst.removeModifier(UNION_FLIGHT);
            if (!p.isCreative() && !p.isSpectator() && p.getAbilities().flying) {
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            }
        }
    }

    /** As espadas que não estão nas mãos (na União, elas giram em volta do mago). */
    public static java.util.List<AntimagicSwordItem> orbiting(net.minecraft.world.entity.player.Player p) {
        java.util.List<AntimagicSwordItem> out = new java.util.ArrayList<>();
        for (int s = SLAYER; s <= SLASHER; s++) {
            Item item = swordItem(s).get();
            if (!holds(p, item) && item instanceof AntimagicSwordItem sw) out.add(sw);
        }
        return out.subList(0, Math.min(2, out.size()));
    }

    /** A cada segundo na União: efeitos, custo e as espadas em órbita atacando quem está perto. */
    private static void unionTick(ServerPlayer p, long t) {
        ServerLevel level = (ServerLevel) p.level();
        if (t % 4 == 0) others(level, p, DARK, p.getX(), p.getY() + 1.0D, p.getZ(), 2, 0.6D, 0.8D, 0.6D, 0.0D);
        // as espadas em órbita desfazem projéteis mágicos que chegam perto
        for (net.minecraft.world.entity.Entity e : level.getEntities(p, p.getBoundingBox().inflate(2.5D),
                e -> e instanceof StasisOrb || e instanceof LightSword || e instanceof net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile)) {
            Negation.puff(level, e.position());
            e.discard();
            addEnergy(p, AntimagicConfig.ANTI_NEGATE_GAIN.get());
        }
        if (t % AntimagicConfig.UNION_ORBIT_INTERVAL.get() == 0) {
            double r = AntimagicConfig.UNION_ORBIT_RANGE.get();
            int i = 0;
            for (AntimagicSwordItem sw : orbiting(p)) {
                final int k = i++;
                var target = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(r),
                                e -> e != p && e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy).stream()
                        .sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).skip(k).findFirst().orElse(null);
                if (target == null) continue;
                target.hurtServer(level, p.damageSources().indirectMagic(p, p), (float) ((sw.damage + 1.0D) * AntimagicConfig.UNION_ORBIT_FRACTION.get()));
                Vec3 from = p.position().add(0, 1.2D, 0), to = target.position().add(0, target.getBbHeight() * 0.5D, 0);
                for (double d = 0; d <= 1.0D; d += 0.15D) {
                    Vec3 at = from.lerp(to, d);
                    level.sendParticles(DARK, at.x, at.y, at.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
                }
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, to.x, to.y, to.z, 1, 0, 0, 0, 0);
            }
        }
        if (t % 20 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 40, AntimagicConfig.UNION_STRENGTH.get() - 1, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, AntimagicConfig.UNION_SPEED.get() - 1, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 40, 1, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 0, false, false, true));
            if (!p.isCreative()) addEnergy(p, -AntimagicConfig.UNION_COST.get());
            if (energy(p) <= 0 && !p.isCreative()) unionOff(p, "antimagic_union_empty");
        }
    }

    static void tick(MinecraftServer server) {
        AntimagicArts.tick(server);
        if (!DRAWS.isEmpty()) {
            for (UUID id : new java.util.ArrayList<>(DRAWS.keySet())) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                long[] d = DRAWS.get(id);
                if (p == null || !has(p)) {
                    DRAWS.remove(id);
                    continue;
                }
                ServerLevel level = (ServerLevel) p.level();
                long left = d[1] - level.getGameTime();
                Vec3 book = bookPos(p);
                if (left > 0 && left % 2 == 0) {                          // fiapos negros subindo do livro
                    if (left % 4 == 0) others(level, p, RED_RING, book.x, book.y + 0.2D, book.z, 1, 0.25D, 0.1D, 0.25D, 0.0D);
                }
                if (left <= 0) {
                    DRAWS.remove(id);
                    place(p, (int) d[0]);
                }
            }
        }
        long t = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!has(p)) {
                if (BLACK.contains(p.getUUID())) blackFormOff(p, "antimagic_black_off");
                if (UNION.contains(p.getUUID())) unionOff(p, "antimagic_union_off");
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            if (UNION.contains(p.getUUID())) {
                unionTick(p, t);
                continue;
            }
            if (BLACK.contains(p.getUUID())) {
                if (t % 4 == 0) {                                             // aura negra
                    // a aura: os outros veem bem; quem está na forma vê pouco (senão ela tampa a tela)
                    others(level, p, DARK, p.getX(), p.getY() + 1.0D, p.getZ(), 2, 0.45D, 0.7D, 0.45D, 0.0D);
                    if (t % 16 == 0) level.sendParticles(p, DARK, false, false, p.getX(), p.getY() + 0.3D, p.getZ(), 1, 0.5D, 0.2D, 0.5D, 0.0D);
                }
                if (t % 20 == 0) {
                    p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 40, AntimagicConfig.BLACK_FORM_STRENGTH.get() - 1, false, false, true));
                    p.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, AntimagicConfig.BLACK_FORM_SPEED.get() - 1, false, false, true));
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 40, 0, false, false, true));
                    if (!p.isCreative()) addEnergy(p, -AntimagicConfig.BLACK_FORM_COST.get());
                    LAST_FIGHT.put(p.getUUID(), level.getGameTime());
                    if (energy(p) <= 0 && !p.isCreative()) blackFormOff(p, "antimagic_black_empty");
                }
                continue;
            }
            if (t % 20 == 0) addEnergy(p, AntimagicConfig.ANTI_REGEN.get());           // fora da Forma Negra, a energia volta sozinha
        }
    }

    /** Partículas para todo mundo perto, menos {@code self} (efeitos colados no corpo dele, que tampariam a tela). */
    static void others(ServerLevel level, ServerPlayer self, net.minecraft.core.particles.ParticleOptions opt, double x, double y, double z,
                       int count, double dx, double dy, double dz, double speed) {
        for (ServerPlayer o : level.players()) {
            if (o != self && o.distanceToSqr(x, y, z) < 64 * 64) level.sendParticles(o, opt, false, false, x, y, z, count, dx, dy, dz, speed);
        }
    }

    static void forget(UUID player) {
        UNION.remove(player);
        DRAWS.remove(player);
        AntimagicArts.forget(player);
        LAST_FIGHT.remove(player);
        BLACK.remove(player);
    }

    static void clear() {
        UNION.clear();
        DRAWS.clear();
        AntimagicArts.clear();
        LAST_FIGHT.clear();
        BLACK.clear();
    }
}
