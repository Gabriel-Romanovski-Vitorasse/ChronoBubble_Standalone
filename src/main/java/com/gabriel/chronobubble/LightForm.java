package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Fx;
import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.gabriel.chronobubble.LightMagic.*;
import static com.gabriel.chronobubble.LightStored.*;
import static com.gabriel.chronobubble.LightGliding.*;
import static com.gabriel.chronobubble.LightScabbard.*;
import static com.gabriel.chronobubble.LightArrow.*;
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Forma de Luz: o mago vira luz, com o Fulgor e a Explosão Solar (separado de {@link LightMagic}). */
public final class LightForm {
    private LightForm() {
    }

    // ---------- Forma de Luz ----------

    static boolean formOn(Player p) {
        return FORMS.containsKey(p.getUUID());
    }

    /** Fulgor atual (0 fora da forma). */
    static int fulgor(Player p) {
        Form f = FORMS.get(p.getUUID());
        return f == null ? 0 : f.fulgor;
    }

    /** Ápice: Fulgor cheio. */
    static boolean apex(Player p) {
        return fulgor(p) >= MAX_FULGOR;
    }

    /** Mana por segundo da forma ligada (conjunto do Rei Mago: metade). */
    static float formMana(ServerPlayer p) {
        return Config.f(LightConfig.FORM_MANA) * (TimeMagic.fullSet(p) ? 0.5F : 1.0F);
    }

    static void formAura(ServerPlayer p, boolean on) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Aura(p.getId(), AURA_LIGHT_FORM, on));
        PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(FLASH, on));      // acende o slot 5 na combat bar
    }

    /** Tecla do slot 5: liga ou desliga a Forma de Luz. */
    static void toggleForm(ServerPlayer p) {
        if (formOn(p)) {
            formOff(p, true);
            return;
        }
        if (!COOLDOWNS.ready(p, FORM_KEY)) return;
        float cost = Config.f(LightConfig.FORM_START_MANA);
        if (!TimeMagic.canAffordCharge(p, cost, 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        TimeMagic.spendCharge(p, cost, 0);
        Form form = new Form(p.getId());
        if (TimeMagic.star(p)) form.fulgor = 1;                              // Estrela: a forma j\u00e1 liga com 1 de Fulgor
        FORMS.put(p.getUUID(), form);
        formAura(p, true);
        ServerLevel level = (ServerLevel) p.level();
        // a luz revela quem está por perto (o antigo orbe)
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16.0D),
                e -> e != p && e.isAlive() && !Combat.ally(p, e))) {
            e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 200, 0), p);
        }
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8),
                p.getX(), p.getY() + 1.0D, p.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.4D, 0.8D, 0.4D, 0.15D);
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.2F);
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.8F, 1.6F);
        Messages.bar(p, ChatFormatting.GOLD, "light_form_on", String.format(java.util.Locale.ROOT, "%.1f", formMana(p)));
    }

    /** Desliga a forma; com {@code burst} (desligou pela tecla ou a mana acabou) vem a Explosão Solar. */
    static void formOff(ServerPlayer p, boolean burst) {
        Form f = FORMS.remove(p.getUUID());
        glideCheck(p, false);
        if (f == null) return;
        formAura(p, false);
        int cooldown = Math.round(LightConfig.FORM_COOLDOWN.get() * (TimeMagic.leggings(p) ? 0.8F : 1.0F));   // Vestes: 20% mais curta
        COOLDOWNS.start(p, FORM_KEY, cooldown);
        if (burst && p.isAlive()) solarBurst(p, f.fulgor);
    }

    /** Explosão Solar: fere os inimigos e cura os aliados em volta; cresce com o Fulgor (Manto do Rei Mago: +50%). */
    static void solarBurst(ServerPlayer p, int fulgor) {
        ServerLevel level = (ServerLevel) p.level();
        float mult = TimeMagic.robe(p) ? 1.5F : 1.0F;
        double r = LightConfig.SOLAR_RADIUS.get();
        float damage = (Config.f(LightConfig.SOLAR_DAMAGE) + Config.f(LightConfig.SOLAR_DAMAGE_PER_FULGOR) * fulgor) * mult;
        float healing = (Config.f(LightConfig.SOLAR_HEAL) + Config.f(LightConfig.SOLAR_HEAL_PER_FULGOR) * fulgor) * mult;
        Vec3 c = p.position().add(0, 1.0D, 0);
        heal(p, healing);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.distanceToSqr(c) <= r * r)) {
            if (Combat.ally(p, e)) {
                heal(e, healing);
            } else if (Combat.canHurt(p, e)) {
                lightDamage(e, p.damageSources().indirectMagic(p, p), damage, p);
                Vec3 push = e.position().subtract(p.position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1.0E-4D) e.push(push.normalize().scale(0.6D + 0.1D * fulgor).add(0, 0.3D, 0));
                if (e.isInvertedHealAndHarm()) e.igniteForSeconds(3 + fulgor);
            }
        }
        // anel de luz se abrindo e um clarão
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFE9A0),
                c.x, c.y, c.z, 2, 0.2D, 0.2D, 0.2D, 0);
        int n = 48;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y - 0.5D, c.z, 0, Math.cos(a), 0.05D, Math.sin(a), 0.5D + 0.06D * r);
        }
        level.sendParticles(ParticleTypes.WAX_OFF, c.x, c.y, c.z, 30 + fulgor * 10, r * 0.4D, 1.0D, r * 0.4D, 0.0D);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.2F, 1.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.8F);
        Messages.bar(p, ChatFormatting.GOLD, "light_form_burst", fulgor);
    }

    /** Magia de luz lançada: na forma, junta Fulgor; fora dela, só um brilho rápido. */
    static void gainFulgor(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        Form f = FORMS.get(p.getUUID());
        if (f == null) {
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.2D, p.getZ(), 5, 0.3D, 0.4D, 0.3D, 0.02D);
            return;
        }
        if (f.fulgor >= MAX_FULGOR) return;
        f.fulgor++;
        level.sendParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 1.0D, p.getZ(), 6 + 3 * f.fulgor, 0.4D, 0.6D, 0.4D, 0.0D);
        if (f.fulgor == MAX_FULGOR) {
            Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.9F, 1.8F);
            Messages.bar(p, ChatFormatting.YELLOW, "light_form_apex");
        } else {
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.0F + 0.15F * f.fulgor);
            Messages.bar(p, ChatFormatting.GOLD, "light_form_fulgor", f.fulgor, MAX_FULGOR);
        }
    }

    static void formTick(MinecraftServer server) {
        var it = FORMS.entrySet().iterator();
        List<ServerPlayer> drained = new ArrayList<>();
        while (it.hasNext()) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            Form f = e.getValue();
            if (p.getId() != f.entityId) {                                     // renasceu: anuncia o novo corpo
                f.entityId = p.getId();
                formAura(p, true);
            }
            if (!TimeMagic.light(p) || !p.isAlive()) {
                drained.add(p);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            long now = level.getGameTime();
            if (now % 20 == 0) {                                               // mana por segundo
                float cost = formMana(p);
                if (!TimeMagic.canAffordCharge(p, cost, 0)) {
                    drained.add(p);
                    continue;
                }
                TimeMagic.spendCharge(p, cost, 0);
            }
            glideCheck(p, true);
            // voo de luz: o cliente sobe e plana; aqui só não deixa cair nem ser chutado por "voar"
            p.fallDistance = 0;
            p.connection.resetFlyingTicks();
            // luz própria: ilumina em volta e não deixa cegar
            p.removeEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
            p.removeEffect(net.minecraft.world.effect.MobEffects.DARKNESS);
            if (now % 4 == 0) {
                BlockPos head = BlockPos.containing(p.getEyePosition());
                AlchemyMagic.placeLight(level, head, 12);
            }
            if (f.fulgor >= MAX_FULGOR && now % 3 == 0) {                      // Ápice: fagulhas douradas
                level.sendParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 1.0D, p.getZ(), 2, 0.4D, 0.7D, 0.4D, 0.0D);
            }
        }
        for (ServerPlayer p : drained) {
            boolean burst = p.isAlive() && TimeMagic.light(p);
            formOff(p, burst);
        }
    }

    /** Quem passa a ver um jogador fica sabendo se ele está na Forma de Luz e se tem a bainha na cintura. */
    static void sendState(ServerPlayer viewer, Entity target) {
        if (!(target instanceof ServerPlayer t)) return;
        if (FORMS.containsKey(t.getUUID())) PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(t.getId(), AURA_LIGHT_FORM, true));
        if (SCABBARD.contains(t.getUUID())) PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(t.getId(), AURA_SCABBARD, true));
    }
}
