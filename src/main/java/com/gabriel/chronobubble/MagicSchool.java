package com.gabriel.chronobubble;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * Uma magia do mod (Tempo, Relâmpago, Transmutação, Luz, Estrela, Antimagia) vista pelo servidor. O mod só conversa com
 * as magias por aqui ({@link MagicSchools}): para criar uma magia nova, basta implementar esta interface e registrá-la,
 * sem mexer em {@link Payloads} nem em {@link ServerEvents}.
 */
public interface MagicSchool {
    /** O id da magia ({@link Magic}), o mesmo guardado no jogador. */
    String id();

    /** O jogador apertou a tecla da magia {@code spell} (slot 0 a 4) no modo {@code mode} ({@link Payloads#NORMAL} etc.). */
    void onCast(ServerPlayer p, int spell, int mode);

    /** Aceita o círculo de runas do Mana Method ({@link ManaCircles})? */
    default boolean usesManaMethod() {
        return false;
    }

    /** A mana natural do lugar para esta magia: a do bioma, a não ser que ela tenha outra fonte (a chuva, no Relâmpago). */
    default ManaMethodRules.Place naturalMana(ServerPlayer p) {
        return NaturalMana.at(p);
    }

    /** O jogador soltou a tecla (magias de segurar). */
    default void onRelease(ServerPlayer p, int spell) {
    }

    /** O Corte da Magia: desliga o que está ligado, armado ou a caminho no jogador, sem mexer nas recargas. */
    default void interrupt(ServerPlayer p) {
    }

    /** A cada tick do servidor (para todos os jogadores). */
    default void tick(MinecraftServer server) {
    }

    /** O jogador saiu: esquece o que era dele. */
    default void forget(ServerPlayer p) {
        forget(p.getUUID());
    }

    default void forget(UUID player) {
    }

    /** O servidor está fechando: esquece tudo. */
    default void clear() {
    }

    /** {@code viewer} começou a ver {@code target}: manda o que ele precisa para desenhar a magia que está ativa. */
    default void sendState(ServerPlayer viewer, Entity target) {
    }
}
