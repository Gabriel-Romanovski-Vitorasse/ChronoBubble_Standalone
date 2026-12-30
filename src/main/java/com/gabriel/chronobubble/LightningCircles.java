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

    record Nadaras(UUID owner, long born) {
    }

    static final List<Nadaras> NADARAS = new ArrayList<>();

    static void forget(UUID player) {
        NADARAS.removeIf(n -> n.owner().equals(player));
    }

    /** Shift 5: círculos mágicos aparecem em volta do mago, cada um atira raios no inimigo mais perto. */
    static void nadaras(ServerPlayer p) {
        if (!LightningMagic.pay(p, LightningSpells.STORM, LightningConfig.NADARAS_MANA.get(), LightningConfig.NADARAS_CHARGE.get(), LightningConfig.NADARAS_COOLDOWN.get())) return;
        NADARAS.add(new Nadaras(p.getUUID(), p.level().getGameTime()));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.8F);
    }

    /** Centro do círculo {@code i} (de {@code n}) em volta do mago, girando devagar. */
    static Vec3 circle(ServerPlayer p, int i, int n, long t) {
        double a = i * Math.PI * 2 / n + t * 0.03D;
        return p.position().add(Math.cos(a) * 2.6D, 1.6D + 0.6D * Math.sin(i * 1.7D), Math.sin(a) * 2.6D);
    }

    static void nadarasTick(MinecraftServer server) {
        int n = LightningConfig.NADARAS_CIRCLES.get();
        for (Nadaras nd : List.copyOf(NADARAS)) {                            // um raio pode matar outro mago e tirar a Nadaras dele
            ServerPlayer p = server.getPlayerList().getPlayer(nd.owner());
            if (p == null || !p.isAlive() || !TimeMagic.lightning(p)) {
                NADARAS.remove(nd);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            long age = level.getGameTime() - nd.born();
            if (age > 60) {
                NADARAS.remove(nd);
                continue;
            }
            for (int i = 0; i < n; i++) {
                Vec3 c = circle(p, i, n, level.getGameTime());
                Vec3 out = c.subtract(p.position().add(0, c.y - p.getY(), 0)).normalize();
                Vec3 side = new Vec3(-out.z, 0, out.x);
                if (age % 2 == 0) {                                          // o círculo mágico em pé, virado para fora
                    for (int j = 0; j < 12; j++) {
                        double a = j * Math.PI * 2 / 12 + age * 0.2D;
                        Vec3 pt = c.add(side.scale(Math.cos(a) * 0.7D)).add(0, Math.sin(a) * 0.7D, 0);
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
                    }
                }
                // cada círculo atira três vezes, em momentos diferentes
                if (age >= 10 && (age + i * 4) % 16 == 0) {
                    LivingEntity t = nearestEnemy(p, c, 16.0D);
                    if (t != null) {
                        Vec3 to = t.position().add(0, t.getBbHeight() * 0.55D, 0);
                        LightningMagic.drawBoltAt(level, c, to, 0.08F);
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
