package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.BubbleFx;
import com.gabriel.chronobubble.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Cliente: quais entidades estão congeladas (tick de início e de fim) e as ondas dos golpes em cada bolha. */
public final class ClientStasis {
    static final float POP_IN_TICKS = 6.0F;
    static final float POP_OUT_TICKS = 8.0F;
    private static final int MAX_RIPPLES = 6;

    /** id da entidade -> {tick de início, tick de fim} */
    private static final Map<Integer, long[]> TIMES = new HashMap<>();
    /** id da entidade -> ondas ativas: {dx, dy, dz, tick de início} */
    private static final Map<Integer, List<float[]>> RIPPLES = new HashMap<>();

    private ClientStasis() {
    }

    static void set(int entityId, int duration) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        long[] old = TIMES.get(entityId);
        boolean active = old != null && old[1] > now;
        if (duration <= 0) {
            if (!active) return;
            if (Config.BUBBLE_SHATTER.get()) {
                TIMES.remove(entityId);
                Entity e = mc.level.getEntity(entityId);
                if (e != null) ClientShatter.burst(e);
            } else {
                old[1] = Math.min(old[1], now + (long) POP_OUT_TICKS);
            }
            return;
        }
        long start = active ? old[0] : now;
        TIMES.put(entityId, new long[] { start, now + duration });
    }

    static boolean isFrozen(Entity entity) {
        long[] t = TIMES.get(entity.getId());
        if (t == null) return false;
        if (entity.level().getGameTime() >= t[1]) {
            TIMES.remove(entity.getId());
            if (Config.BUBBLE_SHATTER.get()) ClientShatter.burst(entity);
            return false;
        }
        return true;
    }

    /** Ids congelados agora (para percorrer sem mexer no mapa). */
    static List<Integer> frozenIds() {
        return new ArrayList<>(TIMES.keySet());
    }

    static float scale(Entity entity, float partial) {
        long[] t = TIMES.get(entity.getId());
        if (t == null) return 1.0F;
        float now = entity.level().getGameTime() + partial;
        float in;
        if (Config.BUBBLE_ENTRY.get()) {
            in = BubbleFx.easeOutBack((now - t[0]) / BubbleFx.ENTRY_TICKS);
        } else {
            float p = BubbleFx.clamp01((now - t[0]) / POP_IN_TICKS);
            in = p * p * (3.0F - 2.0F * p);
        }
        if (Config.BUBBLE_SHATTER.get()) return in;
        float o = BubbleFx.clamp01((t[1] - now) / POP_OUT_TICKS);
        return Math.min(in, o * o * (3.0F - 2.0F * o));
    }

    static float entryProgress(Entity entity, float partial) {
        long[] t = TIMES.get(entity.getId());
        if (t == null || !Config.BUBBLE_ENTRY.get()) return 1.0F;
        return BubbleFx.clamp01((entity.level().getGameTime() + partial - t[0]) / BubbleFx.ENTRY_TICKS);
    }

    static void addRipple(int entityId, float dx, float dy, float dz) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Config.BUBBLE_RIPPLES.get()) return;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-4F) return;
        List<float[]> list = RIPPLES.computeIfAbsent(entityId, k -> new ArrayList<>());
        if (list.size() >= MAX_RIPPLES) list.remove(0);
        list.add(new float[] { dx / len, dy / len, dz / len, mc.level.getGameTime() });
    }

    static List<float[]> ripples(Entity entity, float now) {
        List<float[]> list = RIPPLES.get(entity.getId());
        if (list == null) return null;
        list.removeIf(r -> now - r[3] >= BubbleFx.RIPPLE_TICKS);
        if (list.isEmpty()) {
            RIPPLES.remove(entity.getId());
            return null;
        }
        return list;
    }

    // ---------- zona do tempo ----------

    /** id do jogador -> tick em que a zona ligou. */
    private static final Map<Integer, Long> ZONES = new HashMap<>();

    static void setZone(int entityId, boolean on) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (on) ZONES.putIfAbsent(entityId, mc.level.getGameTime());
        else ZONES.remove(entityId);
    }

    static Map<Integer, Long> zones() {
        return ZONES;
    }

    static void clear() {
        ZONES.clear();
        TIMES.clear();
        RIPPLES.clear();
        ClientShatter.clear();
    }
}
