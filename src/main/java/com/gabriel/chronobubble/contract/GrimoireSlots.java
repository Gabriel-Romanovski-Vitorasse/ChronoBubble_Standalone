package com.gabriel.chronobubble.contract;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Salvo na dimensão do grimório: a ilha de cada jogador, do começo da luta até os itens soltos nela voltarem para ele.
 * Se o servidor cair no meio, a ilha continua dele até ele entrar de novo.
 */
final class GrimoireSlots extends SavedData {
    private static final Codec<GrimoireSlots> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).fieldOf("islands").codec()
            .xmap(GrimoireSlots::new, d -> Map.copyOf(d.islands));
    private static final SavedDataType<GrimoireSlots> TYPE = new SavedDataType<>(ChronoBubble.id("grimoire_islands"), () -> new GrimoireSlots(Map.of()), CODEC);

    private final Map<UUID, Integer> islands;

    private GrimoireSlots(Map<UUID, Integer> islands) {
        this.islands = new HashMap<>(islands);
    }

    static GrimoireSlots of(ServerLevel inside) {
        return inside.getDataStorage().computeIfAbsent(TYPE);
    }

    /** A ilha que ainda é deste jogador, ou null. */
    Integer get(UUID player) {
        return islands.get(player);
    }

    /** A ilha dele, ou a primeira que não é de ninguém. */
    int take(UUID player) {
        Integer mine = islands.get(player);
        if (mine != null) return mine;
        int slot = 0;
        while (islands.containsValue(slot)) slot++;
        islands.put(player, slot);
        setDirty();
        return slot;
    }

    void free(UUID player) {
        if (islands.remove(player) != null) setDirty();
    }
}
