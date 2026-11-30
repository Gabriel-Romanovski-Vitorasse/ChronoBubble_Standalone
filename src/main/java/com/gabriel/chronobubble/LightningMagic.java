package com.gabriel.chronobubble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Magia do relâmpago (recurso: Carga). Slots ({@link LightningSpells}):
 * <ul>
 *   <li>Descarga: raio em linha reta; Shift: raio em cadeia; Alt: raio do céu na mira;</li>
 *   <li>Passo Relâmpago: dash; Shift: dash duplo; Alt: atravessa e fere quem estiver no caminho;</li>
 *   <li>Manto de Raios, Campo Estático e Tempestade: próxima etapa.</li>
 * </ul>
 * Alvos molhados (na água ou na chuva) levam mais dano, e cada alvo atingido devolve um pouco de Carga.
 */
public final class LightningMagic {
    /** Jogador -> magia -> tick em que a recarga acaba. */
    private static final Map<UUID, Map<Integer, Long>> READY = new HashMap<>();
    /** Jogador -> até quando ainda dá para fazer o segundo dash (Shift) sem recarga. */
    private static final Map<UUID, Long> SECOND_DASH = new HashMap<>();

    private LightningMagic() {
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        switch (spell) {
            case LightningSpells.DISCHARGE -> {
                if (mode == Payloads.SHIFT) chain(p);
                else if (mode == Payloads.ALT) skyBolt(p);
                else bolt(p);
            }
            case LightningSpells.FLASH_STEP -> {
                if (mode == Payloads.ALT) dash(p, true, false);
                else dash(p, false, mode == Payloads.SHIFT);
            }
            default -> bar(p, ChatFormatting.YELLOW, "lightning_soon",
                    Component.translatable("spell.chrono_bubble." + LightningSpells.nameOf(spell) + ".name"));
        }
    }

    // ---------- custo, recarga e mensagens ----------

    private static void bar(ServerPlayer p, ChatFormatting color, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.chrono_bubble." + key, args).withStyle(color));
    }

    /** Confere a recarga e o custo; se der, gasta e começa a recarga. A recarga é por magia (slot), não por modo. */
    private static boolean pay(ServerPlayer p, int spell, double mana, int charge, int cooldown) {
        long now = p.level().getGameTime();
        Long ready = READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).get(spell);
        if (ready != null && now < ready) {
            bar(p, ChatFormatting.GRAY, "cooldown", String.format(java.util.Locale.ROOT, "%.1f", (ready - now) / 20.0D));
            return false;
        }
        if (!TimeMagic.canAffordCharge(p, (float) mana, charge)) {
            bar(p, ChatFormatting.RED, "no_mana_or_charge");
            return false;
        }
        TimeMagic.spendCharge(p, (float) mana, charge);
        startCooldown(p, spell, cooldown);
        return true;
    }

    private static void startCooldown(ServerPlayer p, int spell, int cooldown) {
        READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(spell, p.level().getGameTime() + cooldown);
        Payloads.cooldown(p, spell, cooldown);
    }

    /** Dano elétrico: mais forte em alvos molhados; cada acerto devolve um pouco de Carga. */
    private static void shock(ServerPlayer p, LivingEntity target, double damage) {
        float dmg = (float) (damage * (target.isInWaterOrRain() ? Config.WET_MULTIPLIER.get() : 1.0D));
        target.hurtServer((ServerLevel) p.level(), p.damageSources().indirectMagic(p, p), dmg);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.6D,
                target.getZ(), 14, 0.3D, 0.4D, 0.3D, 0.2D);
        int gain = Config.CHARGE_PER_HIT.get();
        if (gain > 0) {
            TimeData d = TimeMagic.get(p);
            TimeMagic.set(p, d.withCharge(d.charge() + gain));
        }
    }

    /** Desenha um raio para quem está perto. */
    private static void drawBolt(ServerPlayer p, Vec3 from, Vec3 to, float width) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Bolt(from, to, p.getRandom().nextInt(), width));
    }

    /** De onde o raio sai: a mão de quem lança, um pouco à frente dos olhos. */
    private static Vec3 hand(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        return p.getEyePosition().add(look.scale(0.5D)).add(right.scale(0.35D)).add(0, -0.3D, 0);
    }

    // ---------- Descarga ----------

    /** Raio em linha reta até o primeiro alvo (ou parede) na mira. */
    private static void bolt(ServerPlayer p) {
        if (!pay(p, LightningSpells.DISCHARGE, Config.BOLT_MANA.get(), Config.BOLT_CHARGE.get(), Config.BOLT_COOLDOWN.get())) return;
        double range = Config.BOLT_RANGE.get();
        LivingEntity target = TimeRot.targetInSight(p, range);
        Vec3 end;
        if (target != null) {
            end = target.position().add(0, target.getBbHeight() * 0.55D, 0);
            shock(p, target, Config.BOLT_DAMAGE.get());
        } else {
            Vec3 eye = p.getEyePosition();
            HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(range)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            end = hit.getLocation();
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 10, 0.15D, 0.15D, 0.15D, 0.2D);
        }
        drawBolt(p, hand(p), end, 0.09F);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.8F);
    }

    /** Raio em cadeia: acerta o alvo na mira e salta para os mais próximos (mais longe na chuva). */
    private static void chain(ServerPlayer p) {
        LivingEntity first = TimeRot.targetInSight(p, Config.BOLT_RANGE.get());
        if (first == null) {
            bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        if (!pay(p, LightningSpells.DISCHARGE, Config.CHAIN_MANA.get(), Config.CHAIN_CHARGE.get(), Config.CHAIN_COOLDOWN.get())) return;
        double radius = Config.CHAIN_RADIUS.get() * (p.level().isRainingAt(p.blockPosition()) ? 1.5D : 1.0D);
        List<LivingEntity> hit = new ArrayList<>();
        Vec3 from = hand(p);
        LivingEntity current = first;
        while (current != null && hit.size() < Config.CHAIN_TARGETS.get()) {
            Vec3 at = current.position().add(0, current.getBbHeight() * 0.55D, 0);
            drawBolt(p, from, at, hit.isEmpty() ? 0.09F : 0.06F);
            shock(p, current, Config.CHAIN_DAMAGE.get());
            hit.add(current);
            from = at;
            LivingEntity last = current;
            current = p.level().getEntitiesOfClass(LivingEntity.class, last.getBoundingBox().inflate(radius),
                            e -> e != p && e.isAlive() && !e.isSpectator() && !hit.contains(e) && e.distanceTo(last) <= radius
                                    && last.hasLineOfSight(e))
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(last))).orElse(null);
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 1.4F);
        bar(p, ChatFormatting.AQUA, "chain_hit", hit.size());
    }

    /** Raio do céu: cai no bloco da mira (o raio do jogo, só visual) e fere quem estiver em volta. */
    private static void skyBolt(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(Config.SKY_RANGE.get())),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) {
            bar(p, ChatFormatting.GRAY, "no_target_block");
            return;
        }
        if (!pay(p, LightningSpells.DISCHARGE, Config.SKY_MANA.get(), Config.SKY_CHARGE.get(), Config.SKY_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = hit.getLocation();
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.snapTo(at.x, at.y, at.z);
            bolt.setVisualOnly(!Config.SKY_FIRE.get());
            bolt.setCause(p);
            level.addFreshEntity(bolt);
        }
        double r = Config.SKY_RADIUS.get();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(at)).inflate(r),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.position().distanceTo(at) <= r + e.getBbWidth())) {
            shock(p, e, Config.SKY_DAMAGE.get());
        }
    }

    // ---------- Passo Relâmpago ----------

    /**
     * Dash na direção da mira. {@code pierce} (Alt): fere quem estiver no caminho. {@code twin} (Shift): o primeiro dash
     * abre uma janela curta para um segundo dash sem recarga (dá para mudar de direção no ar).
     */
    private static void dash(ServerPlayer p, boolean pierce, boolean twin) {
        long now = p.level().getGameTime();
        Long window = SECOND_DASH.remove(p.getUUID());
        boolean second = twin && window != null && now <= window;
        if (!second) {
            double mana = pierce ? Config.PIERCE_MANA.get() : Config.DASH_MANA.get();
            int charge = pierce ? Config.PIERCE_CHARGE.get() : Config.DASH_CHARGE.get();
            int cooldown = pierce ? Config.PIERCE_COOLDOWN.get() : Config.DASH_COOLDOWN.get();
            if (!pay(p, LightningSpells.FLASH_STEP, mana, charge, cooldown)) return;
        }
        Vec3 dest = destination(p, Config.DASH_DISTANCE.get());
        if (dest == null) {
            bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position();
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        if (pierce) {
            AABB path = p.getBoundingBox().expandTowards(dest.subtract(from)).inflate(0.6D);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, e -> e != p && e.isAlive() && !e.isSpectator())) {
                shock(p, e, Config.PIERCE_DAMAGE.get());
            }
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y + 1.0D, from.z, 20, 0.3D, 0.6D, 0.3D, 0.3D);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        drawBolt(p, from.add(mid), dest.add(mid), pierce ? 0.16F : 0.12F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, dest.x, dest.y + 1.0D, dest.z, 20, 0.3D, 0.6D, 0.3D, 0.3D);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.5F, 2.0F);
        if (twin && !second) SECOND_DASH.put(p.getUUID(), now + Config.DOUBLE_DASH_WINDOW.get());
    }

    /** Onde o dash termina: na direção da mira (inclusive para cima, no ar), antes de bater numa parede, onde caiba. */
    private static Vec3 destination(ServerPlayer p, double distance) {
        Vec3 look = p.getViewVector(1.0F);
        if (look.lengthSqr() < 1.0E-4D) return null;
        Vec3 eyeOff = new Vec3(0, p.getEyeHeight() * 0.5D, 0);
        Vec3 start = p.position().add(0.0D, 0.1D, 0.0D);
        HitResult wall = p.level().clip(new ClipContext(start.add(eyeOff), start.add(eyeOff).add(look.scale(distance)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double max = wall.getType() == HitResult.Type.MISS ? distance : wall.getLocation().distanceTo(start.add(eyeOff)) - 0.8D;
        for (double d = max; d >= 1.0D; d -= 0.5D) {
            Vec3 at = start.add(look.scale(d));
            if (p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position())))) return at;
        }
        return null;
    }

    static void forget(UUID player) {
        READY.remove(player);
        SECOND_DASH.remove(player);
    }

    static void clear() {
        READY.clear();
        SECOND_DASH.clear();
    }
}
