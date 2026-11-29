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
    public static final String VERSION = "1";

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

    /** Cliente -> servidor: a tecla de Chrono Stasis foi apertada ({@code thrown} = com Shift: arremessar). */
    public record Cast(boolean thrown) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(ChronoBubble.id("cast"));
        public static final StreamCodec<ByteBuf, Cast> CODEC = ByteBufCodecs.BOOL.map(Cast::new, Cast::thrown);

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
            if (ctx.player() instanceof ServerPlayer p) {
                if (cast.thrown()) ServerEvents.throwOrb(p); else ServerEvents.armPunch(p);
            }
        });
    }
}
