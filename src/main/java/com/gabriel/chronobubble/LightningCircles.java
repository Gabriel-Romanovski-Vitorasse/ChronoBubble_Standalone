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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.gabriel.chronobubble.LightningArts.*;
import static com.gabriel.chronobubble.LightningHoming.*;
import static com.gabriel.chronobubble.LightningSky.*;
import static com.gabriel.chronobubble.LightningCharge.*;
import static com.gabriel.chronobubble.LightningOrbs.*;

/** Nadaras Relâmpago: os círculos mágicos em volta (separado de {@link LightningArts}). */
public final class LightningCircles {
    private LightningCircles() {
    }

    // ---------- Nadaras Relâmpago: círculos mágicos em volta ----------

    record Nadaras(UUID owner, long born, int circles) {
    }

    static final List<Nadaras> NADARAS = new ArrayList<>();

    static void forget(UUID player) {
        NADARAS.removeIf(n -> n.owner().equals(player));
    }

    /** Interrompida: os círculos somem na hora. */
    static void stop(ServerPlayer p) {
        if (NADARAS.stream().noneMatch(n -> n.owner().equals(p.getUUID()))) return;
        forget(p.getUUID());
        LightningMagic.fxOn(p, Payloads.LightningFx.NADARAS, Vec3.ZERO, Vec3.ZERO, 0, 0);
    }

    /** Shift 5: círculos mágicos aparecem em volta do mago, cada um atira raios no inimigo mais perto. */
    static void nadaras(ServerPlayer p) {
        int stage = LightningMagic.pay(p, LightningSpells.STORM, LightningConfig.NADARAS_MANA.get(), LightningConfig.NADARAS_CHARGE.get(), LightningConfig.NADARAS_COOLDOWN.get());
        if (stage < 0) return;
        NADARAS.add(new Nadaras(p.getUUID(), p.level().getGameTime(), LightningAmp.circles(stage, LightningConfig.NADARAS_CIRCLES.get())));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.8F);
    }

    /** Centro do círculo {@code i} (de {@code n}) em volta do mago, girando devagar. */
    static Vec3 circle(ServerPlayer p, int i, int n, long t) {
        double[] c = LightningTimeline.circle(i, n, t);
        return p.position().add(c[0], c[1], c[2]);
    }

    static void nadarasTick(MinecraftServer server) {
        for (Nadaras nd : List.copyOf(NADARAS)) {                            // um raio pode matar outro mago e tirar a Nadaras dele
            int n = nd.circles();
            ServerPlayer p = server.getPlayerList().getPlayer(nd.owner());
            if (p == null || !p.isAlive() || !TimeMagic.lightning(p)) {
                if (p != null) stop(p);
                NADARAS.remove(nd);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            long age = level.getGameTime() - nd.born();
            if (age > LightningTimeline.NADARAS_TICKS) {
                NADARAS.remove(nd);
                continue;
            }
            if (age % LightningTimeline.RESEND == 0) LightningMagic.fxOn(p, Payloads.LightningFx.NADARAS, Vec3.ZERO, new Vec3(n, 0, 0), age, LightningTimeline.KEEP);
            for (int i = 0; i < n; i++) {
                Vec3 c = circle(p, i, n, level.getGameTime());
                // cada círculo atira três vezes, em momentos diferentes
                if (LightningTimeline.fires(age, i)) {
                    LivingEntity t = nearestEnemy(p, c, 16.0D);
                    if (t != null) {
                        Vec3 to = t.position().add(0, t.getBbHeight() * 0.55D, 0);
                        LightningMagic.fxOn(p, Payloads.LightningFx.SHOT, c, to, 0, i);
                        LightningMagic.shock(p, t, LightningConfig.NADARAS_DAMAGE.get(), false);
                        level.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.35F, 1.9F);
                    }
                }
            }
        }
    }

    /** O eletrizado mais perto; sem nenhum, o inimigo mais perto. */
    static LivingEntity nearestEnemy(ServerPlayer p, Vec3 from, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(r),
                        e -> com.gabriel.chronobubble.common.Combat.enemy(p, e) && p.hasLineOfSight(e))
                .stream().min(Comparator.<LivingEntity, Boolean>comparing(e -> !LightningStatic.charged(p, e)).thenComparingDouble(e -> e.distanceToSqr(from))).orElse(null);
    }
}
