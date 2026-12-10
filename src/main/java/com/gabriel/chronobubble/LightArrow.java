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
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Flecha de Luz e a Espada de Luz empunhada (separado de {@link LightMagic}). */
public final class LightArrow {
    private LightArrow() {
    }

    // ---------- Flecha de Luz ----------

    /**
     * Shift: lan\u00e7as de luz surgem no ar atr\u00e1s do mago, em leque acima dos ombros, j\u00e1 apontando para a mira; ficam um
     * instante paradas e disparam uma atr\u00e1s da outra.
     */
    static void volley(ServerPlayer p) {
        if (!pay(p, ARROW, LightConfig.VOLLEY_MANA.get(), LightConfig.LIGHT_ARROW_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double range = LightConfig.LIGHT_ARROW_RANGE.get();
        LivingEntity target = TimeRot.targetInSight(p, range);
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
        Vec3 aim = target != null ? target.position().add(0, target.getBbHeight() * 0.55D, 0)
                : level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        Vec3 right = flat.lengthSqr() < 1.0E-4D ? new Vec3(1, 0, 0) : flat.normalize().cross(new Vec3(0, 1, 0)).normalize();
        int n = LightConfig.SPEAR_COUNT.get();
        for (int i = 0; i < n; i++) {
            double side = i - (n - 1) / 2.0D;
            Vec3 at = eye.add(right.scale(side * 0.8D)).add(0, 0.9D - Math.abs(side) * 0.18D, 0).subtract(look.scale(0.6D));
            Vec3 to = aim.add((p.getRandom().nextDouble() - 0.5D) * 0.4D, (p.getRandom().nextDouble() - 0.5D) * 0.4D,
                    (p.getRandom().nextDouble() - 0.5D) * 0.4D);
            LightSword spear = new LightSword(level, p, at.x, at.y, at.z, LightConfig.LIGHT_ARROW_DAMAGE.get().floatValue());
            spear.makeSpear(to, 8 + i * 2);
            level.addFreshEntity(spear);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 4, 0.1D, 0.1D, 0.1D, 0.02D);
        }
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.8F);
        Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6F, 2.0F);
    }
}
