package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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

    record Strike(UUID owner, ResourceKey<Level> dim, Vec3 at, long fireAt, long born) {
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
        if (!LightningMagic.pay(p, LightningSpells.DISCHARGE, LightningConfig.SKY_MANA.get(), LightningConfig.SKY_CHARGE.get(), LightningConfig.SKY_COOLDOWN.get())) return;
        long now = p.level().getGameTime();
        STRIKES.add(new Strike(p.getUUID(), p.level().dimension(), hit.getLocation(), now + LightningConfig.SKY_WARN_TICKS.get(), now));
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
            double k = Math.min(1.0D, (now - s.born()) / (double) Math.max(1, s.fireAt() - s.born()));
            double sky = s.at().y + 16.0D;
            // o círculo mágico no céu (gira e cresce) e as nuvens de tempestade se juntando em volta
            double r = 1.5D + 3.0D * k;
            for (int i = 0; i < 20; i++) {
                double a = now * 0.15D + i * Math.PI * 2 / 20;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.at().x + Math.cos(a) * r, sky, s.at().z + Math.sin(a) * r, 1, 0, 0, 0, 0);
                if (i % 4 == 0) {
                    double a2 = -now * 0.2D + i * Math.PI * 2 / 20;
                    level.sendParticles(ParticleTypes.END_ROD, s.at().x + Math.cos(a2) * r * 0.55D, sky, s.at().z + Math.sin(a2) * r * 0.55D, 1, 0, 0, 0, 0);
                }
            }
            if (now % 2 == 0) {
                double cr = 9.0D - 4.0D * k;
                for (int i = 0; i < 8; i++) {
                    double a = level.getRandom().nextDouble() * Math.PI * 2;
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, s.at().x + Math.cos(a) * cr, sky + 1.5D, s.at().z + Math.sin(a) * cr,
                            2, 0.6D, 0.3D, 0.6D, 0.0D);
                }
            }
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
            LightningMagic.drawBoltAt(level, s.at().add(0, 16, 0), at, 0.45F);
            double rr = LightningConfig.SKY_RADIUS.get();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(at)).inflate(rr),
                    e -> e != p && e.isAlive() && !e.isSpectator() && e.position().distanceTo(at) <= rr + e.getBbWidth())) {
                LightningMagic.shock(p, e, LightningConfig.SKY_DAMAGE.get() * (e == rod ? LightningConfig.SKY_STATIC_BONUS.get() : 1.0D));
            }
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5D, at.z, 2, 0.5D, 0.2D, 0.5D, 0);
        }
    }
}
