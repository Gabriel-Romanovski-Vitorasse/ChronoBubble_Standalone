package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

import static com.gabriel.chronobubble.Payloads.ALT;
import static com.gabriel.chronobubble.Payloads.GRIGORA;
import static com.gabriel.chronobubble.Payloads.HOP;
import static com.gabriel.chronobubble.Payloads.SHIFT;
import static com.gabriel.chronobubble.Payloads.STASIS;
import static com.gabriel.chronobubble.Payloads.STEAL;
import static com.gabriel.chronobubble.Payloads.ZONE;

/** Magia do Tempo: Chrono Stasis, Time Steal, Time Hop, Zona do Tempo e Grigora, com as variações de Shift e Alt. */
final class TimeSchool implements MagicSchool {
    @Override
    public String id() {
        return Magic.TIME;
    }

    @Override
    public void onCast(ServerPlayer p, int spell, int mode) {
        // lançar de novo um sustentado que já está ativo solta ele (Alt no Stasis, Shift no Grigora)
        if ((spell == STASIS && mode == ALT || spell == GRIGORA && mode == SHIFT) && Sustain.active(p, spell)) {
            Sustain.stop(p, spell);
            return;
        }
        switch (spell) {
            case STASIS -> {
                if (mode == SHIFT) ServerEvents.throwOrb(p, false);
                else if (mode == ALT) ServerEvents.throwOrb(p, true);
                else ServerEvents.armPunch(p);
            }
            case HOP -> {
                if (mode == SHIFT) TimeArts.accelerate(p);
                else if (mode == ALT) TimeArts.decay(p);
                else TimeHop.cast(p);
            }
            case ZONE -> {
                if (mode == SHIFT) TimeArts.reversal(p);
                else ChronoZone.toggle(p);
            }
            case GRIGORA -> {
                if (mode == ALT) TimeArts.anastasis(p);
                else Sustain.grigora(p, mode == SHIFT);
            }
            case STEAL -> {
                if (mode == SHIFT) TimeSteal.throwOrb(p);
                else if (mode == ALT) TimeRot.cast(p);
                else TimeSteal.arm(p);
            }
            default -> {
            }
        }
    }

    @Override
    public void tick(MinecraftServer server) {
        TimeRot.tick(server);
        TimeArts.tick(server);
        ChronoZone.tick(server);
        Sustain.tick(server);
    }

    @Override
    public void forget(ServerPlayer p) {
        forget(p.getUUID());
        ChronoZone.forget(p);
    }

    @Override
    public void interrupt(ServerPlayer p) {
        TimeSteal.interrupt(p);
        ServerEvents.disarm(p);
    }

    @Override
    public void forget(UUID player) {
        TimeSteal.forget(player);
        TimeHop.forget(player);
        TimeArts.forget(player);
        Sustain.forget(player);
    }

    @Override
    public void clear() {
        TimeRot.clear();
        TimeArts.clear();
        TimeAging.clear();
        ChronoZone.clear();
        Sustain.clear();
    }

    @Override
    public void sendState(ServerPlayer viewer, Entity target) {
        ChronoZone.sendState(viewer, target);
    }
}
