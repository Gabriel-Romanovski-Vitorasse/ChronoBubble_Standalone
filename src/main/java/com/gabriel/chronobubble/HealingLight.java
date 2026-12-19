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
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Luz Curativa e a purificação (separado de {@link LightMagic}). */
public final class HealingLight {
    private HealingLight() {
    }

    // ---------- Luz Curativa ----------

    static void healSelf(ServerPlayer p) {
        if (!pay(p, HEAL, LightConfig.HEAL_MANA.get(), LightConfig.HEAL_COOLDOWN.get())) return;
        heal(p, LightConfig.HEAL_AMOUNT.get().floatValue());
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.2F);
    }

    /** Shift: cura os jogadores e os seus pets em volta (inclusive voc\u00ea). */
    static void healAround(ServerPlayer p) {
        if (!pay(p, HEAL, LightConfig.HEAL_AROUND_MANA.get(), LightConfig.HEAL_COOLDOWN.get())) return;
        double r = LightConfig.HEAL_RADIUS.get();
        int n = 0;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e.isAlive() && Combat.ally(p, e))) {
            heal(e, LightConfig.HEAL_AROUND_AMOUNT.get().floatValue());
            n++;
        }
        ring(p, r);
        Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.4F);
        Messages.bar(p, ChatFormatting.GOLD, "light_healed", n);
    }

    static void heal(LivingEntity e, float amount) {
        e.heal(amount);
        e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100, 0));
        ((ServerLevel) e.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + 1.0D, e.getZ(), 8, 0.4D, 0.5D, 0.4D, 0.0D);
        ((ServerLevel) e.level()).sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1.0D, e.getZ(), 10, 0.4D, 0.6D, 0.4D, 0.03D);
    }

    /** Alt: tira os efeitos ruins de voc\u00ea e dos aliados em volta; mortos-vivos perto levam dano e pegam fogo. */
    static void purify(ServerPlayer p) {
        if (!pay(p, HEAL, LightConfig.PURIFY_MANA.get(), LightConfig.PURIFY_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double r = LightConfig.HEAL_RADIUS.get();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), LivingEntity::isAlive)) {
            if (Combat.ally(p, e)) {
                // liberta do tempo: sai dos sustentados e perde o Congelado (como o leite: sem tempo avan\u00e7ado)
                Sustain.releaseTarget(e);
                for (var inst : List.copyOf(e.getActiveEffects())) {
                    if (inst.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) e.removeEffect(inst.getEffect());
                }
                level.sendParticles(ParticleTypes.WAX_OFF, e.getX(), e.getY() + 1.0D, e.getZ(), 12, 0.4D, 0.6D, 0.4D, 0.0D);
            } else if (e.is(net.minecraft.tags.EntityTypeTags.UNDEAD) && Combat.canHurt(p, e)) {
                lightDamage(e, p.damageSources().indirectMagic(p, p), LightConfig.PURIFY_DAMAGE.get().floatValue(), p);
                e.igniteForSeconds(3.0F);
            }
        }
        ring(p, r);
        Fx.sound(p, SoundEvents.BELL_BLOCK, 0.8F, 1.6F);
    }

    /** Um anel de luz no ch\u00e3o, do tamanho da \u00e1rea. */
    static void ring(ServerPlayer p, double r) {
        ServerLevel level = (ServerLevel) p.level();
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI * 2.0D / 32.0D;
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * r, p.getY() + 0.2D, p.getZ() + Math.sin(a) * r, 1, 0, 0.05D, 0, 0.0D);
        }
    }
}
