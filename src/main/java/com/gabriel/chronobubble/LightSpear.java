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
import static com.gabriel.chronobubble.LightForm.*;
import static com.gabriel.chronobubble.LightGliding.*;
import static com.gabriel.chronobubble.LightScabbard.*;
import static com.gabriel.chronobubble.LightArrow.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Lança de luz segurada pela tecla (separado de {@link LightMagic}). */
public final class LightSpear {
    private LightSpear() {
    }

    // ---------- lan\u00e7a segurada (tecla) ----------

    /** Jogador -> a lan\u00e7a que ele est\u00e1 segurando (aparece ao apertar a tecla e dispara ao soltar). */
    static final Map<UUID, LightSword> HELD = new HashMap<>();
    /** Segurando por mais que isto (ticks), a lan\u00e7a dispara sozinha. */
    static final int HOLD_MAX = 200;

    /** Onde a lan\u00e7a segurada fica: no ar ao lado do ombro direito, um pouco acima. */
    static Vec3 spearAnchor(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, 0, look.z);
        Vec3 right = flat.lengthSqr() < 1.0E-4D ? new Vec3(1, 0, 0) : flat.normalize().cross(new Vec3(0, 1, 0)).normalize();
        return p.getEyePosition().add(right.scale(0.75D)).add(0, 0.45D, 0).add(look.scale(0.3D));
    }

    /** Para onde a lan\u00e7a aponta: o alvo na mira, o bloco olhado ou o ponto no alcance. */
    static Vec3 spearAim(ServerPlayer p) {
        double range = LightConfig.LIGHT_ARROW_RANGE.get();
        LivingEntity target = TimeRot.targetInSight(p, range);
        if (target != null) return target.position().add(0, target.getBbHeight() * 0.55D, 0);
        Vec3 eye = p.getEyePosition();
        return p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, p)).getLocation();
    }

    /** Tecla apertada: uma lan\u00e7a aparece ao lado do ombro e segue a mira enquanto a tecla estiver apertada. */
    static void holdSpear(ServerPlayer p) {
        LightSword old = HELD.get(p.getUUID());
        if (old != null && old.isAlive()) return;                          // j\u00e1 est\u00e1 segurando uma
        if (!pay(p, ARROW, LightConfig.LIGHT_ARROW_MANA.get(), LightConfig.LIGHT_ARROW_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = spearAnchor(p);
        LightSword spear = new LightSword(level, p, at.x, at.y, at.z, LightConfig.HELD_SPEAR_DAMAGE.get().floatValue());
        spear.hold();
        spear.aimFrom(at, spearAim(p));
        level.addFreshEntity(spear);
        HELD.put(p.getUUID(), spear);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.15D, 0.15D, 0.15D, 0.03D);
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.6F);
    }

    /** Quanto mais tempo segurando, mais forte: do dano m\u00ednimo ao m\u00e1ximo em {@code SPEAR_CHARGE} ticks. */
    static final int SPEAR_CHARGE = 30;

    static double chargedDamage(int heldTicks) {
        double f = Math.min(1.0D, heldTicks / (double) SPEAR_CHARGE);
        return LightConfig.HELD_SPEAR_MIN_DAMAGE.get() + (LightConfig.HELD_SPEAR_DAMAGE.get() - LightConfig.HELD_SPEAR_MIN_DAMAGE.get()) * f;
    }

    /** Soltou a tecla: a lan\u00e7a segurada dispara para a mira. */
    static void onRelease(ServerPlayer p, int spell) {
        if (spell == ARROW) fireHeld(p);
    }

    static void fireHeld(ServerPlayer p) {
        LightSword spear = HELD.remove(p.getUUID());
        if (spear == null || !spear.isAlive()) return;
        boolean apex = apex(p);                                               // \u00c1pice: a lan\u00e7a j\u00e1 sai carregada no m\u00e1ximo
        spear.launch(spearAim(p), 2.8F, (float) chargedDamage(apex ? SPEAR_CHARGE : spear.tickCount));
        if (apex) ((ServerLevel) p.level()).sendParticles(ParticleTypes.WAX_OFF, spear.getX(), spear.getY(), spear.getZ(), 12, 0.2D, 0.2D, 0.2D, 0.0D);
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.8F);
        Fx.sound(p, SoundEvents.TRIDENT_THROW.value(), 0.8F, 1.6F);
    }

    /** A cada tick: a lan\u00e7a segurada acompanha o mago e a mira; se ele sumir, ela some; se demorar, dispara sozinha. */
    static void heldTick(MinecraftServer server) {
        for (var it = HELD.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            LightSword spear = e.getValue();
            if (p == null || !p.isAlive() || !TimeMagic.light(p) || !spear.isAlive() || spear.level() != p.level()) {
                if (spear.isAlive()) spear.discard();
                it.remove();
                continue;
            }
            if (spear.tickCount >= HOLD_MAX) {
                it.remove();
                HELD.put(e.getKey(), spear);                                // fireHeld tira de novo
                fireHeld(p);
                return;                                                     // o mapa mudou: continua no pr\u00f3ximo tick
            }
            spear.aimFrom(spearAnchor(p), spearAim(p));
            float charge = apex(p) ? 1.0F : Math.min(1.0F, spear.tickCount / (float) SPEAR_CHARGE);
            spear.setScale(0.7F + 0.6F * charge);                              // cresce enquanto carrega
            if (spear.tickCount == SPEAR_CHARGE) {                              // carregada: um brilho e um som
                ServerLevel lv = (ServerLevel) p.level();
                lv.sendParticles(ParticleTypes.END_ROD, spear.getX(), spear.getY(), spear.getZ(), 16, 0.2D, 0.2D, 0.2D, 0.06D);
                lv.playSound(null, spear.getX(), spear.getY(), spear.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 2.0F);
            }
            if (spear.tickCount % 3 == 0) {
                ((ServerLevel) p.level()).sendParticles(ParticleTypes.END_ROD, spear.getX(), spear.getY(), spear.getZ(), 1, 0.1D, 0.1D, 0.1D, 0.01D);
            }
        }
    }

    /** Alt: uma Espada de Luz aparece na m\u00e3o por {@code blade_seconds}; o dano dela cresce com a Radi\u00e2ncia. */
    static void blade(ServerPlayer p) {
        var inv = p.getInventory();
        ItemStack held = p.getMainHandItem();
        boolean refresh = held.is(ChronoBubble.LIGHT_BLADE.get());
        if (!held.isEmpty() && !refresh && inv.getFreeSlot() < 0) {
            Messages.bar(p, ChatFormatting.GRAY, "light_blade_hands_full");
            return;
        }
        if (!pay(p, ARROW, LightConfig.BLADE_MANA.get(), LightConfig.BLADE_COOLDOWN.get())) return;
        ItemStack blade = LightBladeItem.make(p.level().getGameTime(), LightConfig.BLADE_SECONDS.get() * 20);
        if (!held.isEmpty() && !refresh) inv.add(held.copyAndClear());           // o que estava na m\u00e3o vai para a mochila
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, blade);
        if (SHEATHING.remove(p.getUUID()) != null) scabbardAura(p, AURA_SHEATHING, false);   // sacou de novo no meio
        if (SCABBARD.add(p.getUUID())) scabbardAura(p, AURA_SCABBARD, true);
        ServerLevel level = (ServerLevel) p.level();
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 30, 0.4D, 0.6D, 0.4D, 0.08D);
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.8F);
        Fx.sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0F, 1.6F);
        Messages.bar(p, ChatFormatting.GOLD, "light_blade_on", LightConfig.BLADE_SECONDS.get(), String.format(java.util.Locale.ROOT, "%.1f", radiance(p)));
    }

    /** Golpe com a Espada de Luz: o dano base da config vezes a Radi\u00e2ncia de agora. Jogada no ch\u00e3o, ela some. */
    static void onBladeHit(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer p) || event.getSource().getEntity() != p) return;
        ItemStack held = p.getMainHandItem();
        if (!held.is(ChronoBubble.LIGHT_BLADE.get()) || LightBladeItem.expired(held, p.level().getGameTime())) return;
        if (!event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) return;
        // o golpe chega com o dano base (6, como a espada de ferro) j\u00e1 ajustado pela recarga e pelo cr\u00edtico; a Radi\u00e2ncia
        // soma at\u00e9 BLADE_DAMAGE a mais (nada no escuro, tudo na luz m\u00e1xima) e o Fulgor soma por cima
        float dark = Config.f(LightConfig.RADIANCE_DARK), bright = Config.f(LightConfig.RADIANCE_BRIGHT);
        float lit = bright > dark ? Mth.clamp((radiance(p) - dark) / (bright - dark), 0.0F, 1.0F) : 1.0F;
        float mult = (1.0F + Config.f(LightConfig.BLADE_DAMAGE) / 6.0F * lit) * (1.0F + Config.f(LightConfig.FULGOR_DAMAGE) * fulgor(p));
        event.setAmount(event.getAmount() * mult);
        LivingEntity t = event.getEntity();
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.END_ROD, t.getX(), t.getY() + t.getBbHeight() * 0.5D, t.getZ(), 8, 0.2D, 0.3D, 0.2D, 0.08D);
    }
}
