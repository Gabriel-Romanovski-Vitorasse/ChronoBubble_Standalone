package com.gabriel.chronobubble;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Pacotes do mod. Os que vão para o cliente são tratados em {@code ClientSetup} (só existe no cliente).
 * Versão do protocolo: suba sempre que um pacote mudar de formato.
 */
public final class Payloads {
    public static final String VERSION = "2";

    private Payloads() {
    }

    /** Servidor -> cliente: a entidade ficou congelada por {@code ticks} (0 = acabou). */
    public record Stasis(int entityId, int ticks) implements CustomPacketPayload {
        public static final Type<Stasis> TYPE = new Type<>(ChronoBubble.id("stasis"));
        public static final StreamCodec<ByteBuf, Stasis> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Stasis::entityId, ByteBufCodecs.VAR_INT, Stasis::ticks, Stasis::new);

        @Override
        public Type<Stasis> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: um golpe atingiu a bolha vindo da direção (dx, dy, dz) a partir do centro. */
    public record Ripple(int entityId, float dx, float dy, float dz) implements CustomPacketPayload {
        public static final Type<Ripple> TYPE = new Type<>(ChronoBubble.id("ripple"));
        public static final StreamCodec<ByteBuf, Ripple> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Ripple::entityId, ByteBufCodecs.FLOAT, Ripple::dx, ByteBufCodecs.FLOAT, Ripple::dy,
                ByteBufCodecs.FLOAT, Ripple::dz, Ripple::new);

        @Override
        public Type<Ripple> type() {
            return TYPE;
        }
    }

    /** Magias e modificadores do pacote {@link Cast}. */
    public static final int STASIS = 0, STEAL = 1;
    public static final int NORMAL = 0, SHIFT = 1, ALT = 2;

    /** Cliente -> servidor: a tecla de uma magia foi apertada, sozinha, com Shift ou com Alt. */
    public record Cast(int spell, int mode) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(ChronoBubble.id("cast"));
        public static final StreamCodec<ByteBuf, Cast> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cast::spell, ByteBufCodecs.VAR_INT, Cast::mode, Cast::new);

        @Override
        public Type<Cast> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar(VERSION);
        r.playToClient(Stasis.TYPE, Stasis.CODEC);
        r.playToClient(Ripple.TYPE, Ripple.CODEC);
        r.playToServer(Cast.TYPE, Cast.CODEC, Payloads::onCast);
    }

    private static void onCast(Cast cast, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (cast.spell() == STASIS) {
                if (cast.mode() == SHIFT) ServerEvents.throwOrb(p); else ServerEvents.armPunch(p);
            } else if (cast.spell() == STEAL) {
                if (cast.mode() == SHIFT) TimeSteal.throwOrb(p);
                else if (cast.mode() == ALT) TimeRot.cast(p);
                else TimeSteal.arm(p);
            }
        });
    }
}
