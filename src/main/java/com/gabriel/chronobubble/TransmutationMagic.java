package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Magia da transmutação. Slot 1: <b>Feitiço do Sapo</b> — o alvo na mira vira sapo por um tempo.
 * <ul>
 *   <li>Mobs: o mob é salvo inteiro e trocado por um sapo de verdade, que guarda os dados dele ({@link FrogHex}). Quando
 *   o tempo acaba, o mob volta igual (vida, nome, equipamento). Se o sapo morrer, o mob morreu junto. Chefes são imunes.</li>
 *   <li>Jogadores: ganham a Forma de Sapo ({@link FrogFormEffect}): encolhem, ficam lentos, pulam alto e são desenhados
 *   como sapo; não atacam, não quebram blocos, não usam itens nem lançam magias. Leite tira. Respeita o PvP.</li>
 * </ul>
 * As outras transformações (slots 2 a 5) ficam para depois.
 */
public final class TransmutationMagic {
    public static final int FROG_HEX = 0;
    private static final Map<UUID, Long> READY = new HashMap<>();

    private TransmutationMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener(TransmutationMagic::onEntityTick);
        bus.addListener(TransmutationMagic::onEffectAdded);
        bus.addListener(TransmutationMagic::onEffectExpired);
        bus.addListener(TransmutationMagic::onEffectRemoved);
        bus.addListener(TransmutationMagic::onStartTracking);
        // sapo não ataca, não quebra, não usa itens
        bus.addListener((AttackEntityEvent e) -> {
            if (isFrog(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (isFrog(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (isFrog(e.getEntity()) && !e.getItemStack().is(net.minecraft.world.item.Items.MILK_BUCKET)) e.setCanceled(true);
        });
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (isFrog(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (isFrog(e.getEntity())) e.setCanceled(true);
        });
    }

    static boolean isFrog(Player p) {
        return p.hasEffect(ChronoBubble.FROG_FORM);
    }

    private static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        if (spell != FROG_HEX) {
            bar(p, ChatFormatting.GRAY, "transmutation_soon");
            return;
        }
        long now = p.level().getGameTime();
        Long ready = READY.get(p.getUUID());
        if (ready != null && now < ready) {
            bar(p, ChatFormatting.GRAY, "cooldown", String.format(java.util.Locale.ROOT, "%.1f", (ready - now) / 20.0D));
            return;
        }
        LivingEntity target = TimeRot.targetInSight(p, Config.HEX_RANGE.get());
        if (target == null) {
            bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        String problem = immune(p, target);
        if (problem != null) {
            bar(p, ChatFormatting.GRAY, problem);
            return;
        }
        if (!TimeMagic.canAffordCharge(p, Config.f(Config.HEX_MANA), 0)) {
            bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        TimeMagic.spendCharge(p, Config.f(Config.HEX_MANA), 0);
        READY.put(p.getUUID(), now + Config.HEX_COOLDOWN.get());
        Payloads.cooldown(p, FROG_HEX, Config.HEX_COOLDOWN.get());
        beam(p, target);
        hex(p, target);
        bar(p, ChatFormatting.GREEN, "frog_hit", target.getDisplayName());
    }

    /** Transforma em sapo (jogador: Forma de Sapo; mob: troca por um sapo). Usado pelo feiti\u00e7o e pelo comando. */
    static boolean hex(@org.jspecify.annotations.Nullable Entity caster, LivingEntity target) {
        if (target instanceof Frog || target.hasEffect(ChronoBubble.FROG_FORM)) return false;
        if (target instanceof ServerPlayer victim) {
            victim.addEffect(new MobEffectInstance(ChronoBubble.FROG_FORM, Config.HEX_PLAYER_SECONDS.get() * 20, 0, false, false, true), caster);
            poof(victim);
            bar(victim, ChatFormatting.GREEN, "frog_you");
            return true;
        }
        if (target instanceof Mob mob && !(mob instanceof WitherBoss || mob instanceof EnderDragon || mob instanceof Warden)) {
            transform(mob);
            return true;
        }
        return false;
    }

    /** Por que este alvo não pode virar sapo (chave da mensagem), ou null se pode. */
    private static String immune(ServerPlayer caster, LivingEntity t) {
        if (t instanceof Frog || t.hasEffect(ChronoBubble.FROG_FORM)) return "frog_already";
        if (t instanceof WitherBoss || t instanceof EnderDragon || t instanceof Warden) return "frog_immune";
        if (t instanceof Player victim) {
            if (!Config.HEX_PLAYERS.get() || !caster.canHarmPlayer(victim)) return "frog_immune";
            return null;
        }
        return t instanceof Mob ? null : "frog_immune";
    }

    /** O feixe do feitiço: bolhas e brilho de bruxa da mão até o alvo, e o som de feitiço. */
    private static void beam(ServerPlayer p, LivingEntity target) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.getEyePosition().add(p.getViewVector(1.0F).scale(0.6D)).add(0, -0.25D, 0);
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.5D, 0);
        int steps = (int) Math.max(4, from.distanceTo(to) * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            level.sendParticles(i % 2 == 0 ? ParticleTypes.WITCH : ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 1, 0.03D, 0.03D, 0.03D, 0.0D);
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    /** A nuvem de fumaça e o "croac" de quando alguém vira (ou deixa de ser) sapo. */
    private static void poof(Entity e) {
        ServerLevel level = (ServerLevel) e.level();
        level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 25, 0.35D, 0.4D, 0.35D, 0.02D);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + 0.5D, e.getZ(), 12, 0.4D, 0.4D, 0.4D, 0.0D);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.FROG_AMBIENT, SoundSource.NEUTRAL, 1.2F, 1.0F);
    }

    // ---------- mobs: trocar por um sapo e depois de volta ----------

    /** Salva o mob inteiro, coloca um sapo no lugar dele (guardando o mob) e tira o mob do mundo. */
    private static void transform(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        if (!mob.saveAsPassenger(out)) return;
        CompoundTag saved = out.buildResult();
        Frog frog = EntityTypes.FROG.create(level, EntitySpawnReason.CONVERSION);
        if (frog == null) return;
        frog.snapTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), mob.getXRot());
        frog.setPersistenceRequired();
        frog.setNoGravity(mob.isNoGravity());                               // um mob que flutuava n\u00e3o vira um sapo que cai
        frog.fallDistance = 0.0F;
        if (mob.hasCustomName()) frog.setCustomName(mob.getCustomName());
        frog.setData(ChronoBubble.FROG_HEX, new FrogHex(saved, level.getGameTime() + Config.HEX_MOB_SECONDS.get() * 20L));
        mob.stopRiding();
        mob.ejectPassengers();
        poof(mob);
        mob.discard();
        level.addFreshEntity(frog);
    }

    /** O sapo de um feitiço chegou no fim do tempo: o mob original volta no lugar dele. */
    private static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Frog frog) || frog.level().isClientSide() || !frog.hasData(ChronoBubble.FROG_HEX)) return;
        FrogHex hex = frog.getData(ChronoBubble.FROG_HEX);
        ServerLevel level = (ServerLevel) frog.level();
        if (level.getGameTime() < hex.until() || hex.original().isEmpty()) return;
        Entity back = EntityType.loadEntityRecursive(hex.original(), level, new EntitySpawnRequest(EntitySpawnReason.CONVERSION, true), e -> {
            e.snapTo(frog.getX(), frog.getY(), frog.getZ(), frog.getYRot(), frog.getXRot());
            return e;
        });
        frog.removeData(ChronoBubble.FROG_HEX);
        poof(frog);
        frog.discard();
        if (back != null) level.addFreshEntity(back);
    }

    // ---------- jogadores: avisar todo mundo quem está em forma de sapo ----------

    private static void send(LivingEntity e, int ticks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, new Payloads.FrogForm(e.getId(), ticks));
    }

    private static void onEffectAdded(MobEffectEvent.Added event) {
        if (!event.getEntity().level().isClientSide() && event.getEffectInstance().getEffect().is(ChronoBubble.FROG_FORM)) {
            send(event.getEntity(), event.getEffectInstance().getDuration());
        }
    }

    private static void onEffectExpired(MobEffectEvent.Expired event) {
        var inst = event.getEffectInstance();
        if (inst != null && !event.getEntity().level().isClientSide() && inst.getEffect().is(ChronoBubble.FROG_FORM)) {
            send(event.getEntity(), 0);
            poof(event.getEntity());
        }
    }

    private static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (!event.getEntity().level().isClientSide() && event.getEffect().is(ChronoBubble.FROG_FORM)) {
            send(event.getEntity(), 0);
            poof(event.getEntity());
        }
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof LivingEntity t) {
            MobEffectInstance inst = t.getEffect(ChronoBubble.FROG_FORM);
            if (inst != null) PacketDistributor.sendToPlayer(viewer, new Payloads.FrogForm(t.getId(), inst.getDuration()));
        }
    }

    static void forget(UUID player) {
        READY.remove(player);
    }
}
