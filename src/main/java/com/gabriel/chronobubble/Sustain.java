package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Grigora e o Chrono Stasis sustentado.
 * <ul>
 *   <li>Grigora: congela todos em volta do jogador de uma vez.</li>
 *   <li>Sustentado (Alt + esfera, Alt + Grigora): depois de lan\u00e7ado, os alvos ficam congelados at\u00e9 o jogador
 *   desligar a combat bar, lan\u00e7ar o mesmo sustentado de novo (com Alt), ficar sem mana ou o alvo morrer/se afastar.
 *   Gasta mana por segundo por alvo, e a mana n\u00e3o regenera enquanto houver um sustentado ativo.</li>
 * </ul>
 * O sustentado e o Grigora não avançam o tempo no fim (só o Chrono Stasis normal faz isso).
 */
public final class Sustain {
    private static final Map<UUID, Long> GRIGORA_READY = new HashMap<>();

    private static final class Session {
        final int spell;
        final List<LivingEntity> targets = new ArrayList<>();

        Session(int spell) {
            this.spell = spell;
        }
    }

    /** Jogador -> sustentados ativos dele (no m\u00e1ximo um por magia). */
    private static final Map<UUID, Map<Integer, Session>> SESSIONS = new HashMap<>();

    private Sustain() {
    }

    /** O jogador tem algum sustentado ativo? */
    static boolean active(ServerPlayer p) {
        Map<Integer, Session> m = SESSIONS.get(p.getUUID());
        return m != null && !m.isEmpty();
    }

    static boolean active(ServerPlayer p, int spell) {
        Map<Integer, Session> m = SESSIONS.get(p.getUUID());
        return m != null && m.containsKey(spell);
    }

    /** Come\u00e7a (ou soma alvos a) um sustentado do jogador. */
    static void begin(ServerPlayer p, int spell, List<LivingEntity> targets) {
        Map<Integer, Session> m = SESSIONS.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        boolean fresh = !m.containsKey(spell);
        Session s = m.computeIfAbsent(spell, Session::new);
        for (LivingEntity t : targets) if (!s.targets.contains(t)) s.targets.add(t);
        if (fresh) PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(spell, true));
        Messages.bar(p, ChatFormatting.AQUA, "sustain_on", s.targets.size());
    }

    /** Solta um sustentado ({@code spell}) ou todos ({@code -1}). Os alvos ainda ficam parados por mais um instante. */
    static void stop(ServerPlayer p, int spell) {
        Map<Integer, Session> m = SESSIONS.get(p.getUUID());
        if (m == null || m.isEmpty()) return;
        boolean any = false;
        for (Iterator<Integer> it = m.keySet().iterator(); it.hasNext(); ) {
            int sp = it.next();
            if (spell >= 0 && sp != spell) continue;
            it.remove();
            PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(sp, false));
            any = true;
        }
        if (any) Messages.bar(p, ChatFormatting.GRAY, "sustain_off");
    }

    /** Tira um alvo de todos os sustentados (a purifica\u00e7\u00e3o da luz liberta um aliado). */
    static void releaseTarget(LivingEntity target) {
        for (Map<Integer, Session> m : SESSIONS.values()) {
            for (Session s : m.values()) s.targets.remove(target);
        }
    }

    /** Tira um alvo só dos sustentados cujo dono {@code release} aceita (o Dissipar poupa os aliados). Devolve quantos. */
    static int releaseTarget(LivingEntity target, java.util.function.Predicate<UUID> release) {
        int n = 0;
        for (Map.Entry<UUID, Map<Integer, Session>> e : SESSIONS.entrySet()) {
            if (!release.test(e.getKey())) continue;
            for (Session s : e.getValue().values()) if (s.targets.remove(target)) n++;
        }
        return n;
    }

    static void grigora(ServerPlayer p, boolean sustained) {
        long now = p.level().getGameTime();
        Long ready = GRIGORA_READY.get(p.getUUID());
        if (ready != null && now < ready) {
            Messages.bar(p, ChatFormatting.GRAY, "cooldown", Messages.seconds((ready - now) / 20.0D));
            return;
        }
        if (!TimeMagic.canAfford(p, Config.f(TimeConfig.GRIGORA_MANA), TimeConfig.GRIGORA_TIME.get())) {
            Messages.bar(p, ChatFormatting.RED, "no_mana_or_time");
            return;
        }
        double r = TimeConfig.GRIGORA_RADIUS.get() + (TimeMagic.fullSet(p) ? 2.0D : 0.0D);   // conjunto do Rei Mago: raio maior
        List<LivingEntity> hit = p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(r),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.distanceToSqr(p) <= r * r);
        if (hit.isEmpty()) {
            Messages.bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        TimeMagic.spend(p, Config.f(TimeConfig.GRIGORA_MANA), TimeConfig.GRIGORA_TIME.get());
        GRIGORA_READY.put(p.getUUID(), now + TimeConfig.GRIGORA_COOLDOWN_TICKS.get());
        Payloads.cooldown(p, Payloads.GRIGORA, TimeConfig.GRIGORA_COOLDOWN_TICKS.get());
        for (LivingEntity e : hit) e.addEffect(new MobEffectInstance(ChronoBubble.STASIS, ServerEvents.stasisTicks()), p);
        ServerLevel level = (ServerLevel) p.level();
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2.0D * i / 48.0D;
            level.sendParticles(ParticleTypes.ENCHANT, p.getX() + Math.cos(a) * r, p.getY() + 0.2D, p.getZ() + Math.sin(a) * r,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ChronoBubble.STASIS_START.get(), SoundSource.PLAYERS, 1.2F, 0.7F);
        TimeArts.clockCircle(level, p.position(), r, TimeArts.CLOCK_STOP, 40, null);
        if (sustained) begin(p, Payloads.GRIGORA, hit);
        else Messages.bar(p, ChatFormatting.AQUA, "grigora_hit", hit.size());
    }

    static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Map<Integer, Session>>> it = SESSIONS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Map<Integer, Session>> en = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            Map<Integer, Session> m = en.getValue();
            if (p == null || !p.isAlive()) {
                it.remove();
                continue;
            }
            double range = TimeConfig.SUSTAIN_RANGE.get();
            for (Iterator<Session> si = m.values().iterator(); si.hasNext(); ) {
                Session s = si.next();
                s.targets.removeIf(t -> !t.isAlive() || t.level() != p.level() || t.distanceToSqr(p) > range * range);
                if (s.targets.isEmpty()) {
                    si.remove();
                    PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(s.spell, false));
                    Messages.bar(p, ChatFormatting.GRAY, "sustain_off");
                }
            }
            if (m.isEmpty()) {
                it.remove();
                continue;
            }
            if (p.level().getGameTime() % 10 != 0) continue;
            int targets = 0;
            for (Session s : m.values()) targets += s.targets.size();
            float cost = Config.f(TimeConfig.SUSTAIN_MANA_PER_SECOND) * 0.5F * targets;
            if (!TimeMagic.canAfford(p, cost, 0)) {
                Messages.bar(p, ChatFormatting.RED, "sustain_no_mana");
                for (Session s : m.values()) PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(s.spell, false));
                it.remove();
                continue;
            }
            TimeMagic.spend(p, cost, 0);
            for (Session s : m.values()) {
                for (LivingEntity t : s.targets) t.addEffect(new MobEffectInstance(ChronoBubble.STASIS, 30), p);   // renova
            }
        }
    }

    static void forget(UUID player) {
        SESSIONS.remove(player);
        GRIGORA_READY.remove(player);
    }

    static void clear() {
        SESSIONS.clear();
        GRIGORA_READY.clear();
    }
}
