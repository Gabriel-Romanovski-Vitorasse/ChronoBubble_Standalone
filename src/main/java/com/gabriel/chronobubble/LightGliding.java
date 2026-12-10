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
import static com.gabriel.chronobubble.LightScabbard.*;
import static com.gabriel.chronobubble.LightArrow.*;
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Planar na Forma de Luz (Shift no ar) (separado de {@link LightMagic}). */
public final class LightGliding {
    private LightGliding() {
    }

    // ---------- planar (Shift no ar na Forma de Luz) ----------

    static final net.minecraft.resources.Identifier GLIDE_ID = ChronoBubble.id("light_glide");

    /** O cliente apertou Shift no ar: libera o voo de elytra (sem elytra) enquanto estiver planando na forma. */
    static void startGlide(ServerPlayer p) {
        if (!formOn(p) || p.onGround() || p.isPassenger() || p.isFallFlying() || p.isInWater()) return;
        var inst = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.GLIDING_FLIGHT);
        if (inst == null) return;
        if (!inst.hasModifier(GLIDE_ID)) {
            inst.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(GLIDE_ID, 1.0D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
        p.startFallFlying();
        Fx.sound(p, SoundEvents.ELYTRA_FLYING, 0.25F, 1.6F);
    }

    /** Pousou, saiu da forma ou parou de planar: tira o voo de elytra. */
    static void glideCheck(ServerPlayer p, boolean keep) {
        var inst = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.GLIDING_FLIGHT);
        if (inst == null || !inst.hasModifier(GLIDE_ID)) return;
        if (keep && (p.isFallFlying() || !p.onGround())) return;
        inst.removeModifier(GLIDE_ID);
    }
}
