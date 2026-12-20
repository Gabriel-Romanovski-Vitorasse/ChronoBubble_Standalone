package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Fx;
import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.gabriel.chronobubble.StarMagic.*;
import static com.gabriel.chronobubble.StarOrbit.*;
import static com.gabriel.chronobubble.StarQuartiles.*;
import static com.gabriel.chronobubble.StarShield.*;
import static com.gabriel.chronobubble.StarConjunction.*;

/** Jardim Estelar: a cúpula de estrelas girando (separado de {@link StarMagic}). */
public final class StarGarden {
    private StarGarden() {
    }

    // ---------- Jardim Estelar (Alt 5) ----------

    /** C\u00fapula de estrelas girando: dono, onde, raio e at\u00e9 quando. */
    record Garden(int id, UUID owner, ResourceKey<Level> dim, Vec3 center, double radius, long until) {
    }

    static final List<Garden> GARDENS = new ArrayList<>();

    static boolean inGarden(ServerPlayer owner, Vec3 at) {
        for (Garden g : GARDENS) {
            if (g.owner().equals(owner.getUUID()) && g.dim() == owner.level().dimension() && g.center().distanceToSqr(at) <= g.radius() * g.radius()) return true;
        }
        return false;
    }

    /**
     * Alt: Jardim Estelar — uma c\u00fapula de estrelas gira em volta de voc\u00ea. L\u00e1 dentro os aliados ficam mais fortes e
     * r\u00e1pidos, os inimigos mais fracos e lentos, e as suas estrelas atiram o dobro. (A vers\u00e3o de uni\u00e3o, que tamb\u00e9m para
     * a magia do Tempo, vem com o segundo grim\u00f3rio.)
     */
    static void garden(ServerPlayer p) {
        if (!pay(p, CONJUNCTION + 20, CONJUNCTION, StarConfig.GARDEN_MANA.get(), StarConfig.GARDEN_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double r = StarConfig.GARDEN_RADIUS.get() * Math.max(0.8F, brilliance(p));
        long ticks = StarConfig.GARDEN_SECONDS.get() * 20L;
        GARDENS.removeIf(g -> {                                              // um jardim por mago
            if (!g.owner().equals(p.getUUID())) return false;
            fx(level, new Payloads.StarFx(FX_GARDEN_OFF, g.id(), p.getId(), g.center(), g.center(), 0, 0));
            return true;
        });
        Garden g = new Garden(nextId++, p.getUUID(), level.dimension(), p.position(), r, level.getGameTime() + ticks);
        GARDENS.add(g);
        fx(level, new Payloads.StarFx(FX_GARDEN, g.id(), (int) Math.round(r * 100), g.center(), g.center(), 0, (int) ticks));
        Fx.sound(level, g.center(), SoundEvents.BEACON_ACTIVATE, 1.2F, 1.4F);
        Fx.sound(level, g.center(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.6F);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "star_garden", StarConfig.GARDEN_SECONDS.get());
    }

    static void gardenTick(MinecraftServer server) {
        for (Iterator<Garden> it = GARDENS.iterator(); it.hasNext(); ) {
            Garden g = it.next();
            ServerLevel level = server.getLevel(g.dim());
            ServerPlayer owner = server.getPlayerList().getPlayer(g.owner());
            if (level == null || owner == null || level.getGameTime() >= g.until()) {
                it.remove();
                if (level != null) fx(level, new Payloads.StarFx(FX_GARDEN_OFF, g.id(), 0, g.center(), g.center(), 0, 0));
                continue;
            }
            if (level.getGameTime() % 20 != 0) continue;
            double r = g.radius();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(g.center(), g.center()).inflate(r),
                    e -> e.isAlive() && e.distanceToSqr(g.center()) <= r * r)) {
                if (e == owner || Combat.ally(owner, e)) {
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 40, 0, true, true), owner);
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 40, 0, true, true), owner);
                } else if (Combat.canHurt(owner, e)) {
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 40, 0, true, true), owner);
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 40, 0, true, true), owner);
                }
            }
        }
    }

    /**
     * A cada 2 s cada jogador recebe a lista das estrelas que existem de verdade na dimens\u00e3o dele (o cliente apaga as que
     * n\u00e3o est\u00e3o nela: nada de estrela "fantasma") e, para o HUD, quantas estrelas ele tem no mundo, o limite e a \u00f3rbita.
     */
    static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<Integer> ids = new ArrayList<>();
            int placed = 0;
            for (Star s : STARS) {
                if (s.dim != p.level().dimension()) continue;
                ids.add(s.id);
                if (s.owner.equals(p.getUUID()) && s.slot < 0) placed++;
            }
            if (ids.isEmpty() && !starMagic(p)) continue;                       // nada para contar nem apagar
            Orbit o = ORBITS.get(p.getUUID());
            PacketDistributor.sendToPlayer(p, new Payloads.StarSync(ids, placed, starMagic(p) ? maxStars(p) : 0, o == null ? -1 : o.alive()));
        }
    }

    /** Quem entra no mundo ou troca de dimensão recebe as estrelas que já existem ali. */
    static void sendAll(ServerPlayer viewer) {
        PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_CLEAR, 0, 0, Vec3.ZERO, Vec3.ZERO, 0, 0));
        long now = viewer.level().getGameTime();
        for (Garden g : GARDENS) {
            if (g.dim() != viewer.level().dimension()) continue;
            PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_GARDEN, g.id(), (int) Math.round(g.radius() * 100), g.center(), g.center(), 0,
                    (int) Math.max(1, g.until() - now)));
        }
        for (Star s : STARS) {
            if (s.dim != viewer.level().dimension()) continue;
            if (s.slot >= 0) {
                PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_ORBIT_ADD, s.id, s.ownerEntity, new Vec3(s.slot, 0, 0), s.at, s.color, 0));
                continue;
            }
            PacketDistributor.sendToPlayer(viewer, new Payloads.StarFx(FX_ADD, s.id, s.ownerEntity, s.at, s.at, s.color, (int) Math.max(1, s.until - now)));
        }
    }

    static void forget(UUID player) {
        COOLDOWNS.forget(player);
        ORBITS.remove(player);
    }

    static void clear() {
        STARS.clear();
        ORBITS.clear();
        GARDENS.clear();
        SHIELDS.clear();
        BOUND.clear();
        FALLS.clear();
        COOLDOWNS.clear();
    }

    /** Antimagia: apaga estrelas, Quartis Escudo e Jardins Estelares que estão na área anulada. Devolve quantos. */
    static int negate(ServerLevel level, Vec3 center, double r) {
        return negate(level, center, r, u -> false);
    }

    /** O mesmo, poupando o que é de quem {@code spare} aceita. */
    static int negate(ServerLevel level, Vec3 center, double r, java.util.function.Predicate<java.util.UUID> spare) {
        int n = 0;
        for (Star s : new ArrayList<>(STARS)) {
            if (s.dim != level.dimension() || spare.test(s.owner) || s.at.distanceToSqr(center) > r * r) continue;
            remove(level, s, true);
            n++;
        }
        for (Shield s : new ArrayList<>(SHIELDS)) {
            if (spare.test(s.owner) || s.center.distanceToSqr(center) > (r + s.half) * (r + s.half)) continue;
            breakShield(level, s);
            n++;
        }
        for (Iterator<Garden> it = GARDENS.iterator(); it.hasNext(); ) {
            Garden g = it.next();
            if (g.dim() != level.dimension() || spare.test(g.owner()) || g.center().distanceToSqr(center) > (r + g.radius()) * (r + g.radius())) continue;
            it.remove();
            fx(level, new Payloads.StarFx(FX_GARDEN_OFF, g.id(), 0, g.center(), g.center(), 0, 0));
            n++;
        }
        return n;
    }
}
