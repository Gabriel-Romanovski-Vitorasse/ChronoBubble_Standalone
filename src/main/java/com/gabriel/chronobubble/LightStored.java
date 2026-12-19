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
import static com.gabriel.chronobubble.LightForm.*;
import static com.gabriel.chronobubble.LightGliding.*;
import static com.gabriel.chronobubble.LightScabbard.*;
import static com.gabriel.chronobubble.LightArrow.*;
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Luz represada: o dano de luz guardado num alvo congelado pelo Chrono Stasis (separado de {@link LightMagic}). */
public final class LightStored {
    private LightStored() {
    }

    // ---------- luz represada ----------

    /** Dano de luz guardado num alvo congelado: quanto e de quem. */
    record Stored(float damage, UUID owner) {
    }

    static final Map<UUID, Stored> STORED = new HashMap<>();

    /**
     * Todo dano de luz passa por aqui. Num alvo congelado pelo Chrono Stasis o tempo est\u00e1 parado, ent\u00e3o a luz n\u00e3o
     * chega: o dano fica guardado e cai todo de uma vez quando o congelamento acaba sozinho.
     */
    public static void lightDamage(LivingEntity target, net.minecraft.world.damagesource.DamageSource source, float damage,
                                   @org.jspecify.annotations.Nullable ServerPlayer owner) {
        if (!(target.level() instanceof ServerLevel level)) return;
        if (owner != null) damage *= 1.0F + Config.f(LightConfig.FULGOR_DAMAGE) * fulgor(owner);   // Fulgor: luz mais forte
        if (target.hasEffect(ChronoBubble.STASIS) && owner != null) {
            STORED.merge(target.getUUID(), new Stored(damage, owner.getUUID()), (a, b) -> new Stored(a.damage() + b.damage(), b.owner()));
            level.sendParticles(ParticleTypes.WAX_ON, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    6, 0.3D, 0.4D, 0.3D, 0.0D);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8F, 1.6F);
            return;
        }
        target.hurtServer(level, source, damage);
    }

    /** O congelamento acabou sozinho: a luz guardada chega toda de uma vez (com limite; chefes no m\u00e1ximo 20% da vida). */
    static void onStasisExpired(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Expired event) {
        var inst = event.getEffectInstance();
        LivingEntity t = event.getEntity();
        if (inst == null || !inst.getEffect().is(ChronoBubble.STASIS) || !(t.level() instanceof ServerLevel level)) return;
        Stored s = STORED.remove(t.getUUID());
        if (s == null || !t.isAlive()) return;
        float dmg = Math.min(s.damage(), Config.f(LightConfig.STORED_LIGHT_CAP));
        if (t instanceof net.minecraft.world.entity.boss.wither.WitherBoss || t instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            dmg = Math.min(dmg, t.getMaxHealth() * 0.2F);
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(s.owner());
        var source = owner != null ? owner.damageSources().indirectMagic(owner, owner) : t.damageSources().magic();
        t.hurtServer(level, source, dmg);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8),
                t.getX(), t.getY() + t.getBbHeight() * 0.5D, t.getZ(), 2, 0.3D, 0.3D, 0.3D, 0);
        level.sendParticles(ParticleTypes.END_ROD, t.getX(), t.getY() + t.getBbHeight() * 0.5D, t.getZ(), 40, 0.3D, 0.5D, 0.3D, 0.3D);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.2F, 1.4F);
    }

    /** Tirado antes da hora (leite, purifica\u00e7\u00e3o): a luz guardada se perde, como o tempo avan\u00e7ado. */
    static void onStasisRemoved(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Remove event) {
        if (event.getEffect().is(ChronoBubble.STASIS)) STORED.remove(event.getEntity().getUUID());
    }

    /** Multiplicador da recuperação de mana pela luz do lugar: do mínimo (escuro total) ao máximo (luz máxima). */
    public static float radiance(Player p) {
        int light = p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()));
        float min = Config.f(LightConfig.RADIANCE_DARK), max = Config.f(LightConfig.RADIANCE_BRIGHT);
        float r = min + (max - min) * light / 15.0F;
        boolean lit = TimeMagic.star(p) || FORMS.containsKey(p.getUUID());     // Estrela ou Forma de Luz: o escuro n\u00e3o atrapalha
        return lit ? Math.max(1.0F, r) : r;
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        switch (spell) {
            case ARROW -> {
                if (mode == Payloads.SHIFT) volley(p);
                else if (mode == Payloads.ALT) blade(p);
                else holdSpear(p);
            }
            case STEP -> {
                if (mode == Payloads.SHIFT) behind(p);
                else if (mode == Payloads.ALT) reflex(p);
                else step(p);
            }
            case SWORDS -> {
                if (mode == Payloads.SHIFT) swordRain(p);
                else swords(p, mode == Payloads.ALT);
            }
            case HEAL -> {
                if (mode == Payloads.SHIFT) healAround(p);
                else if (mode == Payloads.ALT) purify(p);
                else healSelf(p);
            }
            case FLASH -> {
                if (mode == Payloads.SHIFT) bell(p);
                else if (mode == Payloads.ALT) pillar(p);
                else toggleForm(p);
            }
            default -> Messages.bar(p, ChatFormatting.GRAY, "light_soon");
        }
    }
}
