package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Magia da luz. Recurso: <b>Radiância</b> — a mana volta mais rápido em lugares claros (de dia, perto de tochas) e mais
 * devagar no escuro ({@link #radiance(Player)}).
 * <ul>
 *   <li>Slot 1, <b>Flecha de Luz</b>: feixe instantâneo que atravessa vários alvos (Shift: leque de 5 agulhas; Alt:
 *   carrega 1 s e solta um feixe grosso).</li>
 *   <li>Slot 2, <b>Passo de Luz</b>: teleporte até a mira (Shift: para as costas do alvo; Alt: Reflexo de Luz, desvia
 *   sozinho dos próximos golpes).</li>
 * </ul>
 * Os slots 3 a 5 (Espadas do Julgamento, Luz Curativa e Clarão) chegam na próxima etapa.
 */
public final class LightMagic {
    public static final int ARROW = 0, STEP = 1;
    /** Os nomes (ícones, textos) de cada slot. */
    public static final String[] NAMES = { "light_arrow", "light_step", "judgment_swords", "healing_light", "flash" };

    /** Jogador -> magia -> tick em que a recarga acaba. */
    private static final Map<UUID, Map<Integer, Long>> READY = new HashMap<>();
    /** Feixes grossos carregando: jogador -> tick em que disparam. */
    private static final Map<UUID, Long> CHARGING = new HashMap<>();
    /** Reflexo de Luz: quantos desvios ainda restam. */
    private static final Map<UUID, Integer> DODGES = new HashMap<>();

    private LightMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener(LightMagic::onIncomingDamage);
    }

    /** Multiplicador da recuperação de mana pela luz do lugar: do mínimo (escuro total) ao máximo (luz máxima). */
    public static float radiance(Player p) {
        int light = p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()));
        float min = Config.f(Config.RADIANCE_DARK), max = Config.f(Config.RADIANCE_BRIGHT);
        return min + (max - min) * light / 15.0F;
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        switch (spell) {
            case ARROW -> {
                if (mode == Payloads.SHIFT) needles(p);
                else if (mode == Payloads.ALT) startCharge(p);
                else arrow(p);
            }
            case STEP -> {
                if (mode == Payloads.SHIFT) behind(p);
                else if (mode == Payloads.ALT) reflex(p);
                else step(p);
            }
            default -> bar(p, ChatFormatting.GRAY, "light_soon");
        }
    }

    // ---------- comum ----------

    private static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    private static boolean ready(ServerPlayer p, int spell) {
        long now = p.level().getGameTime();
        Long ready = READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).get(spell);
        if (ready != null && now < ready) {
            bar(p, ChatFormatting.GRAY, "cooldown", String.format(java.util.Locale.ROOT, "%.1f", (ready - now) / 20.0D));
            return false;
        }
        return true;
    }

    /** Recarga pronta e mana suficiente? Se sim, gasta e começa a recarga. */
    private static boolean pay(ServerPlayer p, int spell, double mana, int cooldown) {
        if (!ready(p, spell)) return false;
        if (!TimeMagic.canAffordCharge(p, (float) mana, 0)) {
            bar(p, ChatFormatting.RED, "no_mana");
            return false;
        }
        TimeMagic.spendCharge(p, (float) mana, 0);
        READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(spell, p.level().getGameTime() + cooldown);
        Payloads.cooldown(p, spell, cooldown);
        return true;
    }

    /** De onde a luz sai: a mão de quem lança, um pouco à frente dos olhos. */
    private static Vec3 hand(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        return p.getEyePosition().add(look.scale(0.5D)).add(right.scale(0.35D)).add(0, -0.3D, 0);
    }

    /**
     * Um feixe de luz: vai em linha reta de {@code from} na direção {@code dir} até bater numa parede (ou no alcance),
     * acertando até {@code maxTargets} criaturas no caminho (as mais próximas primeiro). Devolve onde ele parou.
     */
    static Vec3 beam(ServerPlayer p, Vec3 from, Vec3 dir, double range, double width, double damage, int maxTargets) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition();
        Vec3 to = eye.add(dir.scale(range));
        HitResult wall = level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
        List<LivingEntity> hit = new ArrayList<>();
        AABB box = new AABB(eye, end).inflate(width + 1.0D);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive() && !e.isSpectator())) {
            if (e.getBoundingBox().inflate(width).clip(eye, end).isPresent() && canHurt(p, e)) hit.add(e);
        }
        hit.sort(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
        for (int i = 0; i < Math.min(maxTargets, hit.size()); i++) {
            LivingEntity e = hit.get(i);
            e.hurtServer(level, p.damageSources().indirectMagic(p, p), (float) damage);
            level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8), e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 8, 0.2D, 0.3D, 0.2D, 0.08D);
        }
        draw(level, from, end, width);
        return end;
    }

    /** Respeita o PvP do servidor e não acerta os próprios pets. */
    private static boolean canHurt(ServerPlayer p, LivingEntity e) {
        if (e instanceof Player victim) return p.canHarmPlayer(victim);
        if (e instanceof net.minecraft.world.entity.OwnableEntity pet && p.equals(pet.getOwner())) return false;
        return true;
    }

    /** O desenho do feixe: um fio de partículas brancas e douradas. */
    private static void draw(ServerLevel level, Vec3 from, Vec3 to, double width) {
        double length = from.distanceTo(to);
        int steps = (int) Math.max(2, length * (width > 0.4D ? 5 : 3));
        double spread = Math.min(0.25D, width * 0.5D);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, width > 0.4D ? 2 : 1, spread, spread, spread, 0.0D);
            if (i % 3 == 0) level.sendParticles(ParticleTypes.WAX_OFF, at.x, at.y, at.z, 1, spread, spread, spread, 0.0D);
        }
    }

    // ---------- Flecha de Luz ----------

    private static void arrow(ServerPlayer p) {
        if (!pay(p, ARROW, Config.LIGHT_ARROW_MANA.get(), Config.LIGHT_ARROW_COOLDOWN.get())) return;
        beam(p, hand(p), p.getViewVector(1.0F), Config.LIGHT_ARROW_RANGE.get(), 0.15D, Config.LIGHT_ARROW_DAMAGE.get(),
                Config.LIGHT_ARROW_PIERCE.get());
        sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.8F);
        sound(p, SoundEvents.BEACON_DEACTIVATE, 0.4F, 2.0F);
    }

    /** Shift: leque de 5 agulhas (cada uma acerta um alvo). */
    private static void needles(ServerPlayer p) {
        if (!pay(p, ARROW, Config.NEEDLE_MANA.get(), Config.LIGHT_ARROW_COOLDOWN.get())) return;
        Vec3 from = hand(p);
        for (int i = -2; i <= 2; i++) {
            Vec3 dir = Vec3.directionFromRotation(p.getXRot(), p.getYRot() + i * 9.0F);
            beam(p, from, dir, Config.LIGHT_ARROW_RANGE.get() * 0.75D, 0.1D, Config.NEEDLE_DAMAGE.get(), 1);
        }
        sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 2.0F);
        sound(p, SoundEvents.ARROW_SHOOT, 0.6F, 1.8F);
    }

    /** Alt: carrega 1 s (pode andar) e solta o feixe grosso para onde estiver olhando. */
    private static void startCharge(ServerPlayer p) {
        if (CHARGING.containsKey(p.getUUID())) return;
        if (!pay(p, ARROW, Config.RAY_MANA.get(), Config.RAY_COOLDOWN.get())) return;
        CHARGING.put(p.getUUID(), p.level().getGameTime() + 20L);
        sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.6F);
        bar(p, ChatFormatting.GOLD, "light_charging");
    }

    private static void fireRay(ServerPlayer p) {
        beam(p, hand(p), p.getViewVector(1.0F), Config.LIGHT_ARROW_RANGE.get() * 1.5D, 0.6D, Config.RAY_DAMAGE.get(), 64);
        sound(p, SoundEvents.BEACON_ACTIVATE, 1.0F, 2.0F);
        sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0F, 0.8F);
    }

    private static void sound(ServerPlayer p, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    private static void sound(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    // ---------- Passo de Luz ----------

    /** Teleporta até o ponto da mira (o bloco olhado, em cima dele, ou o ar no alcance). */
    private static void step(ServerPlayer p) {
        Vec3 dest = aimedSpot(p, Config.LIGHT_STEP_RANGE.get());
        if (dest == null) {
            bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        if (!pay(p, STEP, Config.LIGHT_STEP_MANA.get(), Config.LIGHT_STEP_COOLDOWN.get())) return;
        blink(p, dest);
    }

    /** Onde dá para chegar na mira: em cima do bloco olhado, ou no ponto mais longe que caiba antes dele. */
    private static Vec3 aimedSpot(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit instanceof net.minecraft.world.phys.BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK
                && bh.getDirection() == net.minecraft.core.Direction.UP) {
            Vec3 top = hit.getLocation();
            if (fits(p, top)) return top;
        }
        double max = hit.getType() == HitResult.Type.MISS ? range : hit.getLocation().distanceTo(eye) - 0.6D;
        for (double d = max; d >= 1.5D; d -= 0.5D) {
            Vec3 at = eye.add(look.scale(d)).subtract(0, p.getEyeHeight(), 0);
            if (fits(p, at)) return at;
        }
        return null;
    }

    private static boolean fits(ServerPlayer p, Vec3 feet) {
        return p.level().noCollision(p, p.getBoundingBox().move(feet.subtract(p.position())));
    }

    /** O teleporte em si: rastro de luz, clarão na saída e na chegada. */
    private static void blink(ServerPlayer p, Vec3 dest) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position();
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8), from.x, from.y + 1.0D, from.z, 1, 0, 0, 0, 0);
        draw(level, from.add(mid), dest.add(mid), 0.3D);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        level.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.0D, dest.z, 20, 0.3D, 0.6D, 0.3D, 0.1D);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 2.0F);
    }

    /** Shift: aparece nas costas do alvo na mira, já olhando para ele. */
    private static void behind(ServerPlayer p) {
        LivingEntity target = TimeRot.targetInSight(p, Config.LIGHT_STEP_RANGE.get());
        if (target == null) {
            bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        Vec3 back = Vec3.directionFromRotation(0.0F, target.getYRot()).scale(-(target.getBbWidth() * 0.5D + 1.0D));
        Vec3 dest = target.position().add(back);
        if (!fits(p, dest)) dest = dest.add(0, 1.0D, 0);
        if (!fits(p, dest)) {
            bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        if (!pay(p, STEP, Config.BEHIND_MANA.get(), Config.LIGHT_STEP_COOLDOWN.get())) return;
        blink(p, dest);
        Vec3 d = target.getEyePosition().subtract(p.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        p.teleportTo((ServerLevel) p.level(), dest.x, dest.y, dest.z, java.util.Set.of(), yaw, pitch, false);
    }

    /** Alt: Reflexo de Luz — por alguns segundos, os próximos golpes são desviados sozinhos. */
    private static void reflex(ServerPlayer p) {
        if (!pay(p, STEP, Config.REFLEX_MANA.get(), Config.REFLEX_COOLDOWN.get())) return;
        DODGES.put(p.getUUID(), Config.REFLEX_DODGES.get());
        p.addEffect(new MobEffectInstance(ChronoBubble.LIGHT_REFLEX, Config.REFLEX_SECONDS.get() * 20, 0, false, false, true));
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 25, 0.4D, 0.7D, 0.4D, 0.05D);
        sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0F, 2.0F);
        bar(p, ChatFormatting.GOLD, "light_reflex", Config.REFLEX_DODGES.get());
    }

    /** Com o Reflexo ativo, um golpe vindo de alguém (corpo a corpo ou projétil) é desviado: você pisca para o lado. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasEffect(ChronoBubble.LIGHT_REFLEX)) return;
        Entity from = event.getSource().getEntity();
        if (from == null || from == p) return;
        Integer left = DODGES.get(p.getUUID());
        if (left == null || left <= 0) return;
        Vec3 away = p.position().subtract(from.position());
        Vec3 side = new Vec3(-away.z, 0, away.x);
        if (side.lengthSqr() < 1.0E-4D) side = new Vec3(1, 0, 0);
        side = side.normalize().scale(p.getRandom().nextBoolean() ? 2.5D : -2.5D);
        Vec3 dest = null;
        for (Vec3 option : new Vec3[] { p.position().add(side), p.position().subtract(side), p.position().add(away.normalize().scale(2.5D)) }) {
            if (fits(p, option)) {
                dest = option;
                break;
            }
        }
        if (dest == null) return;
        event.setCanceled(true);
        blink(p, dest);
        if (left <= 1) {
            DODGES.remove(p.getUUID());
            p.removeEffect(ChronoBubble.LIGHT_REFLEX);
        } else {
            DODGES.put(p.getUUID(), left - 1);
        }
    }

    // ---------- tick, limpeza ----------

    static void tick(MinecraftServer server) {
        if (CHARGING.isEmpty()) return;
        var it = CHARGING.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive()) {
                it.remove();
                continue;
            }
            long now = p.level().getGameTime();
            if (now >= e.getValue()) {
                it.remove();
                fireRay(p);
            } else if (now % 2 == 0) {
                Vec3 h = hand(p);
                ((ServerLevel) p.level()).sendParticles(ParticleTypes.END_ROD, h.x, h.y, h.z, 3, 0.25D, 0.25D, 0.25D, 0.0D);
            }
        }
    }

    static void forget(UUID player) {
        READY.remove(player);
        CHARGING.remove(player);
        DODGES.remove(player);
    }

    static void clear() {
        READY.clear();
        CHARGING.clear();
        DODGES.clear();
    }
}
