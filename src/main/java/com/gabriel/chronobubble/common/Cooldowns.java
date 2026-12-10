package com.gabriel.chronobubble.common;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Recargas de uma magia: para cada jogador, até quando cada habilidade (identificada por um número) fica em recarga.
 * Cada magia tem a sua instância; o tempo é o do mundo do jogador (ticks).
 */
public final class Cooldowns {
    private final Map<UUID, Map<Integer, Long>> until = new HashMap<>();

    /** A recarga acabou? Se não, avisa na barra quanto falta. */
    public boolean ready(ServerPlayer p, int key) {
        long left = remaining(p, key);
        if (left <= 0) return true;
        Messages.bar(p, ChatFormatting.GRAY, "cooldown", Messages.seconds(left / 20.0D));
        return false;
    }

    /** Ticks que faltam (0 se já está pronta). */
    public long remaining(ServerPlayer p, int key) {
        Map<Integer, Long> m = until.get(p.getUUID());
        Long at = m == null ? null : m.get(key);
        return at == null ? 0 : Math.max(0, at - p.level().getGameTime());
    }

    /** Começa a recarga de {@code ticks} a partir de agora. */
    public void start(ServerPlayer p, int key, int ticks) {
        until.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(key, p.level().getGameTime() + ticks);
    }

    public void forget(UUID player) {
        until.remove(player);
    }

    public void clear() {
        until.clear();
    }
}
