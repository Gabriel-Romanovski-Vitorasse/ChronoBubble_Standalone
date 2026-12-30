package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Mana Method: segurando a tecla, o mago escreve um círculo de runas com a mana natural; quanto mais tempo, maior o
 * estágio (até 3). Levar dano escrevendo quebra o círculo; solto, ele espera pela próxima magia, que pergunta o
 * {@link #stage} e o gasta com {@link #spend}. Não conhece as magias: cada escola diz se o usa
 * ({@link MagicSchool#usesManaMethod}).
 */
public final class ManaCircles {
    private static final net.minecraft.resources.Identifier SLOW = ChronoBubble.id("mana_method_slow");
    /** Depois do último estágio, com a tecla ainda apertada, o círculo fica pronto sozinho. */
    private static final int HOLD_LIMIT = 100;

    private static final class Circle {
        final long start;
        final ResourceKey<Level> dim;
        final ManaMethodRules.Place place;
        final int[] times;
        boolean ready;
        /** O último estágio anunciado (escrevendo) ou o que ficou (pronto). */
        int stage;
        long until;

        Circle(long start, ResourceKey<Level> dim, ManaMethodRules.Place place, int[] times) {
            this.start = start;
            this.dim = dim;
            this.place = place;
            this.times = times;
        }
    }

    private static final Map<UUID, Circle> CIRCLES = new HashMap<>();
    private static final Cooldowns COOLDOWN = new Cooldowns();

    private ManaCircles() {
    }

    private static boolean allowed(ServerPlayer p) {
        MagicSchool school = MagicSchools.of(p);
        return ManaMethodConfig.ENABLED.get() && school != null && school.usesManaMethod() && p.isAlive() && !p.isSpectator()
                && !p.hasEffect(ChronoBubble.FROG_FORM);
    }

    /** A tecla do Mana Method foi apertada ou solta. */
    static void key(ServerPlayer p, boolean down) {
        Circle c = CIRCLES.get(p.getUUID());
        if (!down) {
            if (c != null && !c.ready) release(p, c);
            return;
        }
        if (c != null || !allowed(p) || MagicCut.blocks(p) || !COOLDOWN.ready(p, 0)) return;
        ManaMethodRules.Place place = MagicSchools.of(p).naturalMana(p);
        c = new Circle(now(p), p.level().dimension(), place, ManaMethodRules.times(ManaMethodConfig.stages(), place));
        CIRCLES.put(p.getUUID(), c);
        slow(p, true);
        sync(p, c);
        sound(p, SoundEvents.ENCHANTMENT_TABLE_USE, 0.7F, 0.7F);
    }

    /** O estágio que ampliaria uma magia lançada agora (0 = nenhum). */
    static int stage(ServerPlayer p) {
        Circle c = CIRCLES.get(p.getUUID());
        return c == null ? 0 : c.ready ? c.stage : written(p, c);
    }

    /** A magia saiu ampliada: o círculo se gasta (nada, se não havia estágio). */
    static void spend(ServerPlayer p) {
        int stage = stage(p);
        if (stage > 0) end(p, Payloads.ManaCircle.CAST, stage, ManaMethodRules.recharge(stage, ManaMethodConfig.recharges(), 0));
    }

    /** Levou dano: quebra o círculo que ainda se escreve. */
    static void hurt(ServerPlayer p) {
        Circle c = CIRCLES.get(p.getUUID());
        if (c != null && !c.ready) breakCircle(p);
    }

    /** Desfaz o círculo, escrevendo ou pronto (dano, Antimagia). Devolve se havia um. */
    static boolean breakCircle(ServerPlayer p) {
        if (!CIRCLES.containsKey(p.getUUID())) return false;
        end(p, Payloads.ManaCircle.BROKEN, stage(p), ManaMethodConfig.RECHARGE_BROKEN.get());
        sound(p, SoundEvents.GLASS_BREAK, 1.0F, 1.5F);
        return true;
    }

    private static void release(ServerPlayer p, Circle c) {
        int stage = written(p, c);
        if (stage == 0) {
            end(p, Payloads.ManaCircle.OFF, 0, 0);
            return;
        }
        c.ready = true;
        c.stage = stage;
        c.until = now(p) + ManaMethodConfig.READY_TICKS.get();
        slow(p, false);
        sync(p, c);
        sound(p, SoundEvents.BEACON_POWER_SELECT, 0.7F, 1.6F);
    }

    static void tick(MinecraftServer server) {
        for (UUID id : CIRCLES.isEmpty() ? new UUID[0] : CIRCLES.keySet().toArray(new UUID[0])) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            Circle c = CIRCLES.get(id);
            if (p == null) {
                CIRCLES.remove(id);
            } else if (!allowed(p) || p.level().dimension() != c.dim) {
                end(p, Payloads.ManaCircle.OFF, 0, 0);
            } else if (p.hasEffect(ChronoBubble.MAGIC_CUT)) {
                breakCircle(p);
            } else if (c.ready) {
                if (now(p) >= c.until) end(p, Payloads.ManaCircle.OFF, 0, ManaMethodConfig.RECHARGE_BROKEN.get());
            } else {
                int stage = written(p, c);
                if (stage != c.stage) {
                    c.stage = stage;
                    sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.7F + 0.25F * stage);
                }
                if (now(p) - c.start >= c.times[c.times.length - 1] + HOLD_LIMIT) release(p, c);
            }
        }
    }

    private static void end(ServerPlayer p, int state, int stage, int recharge) {
        CIRCLES.remove(p.getUUID());
        slow(p, false);
        if (recharge > 0) COOLDOWN.start(p, 0, recharge);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.ManaCircle(p.getId(), state, 0, stage, recharge, java.util.List.of()));
    }

    private static Payloads.ManaCircle state(ServerPlayer p, Circle c) {
        return new Payloads.ManaCircle(p.getId(), c.ready ? Payloads.ManaCircle.READY : Payloads.ManaCircle.WRITING, c.place.ordinal(), c.stage,
                (int) (c.ready ? c.until - now(p) : now(p) - c.start), Arrays.stream(c.times).boxed().toList());
    }

    private static void sync(ServerPlayer p, Circle c) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, state(p, c));
    }

    static void sendState(ServerPlayer viewer, Entity target) {
        if (target instanceof ServerPlayer p && CIRCLES.get(p.getUUID()) instanceof Circle c) PacketDistributor.sendToPlayer(viewer, state(p, c));
    }

    private static int written(ServerPlayer p, Circle c) {
        return ManaMethodRules.stage((int) (now(p) - c.start), c.times);
    }

    private static long now(ServerPlayer p) {
        return p.level().getGameTime();
    }

    private static void slow(ServerPlayer p, boolean on) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SLOW);
        if (on) speed.addTransientModifier(new AttributeModifier(SLOW, -ManaMethodConfig.SLOWNESS.get(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    static void forget(UUID player) {
        CIRCLES.remove(player);
        COOLDOWN.forget(player);
    }

    static void clear() {
        CIRCLES.clear();
        COOLDOWN.clear();
    }
}
