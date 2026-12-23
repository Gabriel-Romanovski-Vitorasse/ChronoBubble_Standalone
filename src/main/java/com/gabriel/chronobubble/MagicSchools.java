package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.LinkedHashMap;
import java.util.Map;

/** O registro das magias do mod: acha a magia de um jogador e repassa os eventos do servidor para todas. */
public final class MagicSchools {
    private static final Map<String, MagicSchool> SCHOOLS = new LinkedHashMap<>();

    static {
        register(new TimeSchool());
        register(new LightningSchool());
        register(new TransmutationSchool());
        register(new LightSchool());
        register(new StarSchool());
        register(new AntimagicSchool());
        register(new SpatialSchool());
    }

    private MagicSchools() {
    }

    public static void register(MagicSchool school) {
        SCHOOLS.put(school.id(), school);
    }

    /** A magia do jogador, ou null se ele ainda não despertou nenhuma. */
    public static MagicSchool of(ServerPlayer p) {
        return SCHOOLS.get(TimeMagic.magic(p));
    }

    public static void tick(MinecraftServer server) {
        for (MagicSchool s : SCHOOLS.values()) s.tick(server);
    }

    public static void forget(ServerPlayer p) {
        for (MagicSchool s : SCHOOLS.values()) s.forget(p);
    }

    public static void clear() {
        for (MagicSchool s : SCHOOLS.values()) s.clear();
    }

    public static void sendState(ServerPlayer viewer, Entity target) {
        for (MagicSchool s : SCHOOLS.values()) s.sendState(viewer, target);
        ManaCircles.sendState(viewer, target);
    }
}
