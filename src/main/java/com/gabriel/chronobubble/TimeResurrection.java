package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Ressurreição do Tempo: quem despertou a magia e morre carregando Swallowtails com pelo menos 1500 de Time guardado
 * (config {@code resurrection.min_time}) volta no lugar. Gasta TODO o Time guardado nas Swallowtails. O tempo do corpo
 * volta para antes do golpe: vida cheia, efeitos ruins e fogo somem, e por um instante o jogador fica protegido.
 * O /kill e o vazio (dano que ignora invulnerabilidade) continuam matando.
 */
final class TimeResurrection {
    private TimeResurrection() {
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOW, TimeResurrection::onDeath);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !TimeConfig.RESURRECTION_ENABLED.get()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !TimeMagic.awakened(p)) return;
        int stored = SwallowtailItem.totalStored(p);
        if (stored < TimeConfig.RESURRECTION_MIN_TIME.get()) return;
        event.setCanceled(true);
        int used = SwallowtailItem.drainAll(p);
        p.setHealth(p.getMaxHealth());
        p.removeAllEffects();
        p.clearFire();
        p.setRemainingFireTicks(0);
        p.fallDistance = 0.0F;
        int secs = TimeConfig.RESURRECTION_PROTECTION_SECONDS.get();
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, secs * 20, 4));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, secs * 20, 1));
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, secs * 20, 0));

        ServerLevel level = (ServerLevel) p.level();
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ChronoBubble.STASIS_END.get(), SoundSource.PLAYERS, 1.4F, 0.6F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6F, 1.4F);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 60, 0.6D, 1.0D, 0.6D, 0.08D);
        level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.0D, p.getZ(), 120, 0.8D, 1.0D, 0.8D, 1.2D);
        // a bolha-fantasma que se parte (a mesma do Time Hop), em volta de quem voltou
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Ghost(p.getX(), p.getY() + p.getBbHeight() * 0.5D, p.getZ(), 1.4F));
        p.sendSystemMessage(Component.translatable("msg.chrono_bubble.resurrected", used).withStyle(ChatFormatting.GOLD));
    }
}
