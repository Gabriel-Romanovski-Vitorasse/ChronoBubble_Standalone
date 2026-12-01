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
 *   <li>Manto de Raios (liga/desliga): garras e grevas de energia; velocidade, ataque rápido e choque a cada golpe;</li>
 *   <li>Campo Estático (liga/desliga): quem entra fica lento e leva choques; com Shift, também desvia projéteis;</li>
 *   <li>Tempestade: vários raios em volta; Alt: sustentada enquanto houver Carga.</li>
 * </ul>
 * Alvos molhados (na água ou na chuva) levam mais dano, e cada alvo atingido devolve um pouco de Carga.
 */
public final class LightningMagic {
    /** Jogador -> magia -> tick em que a recarga acaba. */
    private static final Map<UUID, Map<Integer, Long>> READY = new HashMap<>();
    /** Jogador -> até quando ainda dá para fazer o segundo dash (Shift) sem recarga. */
    private static final Map<UUID, Long> SECOND_DASH = new HashMap<>();
    /** Quem está com o Manto de Raios ligado. */
    private static final java.util.Set<UUID> MANTLE = new java.util.HashSet<>();
    /** Quem está com o Campo Estático ligado -> desvia projéteis (ligou com Shift)? */
    private static final Map<UUID, Boolean> FIELD = new HashMap<>();
    /** Tempestade em andamento: raios que faltam (-1 = sustentada) e o próximo tick. */
    private static final Map<UUID, int[]> STORM = new HashMap<>();
    private static final java.util.Set<Integer> DEFLECTED = new java.util.HashSet<>();
    public static final int AURA_MANTLE = 0, AURA_FIELD = 1;
    private static final net.minecraft.resources.Identifier SPEED_ID = ChronoBubble.id("lightning_mantle_speed");
    private static final net.minecraft.resources.Identifier ATTACK_ID = ChronoBubble.id("lightning_mantle_attack");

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
            case LightningSpells.MANTLE -> toggleMantle(p);
            case LightningSpells.STATIC_FIELD -> toggleField(p, mode == Payloads.SHIFT);
            case LightningSpells.STORM -> storm(p, mode == Payloads.ALT);
            default -> {
            }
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
        if (TimeMagic.leggings(p)) charge = Math.round(charge * (1.0F - Config.f(Config.LEGS_TIME_DISCOUNT)));   // Vestes: menos Carga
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
        shock(p, target, damage, true);
    }

    /** {@code refund}: devolve Carga (os choques que se repetem sozinhos, como o do Campo, n\u00e3o devolvem). */
    private static void shock(ServerPlayer p, LivingEntity target, double damage, boolean refund) {
        float dmg = (float) (damage * (target.isInWaterOrRain() ? Config.WET_MULTIPLIER.get() : 1.0D));
        target.hurtServer((ServerLevel) p.level(), p.damageSources().indirectMagic(p, p), dmg);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.6D,
                target.getZ(), 14, 0.3D, 0.4D, 0.3D, 0.2D);
        int gain = Config.CHARGE_PER_HIT.get();
        if (refund && gain > 0) {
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
        Vec3 zone = target == null ? null : ChronoZone.clipLight(p.level(), hand(p), target.position().add(0, target.getBbHeight() * 0.55D, 0), p);
        if (zone != null) {                                                  // a Zona do Tempo segura o raio na borda
            end = zone;
            ChronoZone.frozenLight((ServerLevel) p.level(), zone, zone.subtract(hand(p)));
        } else if (target != null) {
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
        Vec3 dest = destination(p, Config.DASH_DISTANCE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D));   // Botas: dash mais longo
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

    // ---------- Manto de Raios ----------

    static boolean mantleOn(ServerPlayer p) {
        return MANTLE.contains(p.getUUID());
    }

    private static void aura(ServerPlayer p, int kind, boolean on) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Aura(p.getId(), kind, on));
        int spell = kind == AURA_MANTLE ? LightningSpells.MANTLE : LightningSpells.STATIC_FIELD;
        PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(spell, on));          // acende o slot na combat bar
    }

    private static void toggleMantle(ServerPlayer p) {
        if (mantleOn(p)) {
            mantleOff(p, "mantle_off");
            return;
        }
        if (!TimeMagic.canAffordCharge(p, Config.f(Config.MANTLE_MANA), Config.MANTLE_CHARGE.get())) {
            bar(p, ChatFormatting.RED, "no_mana_or_charge");
            return;
        }
        MANTLE.add(p.getUUID());
        modifier(p, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, SPEED_ID, Config.MANTLE_SPEED.get());
        modifier(p, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, ATTACK_ID, Config.MANTLE_ATTACK_SPEED.get());
        aura(p, AURA_MANTLE, true);
        ServerLevel level = (ServerLevel) p.level();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.5D, 0.8D, 0.5D, 0.4D);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.7F, 1.2F);
        bar(p, ChatFormatting.AQUA, "mantle_on");
    }

    private static void mantleOff(ServerPlayer p, String message) {
        if (!MANTLE.remove(p.getUUID())) return;
        removeModifier(p, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, SPEED_ID);
        removeModifier(p, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, ATTACK_ID);
        aura(p, AURA_MANTLE, false);
        if (message != null) bar(p, ChatFormatting.GRAY, message);
    }

    private static void modifier(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
                                 net.minecraft.resources.Identifier id, double amount) {
        var inst = p.getAttribute(attr);
        if (inst == null) return;
        inst.removeModifier(id);
        inst.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, amount,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private static void removeModifier(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
                                       net.minecraft.resources.Identifier id) {
        var inst = p.getAttribute(attr);
        if (inst != null) inst.removeModifier(id);
    }

    /** Golpe com o Manto ligado: um choque a mais e um raio curto da mão até o alvo. */
    static void onAttack(ServerPlayer p, LivingEntity target) {
        if (!mantleOn(p)) return;
        shock(p, target, Config.MANTLE_PUNCH_DAMAGE.get(), false);
        drawBolt(p, hand(p), target.position().add(0, target.getBbHeight() * 0.55D, 0), 0.05F);
    }

    // ---------- Campo Estático ----------

    private static void toggleField(ServerPlayer p, boolean deflect) {
        if (FIELD.containsKey(p.getUUID())) {
            fieldOff(p, "field_off");
            return;
        }
        if (!TimeMagic.canAffordCharge(p, Config.f(Config.FIELD_MANA), Config.FIELD_CHARGE.get())) {
            bar(p, ChatFormatting.RED, "no_mana_or_charge");
            return;
        }
        FIELD.put(p.getUUID(), deflect);
        aura(p, AURA_FIELD, true);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.9F);
        bar(p, ChatFormatting.AQUA, deflect ? "field_on_deflect" : "field_on");
    }

    private static void fieldOff(ServerPlayer p, String message) {
        if (FIELD.remove(p.getUUID()) == null) return;
        aura(p, AURA_FIELD, false);
        if (message != null) bar(p, ChatFormatting.GRAY, message);
    }

    // ---------- Tempestade ----------

    private static void storm(ServerPlayer p, boolean sustained) {
        int[] st = STORM.get(p.getUUID());
        if (st != null) {
            if (st[0] < 0) stopStorm(p, true);                                     // Alt de novo solta a sustentada
            return;
        }
        if (sustained) {
            Long ready = READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).get(LightningSpells.STORM);
            if (ready != null && p.level().getGameTime() < ready) {
                bar(p, ChatFormatting.GRAY, "cooldown", String.format(java.util.Locale.ROOT, "%.1f", (ready - p.level().getGameTime()) / 20.0D));
                return;
            }
            if (!TimeMagic.canAffordCharge(p, Config.f(Config.STORM_MANA), Config.STORM_SUSTAIN_CHARGE.get())) {
                bar(p, ChatFormatting.RED, "no_mana_or_charge");
                return;
            }
            TimeMagic.spendCharge(p, Config.f(Config.STORM_MANA), 0);
            STORM.put(p.getUUID(), new int[] { -1, (int) (p.level().getGameTime() % Integer.MAX_VALUE) });
            PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(LightningSpells.STORM, true));
            bar(p, ChatFormatting.AQUA, "storm_sustained");
        } else {
            if (!pay(p, LightningSpells.STORM, Config.STORM_MANA.get(), Config.STORM_CHARGE.get(), Config.STORM_COOLDOWN.get())) return;
            STORM.put(p.getUUID(), new int[] { Config.STORM_BOLTS.get(), (int) (p.level().getGameTime() % Integer.MAX_VALUE) });
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    private static void stopStorm(ServerPlayer p, boolean cooldown) {
        int[] st = STORM.remove(p.getUUID());
        if (st != null && st[0] < 0) {
            PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(LightningSpells.STORM, false));
            if (cooldown) startCooldown(p, LightningSpells.STORM, Config.STORM_SUSTAIN_COOLDOWN.get());
            bar(p, ChatFormatting.GRAY, "storm_off");
        }
    }

    /** Um raio da tempestade: no inimigo mais perto que ainda não levou (ou num ponto aleatório do chão em volta). */
    private static void stormBolt(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        double r = Config.STORM_RADIUS.get();
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> e != p && e.isAlive() && !e.isSpectator() && e instanceof net.minecraft.world.entity.Mob && e.distanceTo(p) <= r);
        Vec3 at;
        if (!near.isEmpty() && p.getRandom().nextInt(4) != 0) {
            LivingEntity t = near.get(p.getRandom().nextInt(near.size()));
            at = t.position();
        } else {
            double a = p.getRandom().nextDouble() * Math.PI * 2, d = 2.0D + p.getRandom().nextDouble() * (r - 2.0D);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            at = new Vec3(x + 0.5D, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5D);
        }
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.snapTo(at.x, at.y, at.z);
            bolt.setVisualOnly(!Config.SKY_FIRE.get());
            bolt.setCause(p);
            level.addFreshEntity(bolt);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(at)).inflate(2.0D),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.position().distanceTo(at) <= 2.0D + e.getBbWidth())) {
            shock(p, e, Config.STORM_DAMAGE.get(), false);
        }
    }

    // ---------- a cada tick ----------

    static void tick(net.minecraft.server.MinecraftServer server) {
        if (MANTLE.isEmpty() && FIELD.isEmpty() && STORM.isEmpty()) return;
        java.util.Set<UUID> all = new java.util.HashSet<>(MANTLE);
        all.addAll(FIELD.keySet());
        all.addAll(STORM.keySet());
        for (UUID id : all) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || !TimeMagic.lightning(p)) {
                if (p != null) {
                    mantleOff(p, null);
                    fieldOff(p, null);
                    stopStorm(p, false);
                }
                MANTLE.remove(id);
                FIELD.remove(id);
                STORM.remove(id);
                continue;
            }
            long now = p.level().getGameTime();
            if (now % 20 == 0) drainToggles(p);
            Boolean deflect = FIELD.get(id);
            if (deflect != null) fieldTick(p, now, deflect);
            int[] st = STORM.get(id);
            if (st != null && (now - st[1]) % (st[0] < 0 ? Math.max(Config.STORM_INTERVAL.get(), 8) : Config.STORM_INTERVAL.get()) == 0) {
                if (st[0] < 0) {
                    if (!TimeMagic.canAffordCharge(p, 0, Config.STORM_SUSTAIN_CHARGE.get())) {
                        bar(p, ChatFormatting.RED, "no_mana_or_charge");
                        stopStorm(p, true);
                        continue;
                    }
                    TimeMagic.spendCharge(p, 0, Config.STORM_SUSTAIN_CHARGE.get());
                    stormBolt(p);
                } else {
                    stormBolt(p);
                    if (--st[0] <= 0) STORM.remove(id);
                }
            }
        }
    }

    /** Uma vez por segundo: o Manto e o Campo cobram mana e Carga; sem o suficiente, desligam. */
    private static void drainToggles(ServerPlayer p) {
        float mana = (mantleOn(p) ? Config.f(Config.MANTLE_MANA) * (TimeMagic.fullSet(p) ? 0.5F : 1.0F) : 0)   // conjunto: Manto pela metade
                + (FIELD.containsKey(p.getUUID()) ? Config.f(Config.FIELD_MANA) : 0);
        int charge = (mantleOn(p) ? Config.MANTLE_CHARGE.get() : 0) + (FIELD.containsKey(p.getUUID()) ? Config.FIELD_CHARGE.get() : 0);
        if (charge == 0 && mana == 0) return;
        if (!TimeMagic.canAffordCharge(p, mana, charge)) {
            mantleOff(p, "lightning_drained");
            fieldOff(p, null);
            return;
        }
        TimeMagic.spendCharge(p, mana, charge);
    }

    /** Campo Estático: deixa lento (sempre) e dá choque (uma vez por segundo) em quem está dentro; desvia projéteis. */
    private static void fieldTick(ServerPlayer p, long now, boolean deflect) {
        ServerLevel level = (ServerLevel) p.level();
        double r = Config.FIELD_RADIUS.get();
        AABB area = p.getBoundingBox().inflate(r);
        if (now % 10 == 0) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area,
                    e -> e != p && e.isAlive() && !e.isSpectator() && e.distanceTo(p) <= r)) {
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 30, 1), p);
                if (now % 20 == 0) {
                    shock(p, e, Config.FIELD_DAMAGE.get(), false);
                    drawBolt(p, p.position().add(0, 1.0D, 0), e.position().add(0, e.getBbHeight() * 0.55D, 0), 0.04F);
                }
            }
        }
        if (!deflect) return;
        for (net.minecraft.world.entity.projectile.Projectile proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,
                area, e -> e.isAlive() && e.getOwner() != p && e.distanceTo(p) <= r && !DEFLECTED.contains(e.getId()))) {
            Vec3 v = proj.getDeltaMovement();
            if (v.lengthSqr() < 0.01D || v.dot(p.position().subtract(proj.position())) <= 0.0D) continue;   // só o que vem na sua direção
            proj.setDeltaMovement(v.scale(-0.6D));
            proj.needsSync = true;
            DEFLECTED.add(proj.getId());
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, proj.getX(), proj.getY(), proj.getZ(), 10, 0.1D, 0.1D, 0.1D, 0.3D);
            drawBolt(p, p.position().add(0, 1.0D, 0), proj.position(), 0.04F);
        }
        if (now % 100 == 0) DEFLECTED.clear();
    }

    /** Quem passa a ver um jogador recebe o estado do Manto e do Campo dele. */
    static void sendState(ServerPlayer viewer, net.minecraft.world.entity.Entity target) {
        if (!(target instanceof ServerPlayer t)) return;
        if (mantleOn(t)) PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(t.getId(), AURA_MANTLE, true));
        if (FIELD.containsKey(t.getUUID())) PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(t.getId(), AURA_FIELD, true));
    }

    static void forget(UUID player) {
        READY.remove(player);
        SECOND_DASH.remove(player);
        MANTLE.remove(player);
        FIELD.remove(player);
        STORM.remove(player);
    }

    static void clear() {
        READY.clear();
        SECOND_DASH.clear();
        MANTLE.clear();
        FIELD.clear();
        STORM.clear();
        DEFLECTED.clear();
    }
}
