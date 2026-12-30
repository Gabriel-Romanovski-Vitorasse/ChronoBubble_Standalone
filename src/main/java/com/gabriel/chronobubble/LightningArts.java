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
import static com.gabriel.chronobubble.LightningHoming.*;
import static com.gabriel.chronobubble.LightningSky.*;
import static com.gabriel.chronobubble.LightningCharge.*;
import static com.gabriel.chronobubble.LightningOrbs.*;
import static com.gabriel.chronobubble.LightningCircles.*;

/**
 * Feitiços do Relâmpago inspirados na obra (nomes parecidos, não iguais):
 * <ul>
 *   <li><b>Tenjolia</b> (Shift 1): raio rápido que sai da mão e persegue o alvo da mira;</li>
 *   <li><b>Astrauza Celeste</b> (Alt 1): um círculo mágico se abre no céu, nuvens se juntam e o raio gigante cai;</li>
 *   <li><b>Keraunos</b> (Alt 2 com o Manto): vira relâmpago sobre cinco anéis de runa e atravessa tudo;</li>
 *   <li><b>Esfera Derrubadora</b> (Shift 3 com o Manto) e a rajada (Alt 3): orbes que colapsam e puxam os inimigos;</li>
 *   <li><b>Salim do Trovão</b> (Alt 4, segurar): uma bola de raios cresce na mão e, ao soltar, voa devagar e explode;</li>
 *   <li><b>Nadaras Relâmpago</b> (Shift 5): círculos mágicos em volta do mago atiram raios nos inimigos.</li>
 * </ul>
 */
final class LightningArts {
    private LightningArts() {
    }

    // ---------- tick e limpeza ----------

    static void tick(MinecraftServer server) {
        if (!HOMING.isEmpty()) homingTick(server);
        if (!STRIKES.isEmpty()) strikeTick(server);
        if (!ORBS.isEmpty() || !CHARGING.isEmpty() || !BARRAGE.isEmpty()) orbTick(server);
        if (!NADARAS.isEmpty()) nadarasTick(server);
        if (!RICOCHETS.isEmpty()) ricochetTick(server);
        LightningStatic.tick(server);
    }

    static void forget(UUID player) {
        CHARGING.remove(player);
        BARRAGE.remove(player);
        RICOCHETS.remove(player);
        LightningCircles.forget(player);
        LightningStatic.forget(player);
    }

    static void clear() {
        HOMING.clear();
        STRIKES.clear();
        ORBS.clear();
        CHARGING.clear();
        BARRAGE.clear();
        RICOCHETS.clear();
        NADARAS.clear();
        LightningStatic.clear();
    }

    /** Antimagia: some com raios teleguiados, esferas, raios do céu a caminho, Nadaras e Eletrizado na área anulada. Devolve quantos. */
    static int negate(ServerLevel level, Vec3 center, double r) {
        return negate(level, center, r, u -> false);
    }

    /** O mesmo, poupando o que é de quem {@code spare} aceita. */
    static int negate(ServerLevel level, Vec3 center, double r, java.util.function.Predicate<java.util.UUID> spare) {
        int n = 0;
        double r2 = r * r;
        for (Iterator<Homing> it = HOMING.iterator(); it.hasNext(); ) {
            Homing h = it.next();
            if (h.dim == level.dimension() && !spare.test(h.owner) && h.pos.distanceToSqr(center) <= r2) {
                it.remove();
                n++;
            }
        }
        for (Iterator<Orb> it = ORBS.iterator(); it.hasNext(); ) {
            Orb o = it.next();
            if (o.dim == level.dimension() && !spare.test(o.owner) && o.pos.distanceToSqr(center) <= r2) {
                it.remove();
                n++;
            }
        }
        for (Iterator<Strike> it = STRIKES.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            if (s.dim() == level.dimension() && !spare.test(s.owner()) && s.at().distanceToSqr(center) <= r2) {
                it.remove();
                n++;
            }
        }
        for (Iterator<Nadaras> it = NADARAS.iterator(); it.hasNext(); ) {
            Nadaras nd = it.next();
            var p = level.getPlayerByUUID(nd.owner());
            if (p != null && !spare.test(nd.owner()) && p.position().distanceToSqr(center) <= r2) {
                it.remove();
                n++;
            }
        }
        LightningStatic.negate(level, center, r, spare);
        return n;
    }
}
