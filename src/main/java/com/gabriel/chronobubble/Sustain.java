package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Grigora e o Chrono Stasis sustentado.
 * <ul>
 *   <li>Grigora: congela todos em volta do jogador de uma vez.</li>
 *   <li>Sustentado (Alt + esfera, Alt + Grigora): os alvos ficam congelados enquanto o jogador segura a tecla, gastando
 *   mana por segundo por alvo. Soltar a tecla, ficar sem mana ou o alvo se afastar demais solta.</li>
 * </ul>
 * O sustentado e o Grigora não avançam o tempo no fim (só o Chrono Stasis normal faz isso).
 */
public final class Sustain {
    /** Jogador -> teclas de magia seguradas agora (para o sustentado). */
    private static final Map<UUID, Set<Integer>> HOLDING = new HashMap<>();
    private static final Map<UUID, Long> GRIGORA_READY = new HashMap<>();

    private static final class Session {
        final int spell;
        final List<LivingEntity> targets = new ArrayList<>();
        /** At\u00e9 este tick, n\u00e3o solta mesmo sem o aviso de "tecla segurada" (ele pode chegar logo depois). */
        final long grace;

        Session(int spell, long grace) {
            this.spell = spell;
            this.grace = grace;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final int GRACE_TICKS = 6;

    private Sustain() {
    }

    static void hold(ServerPlayer p, int spell, boolean down) {
        Set<Integer> keys = HOLDING.computeIfAbsent(p.getUUID(), k -> new HashSet<>());
        if (down) keys.add(spell); else keys.remove(spell);
    }

    static boolean holds(ServerPlayer p, int spell) {
        Set<Integer> keys = HOLDING.get(p.getUUID());
        return keys != null && keys.contains(spell);
    }

    /** Começa (ou soma alvos a) um sustentado do jogador. */
    static void begin(ServerPlayer p, int spell, List<LivingEntity> targets) {
        Session s = SESSIONS.computeIfAbsent(p.getUUID(), k -> new Session(spell, p.level().getGameTime() + GRACE_TICKS));
        for (LivingEntity t : targets) if (!s.targets.contains(t)) s.targets.add(t);
        TimeSteal.bar(p, ChatFormatting.AQUA, "sustain_on", s.targets.size());
    }

    static void grigora(ServerPlayer p, boolean sustained) {
        long now = p.level().getGameTime();
        Long ready = GRIGORA_READY.get(p.getUUID());
        if (ready != null && now < ready) {
            TimeSteal.bar(p, ChatFormatting.GRAY, "cooldown", TimeSteal.seconds((ready - now) / 20.0D));
            return;
        }
        if (!TimeMagic.canAfford(p, Config.f(Config.GRIGORA_MANA), Config.GRIGORA_TIME.get())) {
            TimeSteal.bar(p, ChatFormatting.RED, "no_mana_or_time");
            return;
        }
        double r = Config.GRIGORA_RADIUS.get();
        List<LivingEntity> hit = p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(r),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.distanceToSqr(p) <= r * r);
        if (hit.isEmpty()) {
            TimeSteal.bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        TimeMagic.spend(p, Config.f(Config.GRIGORA_MANA), Config.GRIGORA_TIME.get());
        GRIGORA_READY.put(p.getUUID(), now + Config.GRIGORA_COOLDOWN_TICKS.get());
        Payloads.cooldown(p, Payloads.GRIGORA, Config.GRIGORA_COOLDOWN_TICKS.get());
        for (LivingEntity e : hit) e.addEffect(new MobEffectInstance(ChronoBubble.STASIS, ServerEvents.stasisTicks()), p);
        ServerLevel level = (ServerLevel) p.level();
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2.0D * i / 48.0D;
            level.sendParticles(ParticleTypes.ENCHANT, p.getX() + Math.cos(a) * r, p.getY() + 0.2D, p.getZ() + Math.sin(a) * r,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ChronoBubble.STASIS_START.get(), SoundSource.PLAYERS, 1.2F, 0.7F);
        if (sustained) begin(p, Payloads.GRIGORA, hit);
        else TimeSteal.bar(p, ChatFormatting.AQUA, "grigora_hit", hit.size());
    }

    static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Session>> it = SESSIONS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Session> en = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            Session s = en.getValue();
            if (p == null || !p.isAlive() || !holds(p, s.spell) && p.level().getGameTime() > s.grace) {
                if (p != null) TimeSteal.bar(p, ChatFormatting.GRAY, "sustain_off");
                it.remove();
                continue;
            }
            double range = Config.SUSTAIN_RANGE.get();
            s.targets.removeIf(t -> !t.isAlive() || t.level() != p.level() || t.distanceToSqr(p) > range * range);
            if (s.targets.isEmpty()) {
                TimeSteal.bar(p, ChatFormatting.GRAY, "sustain_off");
                it.remove();
                continue;
            }
            if (p.level().getGameTime() % 10 != 0) continue;
            float cost = Config.f(Config.SUSTAIN_MANA_PER_SECOND) * 0.5F * s.targets.size();
            if (!TimeMagic.canAfford(p, cost, 0)) {
                TimeSteal.bar(p, ChatFormatting.RED, "sustain_no_mana");
                it.remove();
                continue;
            }
            TimeMagic.spend(p, cost, 0);
            for (LivingEntity t : s.targets) t.addEffect(new MobEffectInstance(ChronoBubble.STASIS, 30), p);   // renova
        }
    }

    static void forget(UUID player) {
        HOLDING.remove(player);
        SESSIONS.remove(player);
        GRIGORA_READY.remove(player);
    }

    static void clear() {
        HOLDING.clear();
        SESSIONS.clear();
        GRIGORA_READY.clear();
    }
}
