package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
 *   <li>Descarga: raio em linha reta; Shift: raio que persegue; Alt: raio do céu na mira;</li>
 *   <li>Passo Relâmpago: dash; Shift: dash duplo; Alt: atravessa e fere quem estiver no caminho;</li>
 *   <li>Manto de Raios (liga/desliga): garras e grevas de energia; velocidade, ataque rápido e choque a cada golpe;</li>
 *   <li>Campo Estático (liga/desliga): quem entra fica lento e leva choques; com Shift, também desvia projéteis;</li>
 *   <li>Tempestade: vários raios em volta; Alt: sustentada enquanto houver Carga.</li>
 * </ul>
 * Alvos molhados (na água ou na chuva) levam mais dano, e cada alvo atingido devolve um pouco de Carga. O Eletrizado
 * ({@link LightningStatic}) liga um golpe ao outro.
 */
public final class LightningMagic {
    /** Jogador -> magia -> tick em que a recarga acaba. */
    static final Cooldowns COOLDOWNS = new Cooldowns();
    /** Passos sem custo que ainda dá para fazer no mesmo modo (o segundo do Shift e os do Mana Method), até {@code until}. */
    private record FreeDash(int mode, long until, int left) {
    }

    private static final Map<UUID, FreeDash> FREE_DASH = new HashMap<>();
    /** Quem está com o Manto de Raios ligado -> o estágio do Mana Method com que ligou. */
    private static final Map<UUID, Integer> MANTLE = new HashMap<>();

    /** Campo Estático ligado: desvia projéteis (ligou com Shift)? E o estágio com que ligou. */
    private record Field(boolean deflect, int stage) {
        double radius() {
            return LightningAmp.field(stage, LightningConfig.FIELD_RADIUS.get());
        }
    }

    private static final Map<UUID, Field> FIELD = new HashMap<>();
    /** Tempestade em andamento: raios que faltam (-1 = sustentada), o próximo tick e o estágio. */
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
                if (mode == Payloads.SHIFT) LightningHoming.tenjolia(p);
                else if (mode == Payloads.ALT) LightningSky.astrauza(p);
                else bolt(p);
            }
            case LightningSpells.FLASH_STEP -> {
                if (mode == Payloads.ALT && mantleOn(p)) LightningCharge.keraunos(p);     // com o Manto: Keraunos
                else dash(p, mode);
            }
            case LightningSpells.MANTLE -> {
                if (mode == Payloads.SHIFT) LightningOrbs.downOrb(p);
                else if (mode == Payloads.ALT) LightningOrbs.barrage(p);
                else toggleMantle(p);
            }
            case LightningSpells.STATIC_FIELD -> {
                if (mode == Payloads.ALT) LightningOrbs.salimStart(p);
                else toggleField(p, mode == Payloads.SHIFT);
            }
            case LightningSpells.STORM -> {
                if (mode == Payloads.SHIFT) LightningCircles.nadaras(p);
                else storm(p, mode == Payloads.ALT);
            }
            default -> {
            }
        }
    }

    // ---------- custo, recarga e mensagens ----------

    /** Chove (ou troveja) no mago? */
    static boolean rainingOn(ServerPlayer p) {
        return p.level().isRainingAt(p.blockPosition()) || p.level().isRainingAt(p.blockPosition().above());
    }

    /**
     * Confere a recarga e o custo; se der, gasta e começa a recarga. A recarga é por magia (slot), não por modo. Com o círculo
     * do Mana Method, a natureza paga a parte dela da mana e da Carga, e ele se gasta só se a magia saiu. Devolve o estágio
     * (0 = sem círculo), ou -1 se não deu para pagar.
     */
    static int pay(ServerPlayer p, int spell, double mana, int charge, int cooldown) {
        if (!COOLDOWNS.ready(p, spell)) return -1;
        int stage = ManaCircles.stage(p);
        mana = ManaMethodRules.manaCost(mana, stage);
        charge = ManaMethodRules.chargeCost(charge, stage);
        if (TimeMagic.leggings(p)) charge = Math.round(charge * (1.0F - Config.f(CoreConfig.LEGS_TIME_DISCOUNT)));   // Vestes: menos Carga
        if (!TimeMagic.canAffordCharge(p, (float) mana, charge)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana_or_charge");
            return -1;
        }
        TimeMagic.spendCharge(p, (float) mana, charge);
        startCooldown(p, spell, cooldown);
        ManaCircles.spend(p);
        return stage;
    }

    private static void startCooldown(ServerPlayer p, int spell, int cooldown) {
        COOLDOWNS.start(p, spell, cooldown);
        Payloads.cooldown(p, spell, cooldown);
    }

    /**
     * Dano elétrico: mais forte em alvos molhados; cada acerto devolve um pouco de Carga. Só em quem o mago pode ferir, e
     * cada um conta, mesmo logo depois de outro (a rajada e a Tempestade chegam juntas).
     */
    static void shock(ServerPlayer p, LivingEntity target, double damage) {
        shock(p, target, damage, true);
    }

    /** {@code refund}: devolve Carga (os choques que se repetem sozinhos, como o do Campo, n\u00e3o devolvem). */
    static void shock(ServerPlayer p, LivingEntity target, double damage, boolean refund) {
        if (!Combat.canHurt(p, target)) return;
        ServerLevel level = (ServerLevel) target.level();                          // o do golpe: o mago pode ter trocado de dimensão
        float dmg = (float) (damage * (target.isInWaterOrRain() ? LightningConfig.WET_MULTIPLIER.get() : 1.0D));
        target.damageCooldownTime = 0;
        target.hurtServer(level, p.damageSources().indirectMagic(p, p), dmg);
        hitFx(level, LightningStatic.middle(target), 0.55F + target.getBbWidth() * 0.4F);
        int gain = LightningConfig.CHARGE_PER_HIT.get();
        if (refund && gain > 0) {
            TimeData d = TimeMagic.get(p);
            TimeMagic.set(p, d.withCharge(d.charge() + gain));
        }
    }

    /** Manda um efeito a quem está perto de {@code at}. */
    static void fx(ServerLevel level, Vec3 at, int kind, int id, Vec3 a, Vec3 b, float size, int ticks) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 128.0D, new Payloads.LightningFx(kind, id, a, b, size, ticks));
    }

    /** Manda um efeito preso ao mago, a ele e a quem o vê. */
    static void fxOn(ServerPlayer p, int kind, Vec3 a, Vec3 b, float size, int ticks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.LightningFx(kind, p.getId(), a, b, size, ticks));
    }

    /** Pontas de raio estourando onde ele bate. */
    static void hitFx(ServerLevel level, Vec3 at, float size) {
        fx(level, at, Payloads.LightningFx.HIT, 0, at, Vec3.ZERO, size, 5);
    }

    /** Desenha um raio para quem está perto. */
    static void drawBolt(ServerPlayer p, Vec3 from, Vec3 to, float width) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Bolt(from, to, p.getRandom().nextInt(), width));
    }

    /** Desenha um raio para quem est\u00e1 perto de um ponto (sem precisar de jogador). */
    static void drawBoltAt(ServerLevel level, Vec3 from, Vec3 to, float width) {
        PacketDistributor.sendToPlayersNear(level, null, to.x, to.y, to.z, 96.0D, new Payloads.Bolt(from, to, level.getRandom().nextInt(), width));
    }

    /** De onde o raio sai: a mão de quem lança, um pouco à frente dos olhos. */
    static Vec3 hand(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        return p.getEyePosition().add(look.scale(0.5D)).add(right.scale(0.35D)).add(0, -0.3D, 0);
    }

    // ---------- Descarga ----------

    /** Raio em linha reta até o primeiro alvo (ou parede) na mira. */
    private static void bolt(ServerPlayer p) {
        int stage = pay(p, LightningSpells.DISCHARGE, LightningConfig.BOLT_MANA.get(), LightningConfig.BOLT_CHARGE.get(), LightningConfig.BOLT_COOLDOWN.get());
        if (stage < 0) return;
        double range = LightningAmp.boltRange(stage, LightningConfig.BOLT_RANGE.get()), damage = LightningAmp.boltDamage(stage, LightningConfig.BOLT_DAMAGE.get());
        LivingEntity target = SpatialAim.entity(p, range);
        Vec3 end;
        Vec3 zone = target == null ? null : ChronoZone.clipLight(p.level(), hand(p), target.position().add(0, target.getBbHeight() * 0.55D, 0), p);
        if (zone != null) {                                                  // a Zona do Tempo segura o raio na borda
            end = zone;
            ChronoZone.frozenLight((ServerLevel) p.level(), zone, zone.subtract(hand(p)));
        } else if (target != null) {
            end = target.position().add(0, target.getBbHeight() * 0.55D, 0);
            int jumps = LightningAmp.jumps(stage, LightningStatic.charged(p, target), LightningConfig.JUMPS.get());
            shock(p, target, damage);
            LightningStatic.jump(p, target, jumps, damage * LightningConfig.JUMP_DAMAGE.get());
        } else {
            Vec3 eye = p.getEyePosition();
            HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(range)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            end = hit.getLocation();
            if (hit.getType() != HitResult.Type.MISS) hitFx((ServerLevel) p.level(), end, 0.6F);
        }
        drawBolt(p, hand(p), end, 0.09F + 0.02F * stage);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.8F);
    }

    // ---------- Passo Relâmpago ----------

    /**
     * Dash na direção da mira. Alt: fere quem estiver no caminho. Shift: o primeiro dash abre uma janela curta para um segundo
     * sem recarga nem custo (dá para mudar de direção no ar). O círculo do Mana Method dá mais desses, em qualquer modo.
     */
    private static void dash(ServerPlayer p, int mode) {
        boolean pierce = mode == Payloads.ALT;
        long now = p.level().getGameTime();
        FreeDash window = FREE_DASH.get(p.getUUID());
        boolean free = window != null && window.mode() == mode && now <= window.until();
        if (!free && !COOLDOWNS.ready(p, LightningSpells.FLASH_STEP)) return;
        // Botas: dash mais longo. O caminho vem antes do custo: bloqueado, não gasta nada
        Vec3 dest = destination(p, LightningConfig.DASH_DISTANCE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D));
        if (dest == null) {
            Messages.bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        Vec3 from = p.position();
        List<LivingEntity> crossed = pierce ? crossed(p, from, dest, 0.6D) : List.of();
        int left = free ? window.left() - 1 : 0;
        if (!free) {
            double mana = pierce ? LightningConfig.PIERCE_MANA.get() : LightningConfig.DASH_MANA.get();
            int charge = pierce ? LightningConfig.PIERCE_CHARGE.get() : LightningConfig.DASH_CHARGE.get();
            int cooldown = pierce ? dashCooldown(p, crossed) : LightningConfig.DASH_COOLDOWN.get();
            int stage = pay(p, LightningSpells.FLASH_STEP, mana, charge, cooldown);
            if (stage < 0) return;
            left = LightningAmp.freeDashes(stage, mode == Payloads.SHIFT);
        }
        if (left > 0) FREE_DASH.put(p.getUUID(), new FreeDash(mode, now + LightningConfig.DOUBLE_DASH_WINDOW.get(), left));
        else FREE_DASH.remove(p.getUUID());
        ServerLevel level = (ServerLevel) p.level();
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        for (LivingEntity e : crossed) shock(p, e, LightningConfig.PIERCE_DAMAGE.get());
        hitFx(level, from.add(mid), 0.8F);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        drawBolt(p, from.add(mid), dest.add(mid), pierce ? 0.16F : 0.12F);
        hitFx(level, dest.add(mid), 0.8F);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.5F, 2.0F);
    }

    /** Quem o mago atravessa (e pode ferir) indo de {@code from} a {@code dest}. */
    static List<LivingEntity> crossed(ServerPlayer p, Vec3 from, Vec3 dest, double wide) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(dest.subtract(from)).inflate(wide),
                e -> e != p && e.isAlive() && !e.isSpectator() && Combat.canHurt(p, e));
    }

    /** Recarga do Passo com Alt e do Keraunos, menor por eletrizado atravessado. */
    static int dashCooldown(ServerPlayer p, List<LivingEntity> crossed) {
        int charged = (int) crossed.stream().filter(e -> LightningStatic.charged(p, e)).count();
        return LightningRules.dashCooldown(LightningConfig.PIERCE_COOLDOWN.get(), charged, LightningConfig.DASH_REFUND.get(), LightningConfig.DASH_REFUND_MAX.get());
    }

    /** Onde o dash termina: na direção da mira (inclusive para cima, no ar), antes de bater numa parede, onde caiba. */
    static Vec3 destination(ServerPlayer p, double distance) {
        return destination(p, p.getViewVector(1.0F), distance, at -> true);
    }

    /** O mesmo, na direção {@code look} e só onde {@code fits} aceita. */
    static Vec3 destination(ServerPlayer p, Vec3 look, double distance, java.util.function.Predicate<Vec3> fits) {
        if (look.lengthSqr() < 1.0E-4D) return null;
        Vec3 eyeOff = new Vec3(0, p.getEyeHeight() * 0.5D, 0);
        Vec3 start = p.position().add(0.0D, 0.1D, 0.0D);
        HitResult wall = p.level().clip(new ClipContext(start.add(eyeOff), start.add(eyeOff).add(look.scale(distance)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double max = wall.getType() == HitResult.Type.MISS ? distance : wall.getLocation().distanceTo(start.add(eyeOff)) - 0.8D;
        for (double d = max; d >= 1.0D; d -= 0.5D) {
            Vec3 at = start.add(look.scale(d));
            if (p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position()))) && fits.test(at)) return at;
        }
        return null;
    }

    // ---------- Manto de Raios ----------

    static boolean mantleOn(ServerPlayer p) {
        return MANTLE.containsKey(p.getUUID());
    }

    /** O círculo do Mana Method se gasta ao ligar o Manto ou o Campo; devolve o estágio dele. */
    private static int spendCircle(ServerPlayer p) {
        int stage = ManaCircles.stage(p);
        ManaCircles.spend(p);
        return stage;
    }

    private static void aura(ServerPlayer p, int kind, boolean on, int stage) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Aura(p.getId(), kind, on, stage));
        int spell = kind == AURA_MANTLE ? LightningSpells.MANTLE : LightningSpells.STATIC_FIELD;
        PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(spell, on));          // acende o slot na combat bar
    }

    private static void toggleMantle(ServerPlayer p) {
        if (mantleOn(p)) {
            mantleOff(p, "mantle_off");
            return;
        }
        if (!TimeMagic.canAffordCharge(p, Config.f(LightningConfig.MANTLE_MANA), LightningConfig.MANTLE_CHARGE.get())) {
            Messages.bar(p, ChatFormatting.RED, "no_mana_or_charge");
            return;
        }
        int stage = spendCircle(p);
        MANTLE.put(p.getUUID(), stage);
        modifier(p, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, SPEED_ID, LightningConfig.MANTLE_SPEED.get());
        modifier(p, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, ATTACK_ID, LightningConfig.MANTLE_ATTACK_SPEED.get());
        aura(p, AURA_MANTLE, true, stage);
        ServerLevel level = (ServerLevel) p.level();
        hitFx(level, LightningStatic.middle(p), 1.5F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.7F, 1.2F);
        Messages.bar(p, ChatFormatting.AQUA, "mantle_on");
    }

    private static void mantleOff(ServerPlayer p, String message) {
        if (MANTLE.remove(p.getUUID()) == null) return;
        removeModifier(p, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, SPEED_ID);
        removeModifier(p, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, ATTACK_ID);
        aura(p, AURA_MANTLE, false, 0);
        if (message != null) Messages.bar(p, ChatFormatting.GRAY, message);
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
        if (!mantleOn(p) || !Combat.canHurt(p, target) || !LightningRules.punchCounts(target.damageCooldownTime)) return;
        int wait = target.damageCooldownTime;
        shock(p, target, LightningAmp.punch(MANTLE.get(p.getUUID()), LightningConfig.MANTLE_PUNCH_DAMAGE.get()), false);
        target.damageCooldownTime = wait;                                    // o choque não desconta do golpe que vem agora
        drawBolt(p, hand(p), target.position().add(0, target.getBbHeight() * 0.55D, 0), 0.05F);
    }

    // ---------- Campo Estático ----------

    private static void toggleField(ServerPlayer p, boolean deflect) {
        if (FIELD.containsKey(p.getUUID())) {
            fieldOff(p, "field_off");
            return;
        }
        if (!TimeMagic.canAffordCharge(p, Config.f(LightningConfig.FIELD_MANA), LightningConfig.FIELD_CHARGE.get())) {
            Messages.bar(p, ChatFormatting.RED, "no_mana_or_charge");
            return;
        }
        int stage = spendCircle(p);
        FIELD.put(p.getUUID(), new Field(deflect, stage));
        aura(p, AURA_FIELD, true, stage);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.9F);
        Messages.bar(p, ChatFormatting.AQUA, deflect ? "field_on_deflect" : "field_on");
    }

    private static void fieldOff(ServerPlayer p, String message) {
        if (FIELD.remove(p.getUUID()) == null) return;
        aura(p, AURA_FIELD, false, 0);
        if (message != null) Messages.bar(p, ChatFormatting.GRAY, message);
    }

    // ---------- Tempestade ----------

    private static void storm(ServerPlayer p, boolean sustained) {
        int[] st = STORM.get(p.getUUID());
        if (st != null) {
            if (st[0] < 0) stopStorm(p, true);                                     // Alt de novo solta a sustentada
            return;
        }
        if (sustained) {
            if (!COOLDOWNS.ready(p, LightningSpells.STORM)) return;
            float mana = (float) ManaMethodRules.manaCost(LightningConfig.STORM_MANA.get(), ManaCircles.stage(p));
            if (!TimeMagic.canAffordCharge(p, mana, LightningConfig.STORM_SUSTAIN_CHARGE.get())) {
                Messages.bar(p, ChatFormatting.RED, "no_mana_or_charge");
                return;
            }
            TimeMagic.spendCharge(p, mana, 0);
            STORM.put(p.getUUID(), new int[] { -1, (int) (p.level().getGameTime() % Integer.MAX_VALUE), spendCircle(p) });
            PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(LightningSpells.STORM, true));
            Messages.bar(p, ChatFormatting.AQUA, "storm_sustained");
        } else {
            int stage = pay(p, LightningSpells.STORM, LightningConfig.STORM_MANA.get(), LightningConfig.STORM_CHARGE.get(), LightningConfig.STORM_COOLDOWN.get());
            if (stage < 0) return;
            STORM.put(p.getUUID(), new int[] { LightningAmp.stormBolts(stage, LightningConfig.STORM_BOLTS.get()), (int) (p.level().getGameTime() % Integer.MAX_VALUE), stage });
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    private static void stopStorm(ServerPlayer p, boolean cooldown) {
        int[] st = STORM.remove(p.getUUID());
        if (st != null && st[0] < 0) {
            PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(LightningSpells.STORM, false));
            if (cooldown) startCooldown(p, LightningSpells.STORM, LightningConfig.STORM_SUSTAIN_COOLDOWN.get());
            Messages.bar(p, ChatFormatting.GRAY, "storm_off");
        }
    }

    /** Um raio da tempestade: no inimigo mais perto que ainda não levou (ou num ponto aleatório do chão em volta). */
    private static void stormBolt(ServerPlayer p, int stage) {
        ServerLevel level = (ServerLevel) p.level();
        double r = LightningAmp.stormRadius(stage, LightningConfig.STORM_RADIUS.get());
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> Combat.enemy(p, e) && e.distanceTo(p) <= r);
        List<LivingEntity> charged = near.stream().filter(e -> LightningStatic.charged(p, e)).toList();
        if (!charged.isEmpty()) near = charged;                              // eletrizados primeiro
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
            bolt.setVisualOnly(!LightningConfig.SKY_FIRE.get());
            bolt.setCause(p);
            level.addFreshEntity(bolt);
        }
        fx(level, at, Payloads.LightningFx.STORM, 0, at.add(p.getRandom().nextDouble() * 6 - 3, 22, p.getRandom().nextDouble() * 6 - 3), at, 1.0F, 10);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(at)).inflate(2.0D),
                e -> Combat.enemy(p, e) && e.position().distanceTo(at) <= 2.0D + e.getBbWidth())) {
            shock(p, e, LightningConfig.STORM_DAMAGE.get(), false);
        }
    }

    // ---------- a cada tick ----------

    static void tick(net.minecraft.server.MinecraftServer server) {
        LightningArts.tick(server);
        if (MANTLE.isEmpty() && FIELD.isEmpty() && STORM.isEmpty()) return;
        java.util.Set<UUID> all = new java.util.HashSet<>(MANTLE.keySet());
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
            Field field = FIELD.get(id);
            if (field != null) fieldTick(p, now, field);
            int[] st = STORM.get(id);
            if (st != null && (now - st[1]) % (st[0] < 0 ? Math.max(LightningConfig.STORM_INTERVAL.get(), 8) : LightningConfig.STORM_INTERVAL.get()) == 0) {
                if (st[0] < 0) {
                    if (!TimeMagic.canAffordCharge(p, 0, LightningConfig.STORM_SUSTAIN_CHARGE.get())) {
                        Messages.bar(p, ChatFormatting.RED, "no_mana_or_charge");
                        stopStorm(p, true);
                        continue;
                    }
                    TimeMagic.spendCharge(p, 0, LightningConfig.STORM_SUSTAIN_CHARGE.get());
                    stormBolt(p, st[2]);
                } else {
                    stormBolt(p, st[2]);
                    if (--st[0] <= 0) STORM.remove(id);
                }
            }
        }
    }

    /** Uma vez por segundo: o Manto e o Campo cobram mana e Carga; sem o suficiente, desligam. */
    private static void drainToggles(ServerPlayer p) {
        float mana = (mantleOn(p) ? Config.f(LightningConfig.MANTLE_MANA) * (TimeMagic.fullSet(p) ? 0.5F : 1.0F) : 0)   // conjunto: Manto pela metade
                + (FIELD.containsKey(p.getUUID()) ? Config.f(LightningConfig.FIELD_MANA) : 0);
        int charge = (mantleOn(p) ? LightningConfig.MANTLE_CHARGE.get() : 0) + (FIELD.containsKey(p.getUUID()) ? LightningConfig.FIELD_CHARGE.get() : 0);
        if (charge == 0 && mana == 0) return;
        if (!TimeMagic.canAffordCharge(p, mana, charge)) {
            mantleOff(p, "lightning_drained");
            fieldOff(p, null);
            return;
        }
        TimeMagic.spendCharge(p, mana, charge);
    }

    /** Campo Estático: deixa lento (sempre) e dá choque (uma vez por segundo) em quem está dentro; desvia projéteis. */
    private static void fieldTick(ServerPlayer p, long now, Field field) {
        ServerLevel level = (ServerLevel) p.level();
        double r = field.radius();
        AABB area = p.getBoundingBox().inflate(r);
        if (now % 10 == 0) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area,
                    e -> Combat.enemy(p, e) && e.distanceTo(p) <= r)) {
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 30, 1), p);
                if (now % 20 == 0) {
                    shock(p, e, LightningConfig.FIELD_DAMAGE.get(), false);
                    LightningStatic.charge(p, e);
                    drawBolt(p, p.position().add(0, 1.0D, 0), e.position().add(0, e.getBbHeight() * 0.55D, 0), 0.04F);
                }
            }
        }
        if (!field.deflect()) return;
        for (net.minecraft.world.entity.projectile.Projectile proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,
                area, e -> e.isAlive() && e.getOwner() != p && e.distanceTo(p) <= r && !DEFLECTED.contains(e.getId()))) {
            Vec3 v = proj.getDeltaMovement();
            if (v.lengthSqr() < 0.01D || v.dot(p.position().subtract(proj.position())) <= 0.0D) continue;   // só o que vem na sua direção
            proj.setDeltaMovement(v.scale(-0.6D));
            proj.needsSync = true;
            DEFLECTED.add(proj.getId());
            hitFx(level, proj.position(), 0.4F);
            drawBolt(p, p.position().add(0, 1.0D, 0), proj.position(), 0.04F);
        }
        if (now % 100 == 0) DEFLECTED.clear();
    }

    /** Quem passa a ver um jogador recebe o estado do Manto e do Campo dele. */
    static void sendState(ServerPlayer viewer, net.minecraft.world.entity.Entity target) {
        if (!(target instanceof ServerPlayer t)) return;
        if (mantleOn(t)) PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(t.getId(), AURA_MANTLE, true, MANTLE.get(t.getUUID())));
        if (FIELD.get(t.getUUID()) instanceof Field f) PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(t.getId(), AURA_FIELD, true, f.stage()));
    }

    /** Desliga Manto, Campo, Tempestade e Nadaras, apaga o Eletrizado e solta no nada a rajada e o Salim que estavam saindo. */
    static void interrupt(ServerPlayer p) {
        mantleOff(p, null);
        fieldOff(p, null);
        stopStorm(p, true);
        STORM.remove(p.getUUID());
        LightningOrbs.BARRAGE.remove(p.getUUID());
        FREE_DASH.remove(p.getUUID());
        LightningCharge.RICOCHETS.remove(p.getUUID());
        LightningOrbs.salimStop(p);
        LightningCircles.stop(p);
        LightningStatic.forget(p.getUUID());
    }

    static void forget(UUID player) {
        COOLDOWNS.forget(player);
        FREE_DASH.remove(player);
        MANTLE.remove(player);
        FIELD.remove(player);
        STORM.remove(player);
        LightningArts.forget(player);
    }

    static void clear() {
        COOLDOWNS.clear();
        FREE_DASH.clear();
        MANTLE.clear();
        FIELD.clear();
        STORM.clear();
        DEFLECTED.clear();
        LightningArts.clear();
    }
}
