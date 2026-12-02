package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Servidor: mana e Time (regeneração), Chrono Stasis (soco armado e esfera arremessada), avisos de congelamento para
 * os clientes, IA dos mobs congelados e as ondas dos golpes na bolha.
 */
public final class ServerEvents {
    /** Jogador -> tick até quando o soco do Chrono Stasis fica armado. */
    private static final Map<UUID, Long> PUNCH_ARMED = new HashMap<>();
    private static final Map<UUID, Long> THROW_READY = new HashMap<>();
    private static final Map<Integer, Long> LAST_RIPPLE = new HashMap<>();

    private ServerEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerEvents::onPlayerTick);
        bus.addListener(ServerEvents::onStruckByLightning);
        bus.addListener(ServerEvents::onAttack);
        bus.addListener(ServerEvents::onEffectAdded);
        bus.addListener(ServerEvents::onEffectExpired);
        bus.addListener(ServerEvents::onEffectRemoved);
        bus.addListener(ServerEvents::onStartTracking);
        bus.addListener(ServerEvents::onIncomingDamage);
        bus.addListener(ServerEvents::onLogout);
        bus.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> {
            TimeRot.tick(e.getServer());
            TimeArts.tick(e.getServer());
            ChronoZone.tick(e.getServer());
            Sustain.tick(e.getServer());
            LightningMagic.tick(e.getServer());
            LightMagic.tick(e.getServer());
            StarMagic.tick(e.getServer());
            AntimagicMagic.tick(e.getServer());
        });
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppingEvent e) -> {
            TimeRot.clear();
            TimeArts.clear();
            AntimagicMagic.clear();
            TimeAging.clear();
            ChronoZone.clear();
            Sustain.clear();
            LightningMagic.clear();
            LightMagic.clear();
            StarMagic.clear();
        });
    }

    static int stasisTicks() {
        return (int) Math.round(Config.STASIS_SECONDS.get() * 20.0D);
    }

    private static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    // ---------- mana e Time ----------

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        if (p.tickCount % 10 != 0) return;                                     // meio segundo
        if (!TimeMagic.hasMagic(p)) return;                                    // sem grim\u00f3rio, nada de mana
        TimeData d = TimeMagic.get(p);
        if (TimeMagic.antimagic(p)) {                                          // Antimagia: sem mana nenhuma
            if (d.mana() != 0.0F) TimeMagic.set(p, new TimeData(0.0F, d.time(), d.magic(), d.charge()));
            return;
        }
        // com um sustentado ativo, a mana n\u00e3o volta (sen\u00e3o ele nunca acabaria por falta de mana)
        float mana = d.mana() + (Sustain.active(p) ? 0.0F : TimeMagic.manaRegen(p) * 0.5F);
        int time = d.time(), charge = d.charge();
        if (TimeMagic.awakened(p)) {
            int every = Config.TIME_REGEN_TICKS.get();
            time += every > 0 && p.tickCount % every < 10 ? (TimeMagic.star(p) ? Config.STAR_TIME_REGEN.get() : 1) : 0;
        } else if (TimeMagic.lightning(p)) {
            charge += chargeGain(p);
        }
        // tirar o manto corta a mana extra (o set() limita ao m\u00e1ximo)
        if (mana != d.mana() || time != d.time() || charge != d.charge() || d.mana() > TimeMagic.maxMana(p)) {
            TimeMagic.set(p, new TimeData(mana, time, d.magic(), charge));
        }
    }

    /** Carga ganha neste meio segundo: volta devagar sozinha e bem mais r\u00e1pido na chuva. */
    private static int chargeGain(ServerPlayer p) {
        int every = Config.CHARGE_REGEN_TICKS.get();
        if (every <= 0) return 0;
        boolean rain = p.level().isRainingAt(p.blockPosition()) || p.level().isRainingAt(p.blockPosition().above());
        float perHalfSecond = 10.0F / every * (rain ? Config.CHARGE_RAIN_MULTIPLIER.get() : 1)
                * (TimeMagic.star(p) ? 2.0F : 1.0F);                              // Estrela do Rei Mago: Carga 2x
        int whole = (int) perHalfSecond;
        return whole + (p.getRandom().nextFloat() < perHalfSecond - whole ? 1 : 0);
    }

    /** Raio de verdade em quem tem a magia do rel\u00e2mpago: n\u00e3o machuca nem p\u00f5e fogo, e enche a Carga. */
    private static void onStruckByLightning(net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Config.CHARGE_FROM_LIGHTNING.get() || !TimeMagic.lightning(p)) return;
        event.setCanceled(true);
        TimeData d = TimeMagic.get(p);
        if (d.charge() < Config.MAX_CHARGE.get()) {
            TimeMagic.set(p, d.withCharge(Config.MAX_CHARGE.get()));
            bar(p, ChatFormatting.YELLOW, "charge_struck");
            ((net.minecraft.server.level.ServerLevel) p.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.4D, 0.8D, 0.4D, 0.3D);
        }
    }


    // ---------- Chrono Stasis ----------

    static void armPunch(ServerPlayer p) {
        if (!TimeMagic.canAfford(p, Config.f(Config.PUNCH_MANA), Config.PUNCH_TIME.get())) {
            bar(p, ChatFormatting.RED, "no_mana_or_time");
            return;
        }
        long until = p.level().getGameTime() + Math.round(Config.PUNCH_ARMED_SECONDS.get() * 20.0D);
        PUNCH_ARMED.put(p.getUUID(), until);
        bar(p, ChatFormatting.AQUA, "punch_armed", String.format(java.util.Locale.ROOT, "%.1f", Config.PUNCH_ARMED_SECONDS.get()));
    }

    static void throwOrb(ServerPlayer p, boolean sustained) {
        long now = p.level().getGameTime();
        Long ready = THROW_READY.get(p.getUUID());
        if (ready != null && now < ready) {
            bar(p, ChatFormatting.GRAY, "cooldown", String.format(java.util.Locale.ROOT, "%.1f", (ready - now) / 20.0D));
            return;
        }
        if (!TimeMagic.canAfford(p, Config.f(Config.THROW_MANA), Config.THROW_TIME.get())) {
            bar(p, ChatFormatting.RED, "no_mana_or_time");
            return;
        }
        TimeMagic.spend(p, Config.f(Config.THROW_MANA), Config.THROW_TIME.get());
        THROW_READY.put(p.getUUID(), now + Config.THROW_COOLDOWN_TICKS.get());
        Payloads.cooldown(p, Payloads.STASIS, Config.THROW_COOLDOWN_TICKS.get());
        StasisOrb orb = new StasisOrb(p.level(), p);
        orb.sustained = sustained;
        orb.shootFromRotation(p, p.getXRot(), p.getYRot(), 0.0F, Config.f(Config.THROW_SPEED), 0.5F);
        p.level().addFreshEntity(orb);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_PEARL_THROW, SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    /** O soco armado congela o alvo (o golpe em si continua normal). */
    private static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof LivingEntity target)) return;
        TimeSteal.onHit(p, target);                                         // soco do Time Steal, se estiver armado
        LightningMagic.onAttack(p, target);                                 // golpe com o Manto de Raios
        Long until = PUNCH_ARMED.get(p.getUUID());
        if (until == null) return;
        PUNCH_ARMED.remove(p.getUUID());
        if (p.level().getGameTime() > until) return;                          // passou do tempo
        if (target.hasEffect(ChronoBubble.STASIS)) return;
        if (!TimeMagic.canAfford(p, Config.f(Config.PUNCH_MANA), Config.PUNCH_TIME.get())) {
            bar(p, ChatFormatting.RED, "no_mana_or_time");
            return;
        }
        TimeMagic.spend(p, Config.f(Config.PUNCH_MANA), Config.PUNCH_TIME.get());
        target.addEffect(new MobEffectInstance(ChronoBubble.STASIS, stasisTicks()), p);
        if (target.hasEffect(ChronoBubble.STASIS)) TimeAging.mark(target, p);
    }

    // ---------- avisos aos clientes e IA ----------

    private static void send(LivingEntity e, int ticks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, new Payloads.Stasis(e.getId(), ticks));
    }

    private static boolean isStasis(MobEffectInstance inst) {
        return inst != null && inst.getEffect().is(ChronoBubble.STASIS);
    }

    private static void onEffectAdded(MobEffectEvent.Added event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || !isStasis(event.getEffectInstance())) return;
        send(e, event.getEffectInstance().getDuration());
        if (e instanceof Mob mob && !mob.isNoAi()) {
            mob.setNoAi(true);
            mob.setData(ChronoBubble.FROZE_AI, Boolean.TRUE);
        }
        if (event.getOldEffectInstance() == null) {
            e.level().playSound(null, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), ChronoBubble.STASIS_START.get(),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    private static void ended(LivingEntity e, boolean sound) {
        send(e, 0);
        if (e instanceof Mob mob && Boolean.TRUE.equals(mob.getData(ChronoBubble.FROZE_AI))) {
            mob.setNoAi(false);
            mob.removeData(ChronoBubble.FROZE_AI);
        }
        if (sound) {
            e.level().playSound(null, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), ChronoBubble.STASIS_END.get(),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    private static void onEffectExpired(MobEffectEvent.Expired event) {
        if (!event.getEntity().level().isClientSide() && isStasis(event.getEffectInstance())) {
            ended(event.getEntity(), true);
            TimeAging.expired(event.getEntity());                           // acabou sozinho: o tempo avan\u00e7a
        }
    }

    private static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (!event.getEntity().level().isClientSide() && event.getEffect().is(ChronoBubble.STASIS)) {
            ended(event.getEntity(), false);
            TimeAging.forget(event.getEntity());                            // tirado antes (leite): sem tempo avan\u00e7ado
        }
    }

    /** Quem passa a ver uma entidade já congelada recebe o estado dela. */
    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer v) {
            ChronoZone.sendState(v, event.getTarget());
            LightningMagic.sendState(v, event.getTarget());
            LightMagic.sendState(v, event.getTarget());
            AntimagicMagic.sendState(v, event.getTarget());
            MatterGolem.sendBlock(event.getTarget(), v);
        }
        if (!(event.getTarget() instanceof LivingEntity target) || !(event.getEntity() instanceof ServerPlayer viewer)) return;
        MobEffectInstance inst = target.getEffect(ChronoBubble.STASIS);
        if (inst != null) PacketDistributor.sendToPlayer(viewer, new Payloads.Stasis(target.getId(), inst.getDuration()));
    }

    /** Golpe num alvo congelado: avisa de que lado veio, para a bolha fazer uma onda. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        // Botas do Rei Mago: sem dano de queda
        // Manto do Rei Mago (rel\u00e2mpago): quem bate corpo a corpo leva um choque
        if (target instanceof ServerPlayer sp && TimeMagic.lightning(sp) && TimeMagic.robe(sp) && !target.level().isClientSide()
                && (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
                || event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK))
                && event.getSource().getEntity() instanceof LivingEntity attacker && attacker != sp) {
            attacker.hurtServer((net.minecraft.server.level.ServerLevel) sp.level(), sp.damageSources().indirectMagic(sp, sp), Config.f(Config.ROBE_SHOCK_DAMAGE));
            ((net.minecraft.server.level.ServerLevel) sp.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.5D, attacker.getZ(), 12, 0.3D, 0.4D, 0.3D, 0.2D);
        }
        if (target instanceof ServerPlayer sp && Config.BOOTS_NO_FALL.get() && TimeMagic.boots(sp)
                && event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
            return;
        }
        if (target.level().isClientSide() || !target.hasEffect(ChronoBubble.STASIS)) return;
        Vec3 from = sourcePosition(event.getSource());
        if (from == null) return;
        long now = target.level().getGameTime();
        Long last = LAST_RIPPLE.get(target.getId());
        if (last != null && now - last < 2) return;
        LAST_RIPPLE.put(target.getId(), now);
        if (LAST_RIPPLE.size() > 512) LAST_RIPPLE.values().removeIf(t -> now - t > 200);
        Vec3 dir = from.subtract(target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D));
        if (dir.lengthSqr() < 1.0E-6D) return;
        dir = dir.normalize();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(target, new Payloads.Ripple(target.getId(), (float) dir.x, (float) dir.y, (float) dir.z));
    }

    private static Vec3 sourcePosition(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof LivingEntity) return direct.getEyePosition();
        if (direct != null) return direct.position();
        Entity cause = source.getEntity();
        return cause == null ? null : cause.getEyePosition();
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PUNCH_ARMED.remove(event.getEntity().getUUID());
        THROW_READY.remove(event.getEntity().getUUID());
        TimeSteal.forget(event.getEntity().getUUID());
        TimeHop.forget(event.getEntity().getUUID());
        TimeArts.forget(event.getEntity().getUUID());
        Sustain.forget(event.getEntity().getUUID());
        LightningMagic.forget(event.getEntity().getUUID());
        TransmutationMagic.forget(event.getEntity().getUUID());
        LightMagic.forget(event.getEntity().getUUID());
        StarMagic.forget(event.getEntity().getUUID());
        AntimagicMagic.forget(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer sp) ChronoZone.forget(sp);
    }
}
