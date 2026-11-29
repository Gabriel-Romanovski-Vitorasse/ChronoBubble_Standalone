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
    public static final String VERSION = "5";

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
    public static final int STASIS = 0, STEAL = 1, HOP = 2, ZONE = 3, GRIGORA = 4;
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

    /** Cliente -> servidor: a tecla de uma magia foi apertada ou solta (para o sustentado). */
    public record Hold(int spell, boolean down) implements CustomPacketPayload {
        public static final Type<Hold> TYPE = new Type<>(ChronoBubble.id("hold"));
        public static final StreamCodec<ByteBuf, Hold> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Hold::spell, ByteBufCodecs.BOOL, Hold::down, Hold::new);

        @Override
        public Type<Hold> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: a zona do tempo deste jogador ligou ou desligou. */
    public record Zone(int entityId, boolean on) implements CustomPacketPayload {
        public static final Type<Zone> TYPE = new Type<>(ChronoBubble.id("zone"));
        public static final StreamCodec<ByteBuf, Zone> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Zone::entityId, ByteBufCodecs.BOOL, Zone::on, Zone::new);

        @Override
        public Type<Zone> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: bolha-fantasma do Time Hop, que se parte no lugar de onde o jogador saiu. */
    public record Ghost(double x, double y, double z, float radius) implements CustomPacketPayload {
        public static final Type<Ghost> TYPE = new Type<>(ChronoBubble.id("ghost"));
        public static final StreamCodec<ByteBuf, Ghost> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Ghost::x, ByteBufCodecs.DOUBLE, Ghost::y, ByteBufCodecs.DOUBLE, Ghost::z,
                ByteBufCodecs.FLOAT, Ghost::radius, Ghost::new);

        @Override
        public Type<Ghost> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: uma magia entrou em recarga por {@code ticks} (para a combat bar). */
    public record Cooldown(int spell, int ticks) implements CustomPacketPayload {
        public static final Type<Cooldown> TYPE = new Type<>(ChronoBubble.id("cooldown"));
        public static final StreamCodec<ByteBuf, Cooldown> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cooldown::spell, ByteBufCodecs.VAR_INT, Cooldown::ticks, Cooldown::new);

        @Override
        public Type<Cooldown> type() {
            return TYPE;
        }
    }

    /** Avisa o pr\u00f3prio jogador de que uma magia entrou em recarga. */
    static void cooldown(ServerPlayer p, int spell, int ticks) {
        if (ticks > 0) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new Cooldown(spell, ticks));
    }

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar(VERSION);
        r.playToClient(Stasis.TYPE, Stasis.CODEC);
        r.playToClient(Ripple.TYPE, Ripple.CODEC);
        r.playToServer(Cast.TYPE, Cast.CODEC, Payloads::onCast);
        r.playToServer(Hold.TYPE, Hold.CODEC, (h, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p && (!h.down() || TimeMagic.awakened(p))) Sustain.hold(p, h.spell(), h.down());
        }));
        r.playToClient(Zone.TYPE, Zone.CODEC);
        r.playToClient(Ghost.TYPE, Ghost.CODEC);
        r.playToClient(Cooldown.TYPE, Cooldown.CODEC);
    }

    private static void onCast(Cast cast, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (!TimeMagic.awakened(p)) {
                p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("msg.chrono_bubble.not_awakened")
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
                return;
            }
            if (cast.spell() == STASIS) {
                if (cast.mode() == SHIFT) ServerEvents.throwOrb(p, false);
                else if (cast.mode() == ALT) ServerEvents.throwOrb(p, true);
                else ServerEvents.armPunch(p);
            } else if (cast.spell() == HOP) {
                TimeHop.cast(p);
            } else if (cast.spell() == ZONE) {
                ChronoZone.toggle(p);
            } else if (cast.spell() == GRIGORA) {
                Sustain.grigora(p, cast.mode() == ALT);
            } else if (cast.spell() == STEAL) {
                if (cast.mode() == SHIFT) TimeSteal.throwOrb(p);
                else if (cast.mode() == ALT) TimeRot.cast(p);
                else TimeSteal.arm(p);
            }
        });
    }
}
