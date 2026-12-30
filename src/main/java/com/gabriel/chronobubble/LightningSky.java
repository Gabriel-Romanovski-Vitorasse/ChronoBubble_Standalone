package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.gabriel.chronobubble.LightningArts.*;
import static com.gabriel.chronobubble.LightningHoming.*;
import static com.gabriel.chronobubble.LightningCharge.*;
import static com.gabriel.chronobubble.LightningOrbs.*;
import static com.gabriel.chronobubble.LightningCircles.*;

/** Astrauza Celeste: o círculo no céu, as nuvens e o raio gigante (separado de {@link LightningArts}). */
public final class LightningSky {
    private LightningSky() {
    }

    // ---------- Astrauza Celeste: círculo no céu, nuvens e o raio gigante ----------

    record Strike(UUID owner, ResourceKey<Level> dim, Vec3 at, long fireAt, int stage) {
        double radius() {
            return LightningAmp.skyRadius(stage, LightningConfig.SKY_RADIUS.get());
        }
    }

    static final List<Strike> STRIKES = new ArrayList<>();

    static void astrauza(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(LightningConfig.SKY_RANGE.get())),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) {
            Messages.bar(p, ChatFormatting.GRAY, "no_target_block");
            return;
        }
        int stage = LightningMagic.pay(p, LightningSpells.DISCHARGE, LightningConfig.SKY_MANA.get(), LightningConfig.SKY_CHARGE.get(), LightningConfig.SKY_COOLDOWN.get());
        if (stage < 0) return;
        long now = p.level().getGameTime();
        Strike strike = new Strike(p.getUUID(), p.level().dimension(), hit.getLocation(), now + LightningConfig.SKY_WARN_TICKS.get(), stage);
        STRIKES.add(strike);
        LightningMagic.fx((ServerLevel) p.level(), hit.getLocation(), Payloads.LightningFx.WARN, 0, hit.getLocation(), Vec3.ZERO,
                (float) strike.radius(), LightningConfig.SKY_WARN_TICKS.get());
        p.level().playSound(null, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    static void strikeTick(MinecraftServer server) {
        for (Iterator<Strike> it = STRIKES.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            ServerLevel level = server.getLevel(s.dim());
            ServerPlayer p = server.getPlayerList().getPlayer(s.owner());
            if (level == null || p == null) {
                it.remove();
                continue;
            }
            long now = level.getGameTime();
            if (now < s.fireAt()) continue;
            it.remove();
            // um eletrizado perto do lugar mirado serve de para-raios (jogadores não: para eles o aviso no chão vale)
            LivingEntity rod = LightningStatic.nearest(p, level, s.at(), LightningConfig.SKY_SEEK.get(), e -> !(e instanceof Player));
            Vec3 at = rod == null ? s.at() : rod.position();
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                bolt.snapTo(at.x, at.y, at.z);
                bolt.setVisualOnly(!LightningConfig.SKY_FIRE.get());
                bolt.setCause(p);
                level.addFreshEntity(bolt);
            }
            double rr = s.radius();
            LightningMagic.fx(level, at, Payloads.LightningFx.STRIKE, 0, s.at().add(0, LightningTimeline.SKY_HEIGHT, 0), at, (float) rr, 22);
            HitResult ground = level.clip(new ClipContext(at.add(0, 0.5D, 0), at.add(0, -2.5D, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
            if (ground.getType() != HitResult.Type.MISS && level.getFluidState(BlockPos.containing(ground.getLocation().add(0, -0.1D, 0))).isEmpty())   // na água e no ar não queima
                LightningMagic.fx(level, at, Payloads.LightningFx.BURN, 0, ground.getLocation(), Vec3.ZERO, (float) rr, LightningTimeline.BURN_TICKS);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(at)).inflate(rr),
                    e -> e != p && e.isAlive() && !e.isSpectator() && e.position().distanceTo(at) <= rr + e.getBbWidth())) {
                LightningMagic.shock(p, e, LightningAmp.skyDamage(s.stage(), LightningConfig.SKY_DAMAGE.get()) * (e == rod ? LightningConfig.SKY_STATIC_BONUS.get() : 1.0D));
            }
        }
    }
}
