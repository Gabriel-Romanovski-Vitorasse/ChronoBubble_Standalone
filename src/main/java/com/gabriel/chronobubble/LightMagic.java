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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Magia da luz. Recurso: <b>Radiância</b> — a mana volta mais rápido em lugares claros (de dia, perto de tochas) e mais
 * devagar no escuro ({@link #radiance(Player)}).
 * <ul>
 *   <li>Slot 1, <b>Flecha de Luz</b>: segurando a tecla, uma lança de luz fica no ar ao lado do ombro seguindo a mira;
 *   ao soltar, ela dispara (Shift: rajada de lanças atrás do mago; Alt: uma Espada de Luz na mão por 30 s, com dano que
 *   cresce com a Radiância).</li>
 *   <li>Slot 2, <b>Passo de Luz</b>: teleporte até a mira (Shift: para as costas do alvo; Alt: Reflexo de Luz, desvia
 *   sozinho dos próximos golpes).</li>
 * </ul>
 * <ul>
 *   <li>Slot 3, <b>Espadas do Julgamento</b>: 3 espadas giram em volta e disparam sozinhas nos inimigos (Shift: chuva de
 *   espadas na mira; Alt: as espadas viram um escudo que destrói projéteis).</li>
 *   <li>Slot 4, <b>Luz Curativa</b>: cura você (Shift: cura quem está em volta; Alt: purifica efeitos ruins e queima
 *   mortos-vivos).</li>
 *   <li>Slot 5, <b>Clarão</b>: o Sino de Luz desce sobre o mago e o protege; ao se partir, cega e atordoa em volta
 *   (Shift: orbe de luz que ilumina e revela; Alt, só de dia: pilar de luz do céu na mira).</li>
 * </ul>
 */
public final class LightMagic {
    public static final int ARROW = 0, STEP = 1, SWORDS = 2, HEAL = 3, FLASH = 4;
    /** Os nomes (ícones, textos) de cada slot. */
    public static final String[] NAMES = { "light_arrow", "light_step", "judgment_swords", "healing_light", "flash" };

    /** Jogador -> magia -> tick em que a recarga acaba. */
    private static final Map<UUID, Map<Integer, Long>> READY = new HashMap<>();
    /** Espadas em volta do jogador: quantas restam, at\u00e9 quando e se \u00e9 o escudo (Alt). */
    private static final class Orbit {
        final List<LightSword> swords = new ArrayList<>();
        final long until, born;
        final boolean shield;
        long nextShot;

        Orbit(long born, long until, boolean shield) {
            this.born = born;
            this.until = until;
            this.shield = shield;
            this.nextShot = born + 14;
        }
    }

    private static final Map<UUID, Orbit> ORBITS = new HashMap<>();

    /** Pilares de luz carregando (Alt do slot 5). */
    private record Pillar(UUID owner, Vec3 at, long fireAt, int variant) {
    }

    private static final List<Pillar> PILLARS = new ArrayList<>();

    /** Sino de Luz: dono, onde est\u00e1, at\u00e9 quando, quanto dano ainda aguenta e o id do efeito no cliente. */
    private static final class Bell {
        final UUID owner;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim;
        final Vec3 at;
        final long until;
        final int id;
        float hp;

        Bell(UUID owner, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, Vec3 at, long until, float hp, int id) {
            this.owner = owner;
            this.dim = dim;
            this.at = at;
            this.until = until;
            this.hp = hp;
            this.id = id;
        }

        /** Est\u00e1 dentro do sino (cilindro do tamanho dele). */
        boolean inside(Entity e) {
            if (e.level().dimension() != dim) return false;
            double dx = e.getX() - at.x, dz = e.getZ() - at.z;
            return dx * dx + dz * dz <= BELL_RADIUS * BELL_RADIUS && e.getY() >= at.y - 0.5D && e.getY() <= at.y + 4.5D;
        }
    }

    private static final List<Bell> BELLS = new ArrayList<>();
    private static int nextBellId = 1;
    /** Raio do Sino de Luz (blocos); o desenho tem o mesmo tamanho. */
    static final double BELL_RADIUS = 2.75D;
    /** Forma de Luz ligada: com qual id de entidade o jogador foi anunciado e quanto Fulgor juntou (0 a {@link #MAX_FULGOR}). */
    private static final class Form {
        int entityId;
        int fulgor;

        Form(int entityId) {
            this.entityId = entityId;
        }
    }

    /** Fulgor m\u00e1ximo; com ele cheio a forma est\u00e1 no \u00c1pice. */
    static final int MAX_FULGOR = 5;
    /** Chave da recarga da Forma de Luz (separada do Sino e do Pilar, que usam o slot 5). */
    private static final int FORM_KEY = 100;

    private static final Map<UUID, Form> FORMS = new HashMap<>();
    public static final int AURA_LIGHT_FORM = 2, AURA_SCABBARD = 3, AURA_SHEATHING = 4;
    /** Quanto dura a animação de guardar a Katana de Luz na bainha (ticks; o cliente usa o mesmo número). */
    public static final int SHEATH_TICKS = 30;
    /** Quem está com a bainha na cintura, e quem está guardando a katana (até quando). */
    private static final java.util.Set<UUID> SCABBARD = new java.util.HashSet<>();
    private static final Map<UUID, Long> SHEATHING = new HashMap<>();
    /** Reflexo de Luz: quantos desvios ainda restam. */
    private static final Map<UUID, Integer> DODGES = new HashMap<>();

    private LightMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener(LightMagic::onIncomingDamage);
        bus.addListener(LightMagic::onBladeHit);
        bus.addListener(LightMagic::onBellDamage);
        bus.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent e) -> {   // jogada no ch\u00e3o, some
            if (e.getEntity().getItem().is(ChronoBubble.LIGHT_BLADE.get())) e.getEntity().discard();
        });
        bus.addListener(LightMagic::onStasisExpired);
        bus.addListener(LightMagic::onStasisRemoved);
    }

    // ---------- luz represada ----------

    /** Dano de luz guardado num alvo congelado: quanto e de quem. */
    private record Stored(float damage, UUID owner) {
    }

    private static final Map<UUID, Stored> STORED = new HashMap<>();

    /**
     * Todo dano de luz passa por aqui. Num alvo congelado pelo Chrono Stasis o tempo est\u00e1 parado, ent\u00e3o a luz n\u00e3o
     * chega: o dano fica guardado e cai todo de uma vez quando o congelamento acaba sozinho.
     */
    public static void lightDamage(LivingEntity target, net.minecraft.world.damagesource.DamageSource source, float damage,
                                   @org.jspecify.annotations.Nullable ServerPlayer owner) {
        if (!(target.level() instanceof ServerLevel level)) return;
        if (owner != null) damage *= 1.0F + Config.f(Config.FULGOR_DAMAGE) * fulgor(owner);   // Fulgor: luz mais forte
        if (target.hasEffect(ChronoBubble.STASIS) && owner != null) {
            STORED.merge(target.getUUID(), new Stored(damage, owner.getUUID()), (a, b) -> new Stored(a.damage() + b.damage(), b.owner()));
            level.sendParticles(ParticleTypes.WAX_ON, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    6, 0.3D, 0.4D, 0.3D, 0.0D);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8F, 1.6F);
            return;
        }
        target.hurtServer(level, source, damage);
    }

    /** O congelamento acabou sozinho: a luz guardada chega toda de uma vez (com limite; chefes no m\u00e1ximo 20% da vida). */
    private static void onStasisExpired(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Expired event) {
        var inst = event.getEffectInstance();
        LivingEntity t = event.getEntity();
        if (inst == null || !inst.getEffect().is(ChronoBubble.STASIS) || !(t.level() instanceof ServerLevel level)) return;
        Stored s = STORED.remove(t.getUUID());
        if (s == null || !t.isAlive()) return;
        float dmg = Math.min(s.damage(), Config.f(Config.STORED_LIGHT_CAP));
        if (t instanceof net.minecraft.world.entity.boss.wither.WitherBoss || t instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            dmg = Math.min(dmg, t.getMaxHealth() * 0.2F);
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(s.owner());
        var source = owner != null ? owner.damageSources().indirectMagic(owner, owner) : t.damageSources().magic();
        t.hurtServer(level, source, dmg);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8),
                t.getX(), t.getY() + t.getBbHeight() * 0.5D, t.getZ(), 2, 0.3D, 0.3D, 0.3D, 0);
        level.sendParticles(ParticleTypes.END_ROD, t.getX(), t.getY() + t.getBbHeight() * 0.5D, t.getZ(), 40, 0.3D, 0.5D, 0.3D, 0.3D);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.2F, 1.4F);
    }

    /** Tirado antes da hora (leite, purifica\u00e7\u00e3o): a luz guardada se perde, como o tempo avan\u00e7ado. */
    private static void onStasisRemoved(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Remove event) {
        if (event.getEffect().is(ChronoBubble.STASIS)) STORED.remove(event.getEntity().getUUID());
    }

    /** Multiplicador da recuperação de mana pela luz do lugar: do mínimo (escuro total) ao máximo (luz máxima). */
    public static float radiance(Player p) {
        int light = p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()));
        float min = Config.f(Config.RADIANCE_DARK), max = Config.f(Config.RADIANCE_BRIGHT);
        float r = min + (max - min) * light / 15.0F;
        boolean lit = TimeMagic.star(p) || FORMS.containsKey(p.getUUID());     // Estrela ou Forma de Luz: o escuro n\u00e3o atrapalha
        return lit ? Math.max(1.0F, r) : r;
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        switch (spell) {
            case ARROW -> {
                if (mode == Payloads.SHIFT) volley(p);
                else if (mode == Payloads.ALT) blade(p);
                else holdSpear(p);
            }
            case STEP -> {
                if (mode == Payloads.SHIFT) behind(p);
                else if (mode == Payloads.ALT) reflex(p);
                else step(p);
            }
            case SWORDS -> {
                if (mode == Payloads.SHIFT) swordRain(p);
                else swords(p, mode == Payloads.ALT);
            }
            case HEAL -> {
                if (mode == Payloads.SHIFT) healAround(p);
                else if (mode == Payloads.ALT) purify(p);
                else healSelf(p);
            }
            case FLASH -> {
                if (mode == Payloads.SHIFT) bell(p);
                else if (mode == Payloads.ALT) pillar(p);
                else toggleForm(p);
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
        if (TimeMagic.leggings(p)) cooldown = Math.round(cooldown * 0.8F);    // Vestes: recargas 20% mais curtas
        cooldown = Math.round(cooldown * (1.0F - Config.f(Config.FULGOR_COOLDOWN) * fulgor(p)));   // Fulgor: recargas mais curtas
        READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(spell, p.level().getGameTime() + cooldown);
        Payloads.cooldown(p, spell, cooldown);
        gainFulgor(p);
        return true;
    }

    // ---------- Forma de Luz ----------

    static boolean formOn(Player p) {
        return FORMS.containsKey(p.getUUID());
    }

    /** Fulgor atual (0 fora da forma). */
    static int fulgor(Player p) {
        Form f = FORMS.get(p.getUUID());
        return f == null ? 0 : f.fulgor;
    }

    /** Ápice: Fulgor cheio. */
    static boolean apex(Player p) {
        return fulgor(p) >= MAX_FULGOR;
    }

    /** Mana por segundo da forma ligada (conjunto do Rei Mago: metade). */
    private static float formMana(ServerPlayer p) {
        return Config.f(Config.FORM_MANA) * (TimeMagic.fullSet(p) ? 0.5F : 1.0F);
    }

    private static void formAura(ServerPlayer p, boolean on) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Aura(p.getId(), AURA_LIGHT_FORM, on));
        PacketDistributor.sendToPlayer(p, new Payloads.Sustaining(FLASH, on));      // acende o slot 5 na combat bar
    }

    /** Tecla do slot 5: liga ou desliga a Forma de Luz. */
    private static void toggleForm(ServerPlayer p) {
        if (formOn(p)) {
            formOff(p, true);
            return;
        }
        long now = p.level().getGameTime();
        Long readyAt = READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).get(FORM_KEY);
        if (readyAt != null && now < readyAt) {
            bar(p, ChatFormatting.GRAY, "cooldown", String.format(java.util.Locale.ROOT, "%.1f", (readyAt - now) / 20.0D));
            return;
        }
        float cost = Config.f(Config.FORM_START_MANA);
        if (!TimeMagic.canAffordCharge(p, cost, 0)) {
            bar(p, ChatFormatting.RED, "no_mana");
            return;
        }
        TimeMagic.spendCharge(p, cost, 0);
        Form form = new Form(p.getId());
        if (TimeMagic.star(p)) form.fulgor = 1;                              // Estrela: a forma j\u00e1 liga com 1 de Fulgor
        FORMS.put(p.getUUID(), form);
        formAura(p, true);
        ServerLevel level = (ServerLevel) p.level();
        // a luz revela quem está por perto (o antigo orbe)
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16.0D),
                e -> e != p && e.isAlive() && !ally(p, e))) {
            e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 200, 0), p);
        }
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8),
                p.getX(), p.getY() + 1.0D, p.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.4D, 0.8D, 0.4D, 0.15D);
        sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.2F);
        sound(p, SoundEvents.BEACON_ACTIVATE, 0.8F, 1.6F);
        bar(p, ChatFormatting.GOLD, "light_form_on", String.format(java.util.Locale.ROOT, "%.1f", formMana(p)));
    }

    /** Desliga a forma; com {@code burst} (desligou pela tecla ou a mana acabou) vem a Explosão Solar. */
    private static void formOff(ServerPlayer p, boolean burst) {
        Form f = FORMS.remove(p.getUUID());
        glideCheck(p, false);
        if (f == null) return;
        formAura(p, false);
        int cooldown = Math.round(Config.FORM_COOLDOWN.get() * (TimeMagic.leggings(p) ? 0.8F : 1.0F));   // Vestes: 20% mais curta
        READY.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(FORM_KEY, p.level().getGameTime() + cooldown);
        if (burst && p.isAlive()) solarBurst(p, f.fulgor);
    }

    /** Explosão Solar: fere os inimigos e cura os aliados em volta; cresce com o Fulgor (Manto do Rei Mago: +50%). */
    private static void solarBurst(ServerPlayer p, int fulgor) {
        ServerLevel level = (ServerLevel) p.level();
        float mult = TimeMagic.robe(p) ? 1.5F : 1.0F;
        double r = Config.SOLAR_RADIUS.get();
        float damage = (Config.f(Config.SOLAR_DAMAGE) + Config.f(Config.SOLAR_DAMAGE_PER_FULGOR) * fulgor) * mult;
        float healing = (Config.f(Config.SOLAR_HEAL) + Config.f(Config.SOLAR_HEAL_PER_FULGOR) * fulgor) * mult;
        Vec3 c = p.position().add(0, 1.0D, 0);
        heal(p, healing);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.distanceToSqr(c) <= r * r)) {
            if (ally(p, e)) {
                heal(e, healing);
            } else if (canHurt(p, e)) {
                lightDamage(e, p.damageSources().indirectMagic(p, p), damage, p);
                Vec3 push = e.position().subtract(p.position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1.0E-4D) e.push(push.normalize().scale(0.6D + 0.1D * fulgor).add(0, 0.3D, 0));
                if (e.isInvertedHealAndHarm()) e.igniteForSeconds(3 + fulgor);
            }
        }
        // anel de luz se abrindo e um clarão
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFE9A0),
                c.x, c.y, c.z, 2, 0.2D, 0.2D, 0.2D, 0);
        int n = 48;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y - 0.5D, c.z, 0, Math.cos(a), 0.05D, Math.sin(a), 0.5D + 0.06D * r);
        }
        level.sendParticles(ParticleTypes.WAX_OFF, c.x, c.y, c.z, 30 + fulgor * 10, r * 0.4D, 1.0D, r * 0.4D, 0.0D);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.2F, 1.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.8F);
        bar(p, ChatFormatting.GOLD, "light_form_burst", fulgor);
    }

    /** Magia de luz lançada: na forma, junta Fulgor; fora dela, só um brilho rápido. */
    private static void gainFulgor(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        Form f = FORMS.get(p.getUUID());
        if (f == null) {
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.2D, p.getZ(), 5, 0.3D, 0.4D, 0.3D, 0.02D);
            return;
        }
        if (f.fulgor >= MAX_FULGOR) return;
        f.fulgor++;
        level.sendParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 1.0D, p.getZ(), 6 + 3 * f.fulgor, 0.4D, 0.6D, 0.4D, 0.0D);
        if (f.fulgor == MAX_FULGOR) {
            sound(p, SoundEvents.BEACON_POWER_SELECT, 0.9F, 1.8F);
            bar(p, ChatFormatting.YELLOW, "light_form_apex");
        } else {
            sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.0F + 0.15F * f.fulgor);
            bar(p, ChatFormatting.GOLD, "light_form_fulgor", f.fulgor, MAX_FULGOR);
        }
    }

    private static void formTick(MinecraftServer server) {
        var it = FORMS.entrySet().iterator();
        List<ServerPlayer> drained = new ArrayList<>();
        while (it.hasNext()) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            Form f = e.getValue();
            if (p.getId() != f.entityId) {                                     // renasceu: anuncia o novo corpo
                f.entityId = p.getId();
                formAura(p, true);
            }
            if (!TimeMagic.light(p) || !p.isAlive()) {
                drained.add(p);
                continue;
            }
            ServerLevel level = (ServerLevel) p.level();
            long now = level.getGameTime();
            if (now % 20 == 0) {                                               // mana por segundo
                float cost = formMana(p);
                if (!TimeMagic.canAffordCharge(p, cost, 0)) {
                    drained.add(p);
                    continue;
                }
                TimeMagic.spendCharge(p, cost, 0);
            }
            glideCheck(p, true);
            // voo de luz: o cliente sobe e plana; aqui só não deixa cair nem ser chutado por "voar"
            p.fallDistance = 0;
            p.connection.resetFlyingTicks();
            // luz própria: ilumina em volta e não deixa cegar
            p.removeEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
            p.removeEffect(net.minecraft.world.effect.MobEffects.DARKNESS);
            if (now % 4 == 0) {
                BlockPos head = BlockPos.containing(p.getEyePosition());
                AlchemyMagic.placeLight(level, head, 12);
            }
            if (f.fulgor >= MAX_FULGOR && now % 3 == 0) {                      // Ápice: fagulhas douradas
                level.sendParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 1.0D, p.getZ(), 2, 0.4D, 0.7D, 0.4D, 0.0D);
            }
        }
        for (ServerPlayer p : drained) {
            boolean burst = p.isAlive() && TimeMagic.light(p);
            formOff(p, burst);
        }
    }

    /** Quem passa a ver um jogador fica sabendo se ele está na Forma de Luz e se tem a bainha na cintura. */
    static void sendState(ServerPlayer viewer, Entity target) {
        if (!(target instanceof ServerPlayer t)) return;
        if (FORMS.containsKey(t.getUUID())) PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(t.getId(), AURA_LIGHT_FORM, true));
        if (SCABBARD.contains(t.getUUID())) PacketDistributor.sendToPlayer(viewer, new Payloads.Aura(t.getId(), AURA_SCABBARD, true));
    }

    // ---------- planar (Shift no ar na Forma de Luz) ----------

    private static final net.minecraft.resources.Identifier GLIDE_ID = ChronoBubble.id("light_glide");

    /** O cliente apertou Shift no ar: libera o voo de elytra (sem elytra) enquanto estiver planando na forma. */
    static void startGlide(ServerPlayer p) {
        if (!formOn(p) || p.onGround() || p.isPassenger() || p.isFallFlying() || p.isInWater()) return;
        var inst = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.GLIDING_FLIGHT);
        if (inst == null) return;
        if (!inst.hasModifier(GLIDE_ID)) {
            inst.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(GLIDE_ID, 1.0D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
        p.startFallFlying();
        sound(p, SoundEvents.ELYTRA_FLYING, 0.25F, 1.6F);
    }

    /** Pousou, saiu da forma ou parou de planar: tira o voo de elytra. */
    private static void glideCheck(ServerPlayer p, boolean keep) {
        var inst = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.GLIDING_FLIGHT);
        if (inst == null || !inst.hasModifier(GLIDE_ID)) return;
        if (keep && (p.isFallFlying() || !p.onGround())) return;
        inst.removeModifier(GLIDE_ID);
    }

    // ---------- bainha da Katana de Luz ----------

    private static void scabbardAura(ServerPlayer p, int kind, boolean on) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Aura(p.getId(), kind, on));
    }

    /** Chamado pela katana a cada tick no inventário: no fim do tempo ela não some na mão, é guardada na bainha. */
    public static boolean bladeTick(Player owner, ItemStack stack, long now) {
        if (!(owner instanceof ServerPlayer p)) return false;
        if (SHEATHING.containsKey(p.getUUID())) return true;                 // guardando: a katana fica até o fim do gesto
        Long until = stack.get(ChronoBubble.LIGHT_BLADE_UNTIL.get());
        if (until == null || until - now > SHEATH_TICKS || !p.isAlive() || !TimeMagic.light(p)) return false;
        SHEATHING.put(p.getUUID(), now + SHEATH_TICKS);
        if (SCABBARD.add(p.getUUID())) scabbardAura(p, AURA_SCABBARD, true);
        scabbardAura(p, AURA_SHEATHING, true);
        sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 1.7F);
        return true;
    }

    /** A katana se foi sem ser guardada (jogada fora, perdeu a magia): a bainha some junto. */
    public static void scabbardGone(Player owner) {
        if (owner instanceof ServerPlayer p && !SHEATHING.containsKey(p.getUUID()) && SCABBARD.remove(p.getUUID())) {
            scabbardAura(p, AURA_SCABBARD, false);
        }
    }

    private static boolean hasBlade(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(ChronoBubble.LIGHT_BLADE.get())) return true;
        }
        return p.containerMenu.getCarried().is(ChronoBubble.LIGHT_BLADE.get());
    }

    private static void scabbardTick(MinecraftServer server) {
        for (var it = SHEATHING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                SCABBARD.remove(e.getKey());
                continue;
            }
            if (p.level().getGameTime() < e.getValue()) continue;
            it.remove();
            SCABBARD.remove(p.getUUID());
            var inv = p.getInventory();                                       // a katana fica guardada: sai do inventário
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (inv.getItem(i).is(ChronoBubble.LIGHT_BLADE.get())) inv.setItem(i, ItemStack.EMPTY);
            }
            if (p.containerMenu.getCarried().is(ChronoBubble.LIGHT_BLADE.get())) p.containerMenu.setCarried(ItemStack.EMPTY);
            scabbardAura(p, AURA_SHEATHING, false);
            scabbardAura(p, AURA_SCABBARD, false);
            ServerLevel level = (ServerLevel) p.level();
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.8D, p.getZ(), 18, 0.25D, 0.2D, 0.25D, 0.04D);
            level.sendParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 0.8D, p.getZ(), 10, 0.3D, 0.2D, 0.3D, 0.0D);
            sound(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 1.0F, 1.8F);                       // o "clique" da bainha
            sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.4F);
            bar(p, ChatFormatting.GOLD, "light_blade_sheathed");
        }
        if (server.getTickCount() % 10 == 0 && !SCABBARD.isEmpty()) {          // jogou a katana fora: a bainha vai junto
            for (UUID id : new ArrayList<>(SCABBARD)) {
                if (SHEATHING.containsKey(id)) continue;
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p == null) SCABBARD.remove(id);
                else if (!hasBlade(p)) scabbardGone(p);
            }
        }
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
        Vec3 zone = ChronoZone.clipLight(level, eye, end, p);
        if (zone != null) {                                                  // a Zona do Tempo segura a luz na borda
            end = zone;
            ChronoZone.frozenLight(level, zone, dir);
        }
        List<LivingEntity> hit = new ArrayList<>();
        AABB box = new AABB(eye, end).inflate(width + 1.0D);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive() && !e.isSpectator())) {
            if (e.getBoundingBox().inflate(width).clip(eye, end).isPresent() && canHurt(p, e)) hit.add(e);
        }
        hit.sort(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
        for (int i = 0; i < Math.min(maxTargets, hit.size()); i++) {
            LivingEntity e = hit.get(i);
            lightDamage(e, p.damageSources().indirectMagic(p, p), (float) damage, p);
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

    /**
     * Shift: lan\u00e7as de luz surgem no ar atr\u00e1s do mago, em leque acima dos ombros, j\u00e1 apontando para a mira; ficam um
     * instante paradas e disparam uma atr\u00e1s da outra.
     */
    private static void volley(ServerPlayer p) {
        if (!pay(p, ARROW, Config.VOLLEY_MANA.get(), Config.LIGHT_ARROW_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double range = Config.LIGHT_ARROW_RANGE.get();
        LivingEntity target = TimeRot.targetInSight(p, range);
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1.0F);
        Vec3 aim = target != null ? target.position().add(0, target.getBbHeight() * 0.55D, 0)
                : level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        Vec3 right = flat.lengthSqr() < 1.0E-4D ? new Vec3(1, 0, 0) : flat.normalize().cross(new Vec3(0, 1, 0)).normalize();
        int n = Config.SPEAR_COUNT.get();
        for (int i = 0; i < n; i++) {
            double side = i - (n - 1) / 2.0D;
            Vec3 at = eye.add(right.scale(side * 0.8D)).add(0, 0.9D - Math.abs(side) * 0.18D, 0).subtract(look.scale(0.6D));
            Vec3 to = aim.add((p.getRandom().nextDouble() - 0.5D) * 0.4D, (p.getRandom().nextDouble() - 0.5D) * 0.4D,
                    (p.getRandom().nextDouble() - 0.5D) * 0.4D);
            LightSword spear = new LightSword(level, p, at.x, at.y, at.z, Config.LIGHT_ARROW_DAMAGE.get().floatValue());
            spear.makeSpear(to, 8 + i * 2);
            level.addFreshEntity(spear);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 4, 0.1D, 0.1D, 0.1D, 0.02D);
        }
        sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.8F);
        sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6F, 2.0F);
    }

    // ---------- lan\u00e7a segurada (tecla) ----------

    /** Jogador -> a lan\u00e7a que ele est\u00e1 segurando (aparece ao apertar a tecla e dispara ao soltar). */
    private static final Map<UUID, LightSword> HELD = new HashMap<>();
    /** Segurando por mais que isto (ticks), a lan\u00e7a dispara sozinha. */
    private static final int HOLD_MAX = 200;

    /** Onde a lan\u00e7a segurada fica: no ar ao lado do ombro direito, um pouco acima. */
    private static Vec3 spearAnchor(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, 0, look.z);
        Vec3 right = flat.lengthSqr() < 1.0E-4D ? new Vec3(1, 0, 0) : flat.normalize().cross(new Vec3(0, 1, 0)).normalize();
        return p.getEyePosition().add(right.scale(0.75D)).add(0, 0.45D, 0).add(look.scale(0.3D));
    }

    /** Para onde a lan\u00e7a aponta: o alvo na mira, o bloco olhado ou o ponto no alcance. */
    private static Vec3 spearAim(ServerPlayer p) {
        double range = Config.LIGHT_ARROW_RANGE.get();
        LivingEntity target = TimeRot.targetInSight(p, range);
        if (target != null) return target.position().add(0, target.getBbHeight() * 0.55D, 0);
        Vec3 eye = p.getEyePosition();
        return p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, p)).getLocation();
    }

    /** Tecla apertada: uma lan\u00e7a aparece ao lado do ombro e segue a mira enquanto a tecla estiver apertada. */
    private static void holdSpear(ServerPlayer p) {
        LightSword old = HELD.get(p.getUUID());
        if (old != null && old.isAlive()) return;                          // j\u00e1 est\u00e1 segurando uma
        if (!pay(p, ARROW, Config.LIGHT_ARROW_MANA.get(), Config.LIGHT_ARROW_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = spearAnchor(p);
        LightSword spear = new LightSword(level, p, at.x, at.y, at.z, Config.HELD_SPEAR_DAMAGE.get().floatValue());
        spear.hold();
        spear.aimFrom(at, spearAim(p));
        level.addFreshEntity(spear);
        HELD.put(p.getUUID(), spear);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.15D, 0.15D, 0.15D, 0.03D);
        sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.6F);
    }

    /** Quanto mais tempo segurando, mais forte: do dano m\u00ednimo ao m\u00e1ximo em {@code SPEAR_CHARGE} ticks. */
    private static final int SPEAR_CHARGE = 30;

    private static double chargedDamage(int heldTicks) {
        double f = Math.min(1.0D, heldTicks / (double) SPEAR_CHARGE);
        return Config.HELD_SPEAR_MIN_DAMAGE.get() + (Config.HELD_SPEAR_DAMAGE.get() - Config.HELD_SPEAR_MIN_DAMAGE.get()) * f;
    }

    /** Soltou a tecla: a lan\u00e7a segurada dispara para a mira. */
    static void onRelease(ServerPlayer p, int spell) {
        if (spell == ARROW) fireHeld(p);
    }

    private static void fireHeld(ServerPlayer p) {
        LightSword spear = HELD.remove(p.getUUID());
        if (spear == null || !spear.isAlive()) return;
        boolean apex = apex(p);                                               // \u00c1pice: a lan\u00e7a j\u00e1 sai carregada no m\u00e1ximo
        spear.launch(spearAim(p), 2.8F, (float) chargedDamage(apex ? SPEAR_CHARGE : spear.tickCount));
        if (apex) ((ServerLevel) p.level()).sendParticles(ParticleTypes.WAX_OFF, spear.getX(), spear.getY(), spear.getZ(), 12, 0.2D, 0.2D, 0.2D, 0.0D);
        sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.8F);
        sound(p, SoundEvents.TRIDENT_THROW.value(), 0.8F, 1.6F);
    }

    /** A cada tick: a lan\u00e7a segurada acompanha o mago e a mira; se ele sumir, ela some; se demorar, dispara sozinha. */
    private static void heldTick(MinecraftServer server) {
        for (var it = HELD.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            LightSword spear = e.getValue();
            if (p == null || !p.isAlive() || !TimeMagic.light(p) || !spear.isAlive() || spear.level() != p.level()) {
                if (spear.isAlive()) spear.discard();
                it.remove();
                continue;
            }
            if (spear.tickCount >= HOLD_MAX) {
                it.remove();
                HELD.put(e.getKey(), spear);                                // fireHeld tira de novo
                fireHeld(p);
                return;                                                     // o mapa mudou: continua no pr\u00f3ximo tick
            }
            spear.aimFrom(spearAnchor(p), spearAim(p));
            float charge = apex(p) ? 1.0F : Math.min(1.0F, spear.tickCount / (float) SPEAR_CHARGE);
            spear.setScale(0.7F + 0.6F * charge);                              // cresce enquanto carrega
            if (spear.tickCount == SPEAR_CHARGE) {                              // carregada: um brilho e um som
                ServerLevel lv = (ServerLevel) p.level();
                lv.sendParticles(ParticleTypes.END_ROD, spear.getX(), spear.getY(), spear.getZ(), 16, 0.2D, 0.2D, 0.2D, 0.06D);
                lv.playSound(null, spear.getX(), spear.getY(), spear.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 2.0F);
            }
            if (spear.tickCount % 3 == 0) {
                ((ServerLevel) p.level()).sendParticles(ParticleTypes.END_ROD, spear.getX(), spear.getY(), spear.getZ(), 1, 0.1D, 0.1D, 0.1D, 0.01D);
            }
        }
    }

    /** Alt: uma Espada de Luz aparece na m\u00e3o por {@code blade_seconds}; o dano dela cresce com a Radi\u00e2ncia. */
    private static void blade(ServerPlayer p) {
        var inv = p.getInventory();
        ItemStack held = p.getMainHandItem();
        boolean refresh = held.is(ChronoBubble.LIGHT_BLADE.get());
        if (!held.isEmpty() && !refresh && inv.getFreeSlot() < 0) {
            bar(p, ChatFormatting.GRAY, "light_blade_hands_full");
            return;
        }
        if (!pay(p, ARROW, Config.BLADE_MANA.get(), Config.BLADE_COOLDOWN.get())) return;
        ItemStack blade = LightBladeItem.make(p.level().getGameTime(), Config.BLADE_SECONDS.get() * 20);
        if (!held.isEmpty() && !refresh) inv.add(held.copyAndClear());           // o que estava na m\u00e3o vai para a mochila
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, blade);
        if (SHEATHING.remove(p.getUUID()) != null) scabbardAura(p, AURA_SHEATHING, false);   // sacou de novo no meio
        if (SCABBARD.add(p.getUUID())) scabbardAura(p, AURA_SCABBARD, true);
        ServerLevel level = (ServerLevel) p.level();
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 30, 0.4D, 0.6D, 0.4D, 0.08D);
        sound(p, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.8F);
        sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0F, 1.6F);
        bar(p, ChatFormatting.GOLD, "light_blade_on", Config.BLADE_SECONDS.get(), String.format(java.util.Locale.ROOT, "%.1f", radiance(p)));
    }

    /** Golpe com a Espada de Luz: o dano base da config vezes a Radi\u00e2ncia de agora. Jogada no ch\u00e3o, ela some. */
    private static void onBladeHit(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer p) || event.getSource().getEntity() != p) return;
        ItemStack held = p.getMainHandItem();
        if (!held.is(ChronoBubble.LIGHT_BLADE.get()) || LightBladeItem.expired(held, p.level().getGameTime())) return;
        if (!event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) return;
        // o golpe chega com o dano base (6, como a espada de ferro) j\u00e1 ajustado pela recarga e pelo cr\u00edtico; a Radi\u00e2ncia
        // soma at\u00e9 BLADE_DAMAGE a mais (nada no escuro, tudo na luz m\u00e1xima) e o Fulgor soma por cima
        float dark = Config.f(Config.RADIANCE_DARK), bright = Config.f(Config.RADIANCE_BRIGHT);
        float lit = bright > dark ? Mth.clamp((radiance(p) - dark) / (bright - dark), 0.0F, 1.0F) : 1.0F;
        float mult = (1.0F + Config.f(Config.BLADE_DAMAGE) / 6.0F * lit) * (1.0F + Config.f(Config.FULGOR_DAMAGE) * fulgor(p));
        event.setAmount(event.getAmount() * mult);
        LivingEntity t = event.getEntity();
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.END_ROD, t.getX(), t.getY() + t.getBbHeight() * 0.5D, t.getZ(), 8, 0.2D, 0.3D, 0.2D, 0.08D);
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
        Vec3 dest = aimedSpot(p, stepRange(p));
        if (dest == null) {
            bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        if (!pay(p, STEP, Config.LIGHT_STEP_MANA.get(), Config.LIGHT_STEP_COOLDOWN.get())) return;
        blink(p, dest);
    }

    /** Alcance do Passo de Luz (as Botas do Rei Mago levam 50% mais longe). */
    private static double stepRange(ServerPlayer p) {
        return Config.LIGHT_STEP_RANGE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D);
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

    /** O teleporte em si: rastro de luz, clarão na saída e na chegada. Não atravessa a Zona do Tempo de outro jogador. */
    private static void blink(ServerPlayer p, Vec3 dest) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position();
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        Vec3 zone = ChronoZone.clipLight(level, from.add(mid), dest.add(mid), p);
        if (zone != null) {
            Vec3 dir = dest.subtract(from).normalize();
            Vec3 stop = zone.subtract(mid).subtract(dir.scale(0.8D));
            ChronoZone.frozenLight(level, zone, dir);
            if (stop.distanceToSqr(from) < 1.0D || !fits(p, stop)) {
                bar(p, ChatFormatting.GRAY, "light_zone_blocked");
                return;
            }
            dest = stop;
        }
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8), from.x, from.y + 1.0D, from.z, 1, 0, 0, 0, 0);
        draw(level, from.add(mid), dest.add(mid), 0.3D);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        level.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.0D, dest.z, 20, 0.3D, 0.6D, 0.3D, 0.1D);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 2.0F);
    }

    /** Shift: aparece nas costas do alvo na mira, já olhando para ele. */
    private static void behind(ServerPlayer p) {
        LivingEntity target = TimeRot.targetInSight(p, stepRange(p));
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

    // ---------- Espadas do Julgamento ----------

    /** Tecla: 3 espadas giram em volta e disparam sozinhas. Alt: viram um escudo giratório que destrói projéteis. */
    private static void swords(ServerPlayer p, boolean shield) {
        double mana = shield ? Config.SHIELD_MANA.get() : Config.SWORDS_MANA.get();
        if (!pay(p, SWORDS, mana, Config.SWORDS_COOLDOWN.get())) return;
        endOrbit(p.getUUID());
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        int seconds = shield ? Config.SHIELD_SECONDS.get() : Config.SWORDS_SECONDS.get();
        Orbit o = new Orbit(now, now + seconds * 20L, shield);
        int n = Config.SWORDS_COUNT.get();
        for (int i = 0; i < n; i++) {                                        // as espadas 3D, de verdade, girando em volta
            Vec3 at = orbitPoint(p, o, i, n, now);
            LightSword sword = new LightSword(level, p, at.x, at.y, at.z, Config.SWORDS_DAMAGE.get().floatValue());
            sword.hold(false);
            sword.setScale(shield ? 0.75F : 0.85F);
            sword.aimFrom(at, at.add(0, 1, 0));
            level.addFreshEntity(sword);
            o.swords.add(sword);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 10, 0.1D, 0.4D, 0.1D, 0.04D);
        }
        ORBITS.put(p.getUUID(), o);
        sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0F, 1.6F);
        sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.5F);
        bar(p, ChatFormatting.GOLD, shield ? "light_shield" : "light_swords", n);
    }

    /**
     * Onde cada espada est\u00e1 no carrossel: em volta do jogador, subindo e descendo de leve. No escudo elas giram mais
     * r\u00e1pido e mais perto. As espadas nascem de cima e descem at\u00e9 o lugar delas no come\u00e7o.
     */
    private static Vec3 orbitPoint(ServerPlayer p, Orbit o, int i, int count, long time) {
        double speed = o.shield ? 0.32D : 0.12D, radius = o.shield ? 1.25D : 1.6D;
        double a = time * speed + i * Math.PI * 2.0D / Math.max(1, count);
        double settle = Math.max(0.0D, 1.0D - (time - o.born) / 10.0D);       // descendo no come\u00e7o
        double bob = 0.15D * Math.sin(time * 0.15D + i * 1.7D);
        // a ponta fica neste ponto e a l\u00e2mina desce dele: em p\u00e9, a ponta vai na altura da cabe\u00e7a
        double height = o.shield ? 1.0D : 2.35D;
        return p.position().add(Math.cos(a) * radius, height + bob + settle * settle * 2.5D, Math.sin(a) * radius);
    }

    private static void orbitTick(ServerPlayer p, Orbit o, long now) {
        ServerLevel level = (ServerLevel) p.level();
        o.swords.removeIf(sw -> !sw.isAlive());
        int n = o.swords.size();
        for (int i = 0; i < n; i++) {
            LightSword sw = o.swords.get(i);
            Vec3 at = orbitPoint(p, o, i, n, now);
            // em p\u00e9 com a ponta para cima, inclinada para fora (no escudo, deitada na dire\u00e7\u00e3o do giro)
            Vec3 out = new Vec3(at.x - p.getX(), 0, at.z - p.getZ()).normalize();
            Vec3 tip = o.shield ? at.add(new Vec3(-out.z, 0.15D, out.x)) : at.add(out.scale(0.25D)).add(0, 1, 0);
            sw.aimFrom(at, tip);
            if (now % 2 == 0) {                                               // rastro de luz atr\u00e1s de cada espada
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y - 0.8D, at.z, 1, 0.03D, 0.3D, 0.03D, 0.0D);
            }
        }
        if (now % 4 == 0) {                                                   // anel de luz no ch\u00e3o
            for (int k = 0; k < 8; k++) {
                double a = now * 0.05D + k * Math.PI / 4;
                double rr = o.shield ? 1.25D : 1.6D;
                level.sendParticles(ParticleTypes.WAX_OFF, p.getX() + Math.cos(a) * rr, p.getY() + 0.1D, p.getZ() + Math.sin(a) * rr, 1, 0, 0, 0, 0);
            }
        }
        if (o.shield) {
            AABB box = p.getBoundingBox().inflate(3.0D);
            for (var proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, box,
                    e -> e.isAlive() && e.getOwner() != p && !(e instanceof LightSword ls && o.swords.contains(ls)))) {
                level.sendParticles(ParticleTypes.WAX_OFF, proj.getX(), proj.getY(), proj.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.0D);
                level.playSound(null, proj.getX(), proj.getY(), proj.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
                proj.discard();
            }
            return;
        }
        if (now < o.nextShot || n == 0) return;
        LivingEntity target = nearestEnemy(p, Config.SWORDS_RANGE.get());
        if (target == null) return;
        // a espada mais perto do alvo vira para ele e dispara do lugar onde estava
        LightSword best = o.swords.get(0);
        for (LightSword sw : o.swords) if (sw.distanceToSqr(target) < best.distanceToSqr(target)) best = sw;
        o.swords.remove(best);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5D, 0);
        best.launch(aim, 1.9F, Config.SWORDS_DAMAGE.get().floatValue());
        level.sendParticles(ParticleTypes.END_ROD, best.getX(), best.getY(), best.getZ(), 12, 0.15D, 0.15D, 0.15D, 0.08D);
        level.playSound(null, best.getX(), best.getY(), best.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8F, 1.7F);
        level.playSound(null, best.getX(), best.getY(), best.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.5F);
        o.nextShot = now + 12;
    }

    /** Acaba o carrossel: as espadas que sobraram se desfazem em luz. */
    private static void endOrbit(UUID player) {
        Orbit o = ORBITS.remove(player);
        if (o == null) return;
        for (LightSword sw : o.swords) {
            if (!sw.isAlive()) continue;
            if (sw.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.END_ROD, sw.getX(), sw.getY() + 0.5D, sw.getZ(), 8, 0.1D, 0.3D, 0.1D, 0.05D);
            }
            sw.discard();
        }
    }

    /** O inimigo mais perto que d\u00e1 para ver: monstros e quem est\u00e1 mirando em voc\u00ea. */
    private static LivingEntity nearestEnemy(ServerPlayer p, double range) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> e != p && e.isAlive())) {
            boolean enemy = e instanceof net.minecraft.world.entity.monster.Enemy
                    || e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p;
            if (!enemy || !canHurt(p, e) || !p.hasLineOfSight(e)) continue;
            double d = e.distanceToSqr(p);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** Shift: uma chuva de espadas cai do c\u00e9u em volta do ponto da mira. */
    private static void swordRain(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(32.0D)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, p));
        LivingEntity t = TimeRot.targetInSight(p, 32.0D);
        Vec3 at = t != null ? t.position() : hit.getLocation();
        if (!pay(p, SWORDS, Config.RAIN_MANA.get(), Config.SWORDS_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        for (int i = 0; i < Config.RAIN_COUNT.get(); i++) {
            double ox = (p.getRandom().nextDouble() - 0.5D) * 6.0D, oz = (p.getRandom().nextDouble() - 0.5D) * 6.0D;
            double oy = 10.0D + p.getRandom().nextDouble() * 6.0D;
            LightSword s = new LightSword(level, p, at.x + ox, at.y + oy, at.z + oz, Config.SWORDS_DAMAGE.get().floatValue());
            s.setScale(i % 2 == 0 ? 2.5F : 2.0F);                             // espadas grandes caindo do c\u00e9u
            s.shoot(-ox * 0.05D, -1.0D, -oz * 0.05D, 1.4F, 0.0F);
            level.addFreshEntity(s);
        }
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 12.0D, at.z, 30, 2.5D, 1.5D, 2.5D, 0.02D);
        sound(p, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.8F);
    }

    // ---------- Luz Curativa ----------

    private static void healSelf(ServerPlayer p) {
        if (!pay(p, HEAL, Config.HEAL_MANA.get(), Config.HEAL_COOLDOWN.get())) return;
        heal(p, Config.HEAL_AMOUNT.get().floatValue());
        sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.2F);
    }

    /** Shift: cura os jogadores e os seus pets em volta (inclusive voc\u00ea). */
    private static void healAround(ServerPlayer p) {
        if (!pay(p, HEAL, Config.HEAL_AROUND_MANA.get(), Config.HEAL_COOLDOWN.get())) return;
        double r = Config.HEAL_RADIUS.get();
        int n = 0;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e.isAlive() && ally(p, e))) {
            heal(e, Config.HEAL_AROUND_AMOUNT.get().floatValue());
            n++;
        }
        ring(p, r);
        sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.4F);
        bar(p, ChatFormatting.GOLD, "light_healed", n);
    }

    /** Aliados: jogadores e os pets do jogador. */
    private static boolean ally(ServerPlayer p, LivingEntity e) {
        return e instanceof Player || e instanceof net.minecraft.world.entity.OwnableEntity pet && p.equals(pet.getOwner());
    }

    private static void heal(LivingEntity e, float amount) {
        e.heal(amount);
        e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100, 0));
        ((ServerLevel) e.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + 1.0D, e.getZ(), 8, 0.4D, 0.5D, 0.4D, 0.0D);
        ((ServerLevel) e.level()).sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1.0D, e.getZ(), 10, 0.4D, 0.6D, 0.4D, 0.03D);
    }

    /** Alt: tira os efeitos ruins de voc\u00ea e dos aliados em volta; mortos-vivos perto levam dano e pegam fogo. */
    private static void purify(ServerPlayer p) {
        if (!pay(p, HEAL, Config.PURIFY_MANA.get(), Config.PURIFY_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        double r = Config.HEAL_RADIUS.get();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), LivingEntity::isAlive)) {
            if (ally(p, e)) {
                // liberta do tempo: sai dos sustentados e perde o Congelado (como o leite: sem tempo avan\u00e7ado)
                Sustain.releaseTarget(e);
                for (var inst : List.copyOf(e.getActiveEffects())) {
                    if (inst.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) e.removeEffect(inst.getEffect());
                }
                level.sendParticles(ParticleTypes.WAX_OFF, e.getX(), e.getY() + 1.0D, e.getZ(), 12, 0.4D, 0.6D, 0.4D, 0.0D);
            } else if (e.is(net.minecraft.tags.EntityTypeTags.UNDEAD) && canHurt(p, e)) {
                lightDamage(e, p.damageSources().indirectMagic(p, p), Config.PURIFY_DAMAGE.get().floatValue(), p);
                e.igniteForSeconds(3.0F);
            }
        }
        ring(p, r);
        sound(p, SoundEvents.BELL_BLOCK, 0.8F, 1.6F);
    }

    /** Um anel de luz no ch\u00e3o, do tamanho da \u00e1rea. */
    private static void ring(ServerPlayer p, double r) {
        ServerLevel level = (ServerLevel) p.level();
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI * 2.0D / 32.0D;
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * r, p.getY() + 0.2D, p.getZ() + Math.sin(a) * r, 1, 0, 0.05D, 0, 0.0D);
        }
    }

    // ---------- Clar\u00e3o ----------

    /**
     * Tecla: o Sino de Luz desce sobre voc\u00ea. Enquanto dura, protege quem est\u00e1 dentro: golpes e magias vindos de fora
     * batem nele (gastam a resist\u00eancia dele), proj\u00e9teis de fora somem e monstros s\u00e3o empurrados para fora. No fim (ou
     * se quebrar), ele se parte num clar\u00e3o que fere, cega e atordoa os inimigos em volta.
     */
    private static void bell(ServerPlayer p) {
        if (!pay(p, FLASH, Config.BELL_MANA.get(), Config.BELL_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = p.position();
        Bell b = new Bell(p.getUUID(), level.dimension(), at, level.getGameTime() + Config.BELL_SECONDS.get() * 20L,
                Config.BELL_HP.get().floatValue(), nextBellId++);
        BELLS.add(b);
        fx(level, new Payloads.LightFx(0, b.id, at, (float) BELL_RADIUS, Config.BELL_SECONDS.get() * 20));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2.0F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 1.4F);
        bar(p, ChatFormatting.GOLD, "light_bell_on", Config.BELL_SECONDS.get());
    }

    /** Avisa os jogadores perto para desenharem um efeito de luz. */
    private static void fx(ServerLevel level, Payloads.LightFx payload) {
        PacketDistributor.sendToPlayersNear(level, null, payload.at().x, payload.at().y, payload.at().z, 96.0D, payload);
    }

    /** O sino se parte: peda\u00e7os voando e um clar\u00e3o que fere, cega e atordoa os inimigos em volta. */
    private static void shatter(MinecraftServer server, Bell b) {
        ServerLevel level = server.getLevel(b.dim);
        if (level == null) return;
        fx(level, new Payloads.LightFx(0, b.id, b.at, (float) BELL_RADIUS, 0));
        ServerPlayer p = server.getPlayerList().getPlayer(b.owner);
        double r = Config.FLASH_RADIUS.get();
        int ticks = Config.FLASH_SECONDS.get() * 20;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(b.at, b.at).inflate(r, 3.0D, r), LivingEntity::isAlive)) {
            if (p == null || e == p || ally(p, e) || !canHurt(p, e)) continue;
            lightDamage(e, p.damageSources().indirectMagic(p, p), Config.BELL_BURST_DAMAGE.get().floatValue(), p);
            if (e instanceof Player) {
                e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, ticks, 0), p);
            } else {
                if (e instanceof net.minecraft.world.entity.Mob m) m.setTarget(null);
                e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, ticks, 1), p);
                e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, ticks, 0), p);
            }
        }
        Vec3 c = b.at.add(0, 2.0D, 0);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8), c.x, c.y, c.z, 3, 1.0D, 1.0D, 1.0D, 0);
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 80, 1.5D, 1.5D, 1.5D, 0.3D);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 2.0F, 0.8F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.5F, 1.2F);
    }

    /** O sino que protege esta criatura (o dono, jogadores e os pets do dono que est\u00e3o dentro), ou null. */
    private static Bell bellOf(LivingEntity e) {
        if (BELLS.isEmpty() || !(e.level() instanceof ServerLevel level)) return null;
        for (Bell b : BELLS) {
            if (!b.inside(e)) continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(b.owner);
            if (owner != null && (e instanceof Player || ally(owner, e))) return b;
        }
        return null;
    }

    /** Golpes e magias de fora batem no sino em vez de em quem est\u00e1 dentro. */
    private static void onBellDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        Bell b = bellOf(victim);
        if (b == null) return;
        Entity attacker = event.getSource().getEntity();
        Entity direct = event.getSource().getDirectEntity();
        boolean fromOutside = attacker != null && !b.inside(attacker) || direct != null && direct != attacker && !b.inside(direct);
        if (!fromOutside) return;
        event.setCanceled(true);
        b.hp -= event.getAmount();
        ServerLevel level = (ServerLevel) victim.level();
        Vec3 hit = direct != null ? direct.position() : attacker.position();
        level.sendParticles(ParticleTypes.WAX_OFF, hit.x, hit.y + 1.0D, hit.z, 10, 0.3D, 0.3D, 0.3D, 0.0D);
        level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.6F, 1.8F);
    }

    private static void bellTick(MinecraftServer server) {
        for (Iterator<Bell> it = BELLS.iterator(); it.hasNext(); ) {
            Bell b = it.next();
            ServerLevel level = server.getLevel(b.dim);
            if (level == null || level.getGameTime() >= b.until || b.hp <= 0) {
                it.remove();
                shatter(server, b);
                continue;
            }
            AABB box = new AABB(b.at, b.at).inflate(BELL_RADIUS + 0.5D, 0.0D, BELL_RADIUS + 0.5D).expandTowards(0, 4.6D, 0);
            ServerPlayer owner = server.getPlayerList().getPlayer(b.owner);
            for (var proj : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, box, e -> e.isAlive() && b.inside(e))) {
                Entity shooter = proj.getOwner();
                if (shooter != null && (b.inside(shooter) || shooter == owner)) continue;
                b.hp -= 3.0F;                                                 // proj\u00e9til de fora: bate no sino e some
                level.sendParticles(ParticleTypes.WAX_OFF, proj.getX(), proj.getY(), proj.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.0D);
                level.playSound(null, proj.getX(), proj.getY(), proj.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.5F, 2.0F);
                proj.discard();
            }
            for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box,
                    m -> m instanceof net.minecraft.world.entity.monster.Enemy && b.inside(m))) {
                Vec3 away = new Vec3(mob.getX() - b.at.x, 0, mob.getZ() - b.at.z);
                if (away.lengthSqr() < 1.0E-4D) away = new Vec3(1, 0, 0);
                away = away.normalize().scale(0.9D);
                mob.push(away.x, 0.25D, away.z);                              // monstros s\u00e3o empurrados para fora
                mob.needsSync = true;
            }
        }
    }

    /** Alt (s\u00f3 de dia, a c\u00e9u aberto): um pilar de luz desce do c\u00e9u no ponto da mira depois de 1 s. */
    /** Pilar no Mundo Normal (0), no Nether (1) ou no End (2). Outras dimens\u00f5es: com c\u00e9u = 0, sem c\u00e9u = 1. */
    private static int pillarVariant(ServerLevel level) {
        if (level.dimension() == net.minecraft.world.level.Level.NETHER) return 1;
        if (level.dimension() == net.minecraft.world.level.Level.END) return 2;
        return level.dimensionType().hasSkyLight() ? 0 : 1;
    }

    /**
     * Alt: pilar de luz no ponto da mira, depois de 1 s. Muda com a dimens\u00e3o:
     * <ul>
     *   <li>Mundo Normal: s\u00f3 de dia, com a Radi\u00e2ncia em pelo menos 1,0x e c\u00e9u aberto na mira; o pilar dourado desce do c\u00e9u
     *   (dano cheio; mortos-vivos pegam fogo);</li>
     *   <li>Nether: n\u00e3o tem dia nem c\u00e9u, ent\u00e3o a luz <b>sobe do ch\u00e3o</b> numa erup\u00e7\u00e3o laranja (80% do dano) e
     *   arremessa os inimigos para cima; funciona a qualquer hora;</li>
     *   <li>End: o <b>pilar estelar</b> roxo desce do c\u00e9u escuro (90% do dano) e deixa os inimigos flutuando por 2 s; precisa de
     *   c\u00e9u aberto, mas n\u00e3o de dia.</li>
     * </ul>
     */
    private static void pillar(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        int variant = pillarVariant(level);
        if (variant == 0 && !level.isBrightOutside()) {
            bar(p, ChatFormatting.GRAY, "light_pillar_night");
            return;
        }
        if (variant == 0 && radiance(p) < 1.0F) {
            bar(p, ChatFormatting.GRAY, "light_pillar_dim", String.format(java.util.Locale.ROOT, "%.1f", radiance(p)));
            return;
        }
        LivingEntity t = TimeRot.targetInSight(p, 32.0D);
        Vec3 at;
        if (t != null) {
            at = t.position();
        } else {
            Vec3 eye = p.getEyePosition();
            at = level.clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(32.0D)), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, p)).getLocation();
        }
        if (variant != 1 && !level.canSeeSky(BlockPos.containing(at).above())) {
            bar(p, ChatFormatting.GRAY, "light_pillar_sky");
            return;
        }
        if (!pay(p, FLASH, Config.PILLAR_MANA.get(), Config.PILLAR_COOLDOWN.get())) return;
        PILLARS.add(new Pillar(p.getUUID(), at, level.getGameTime() + 20, variant));
        fx(level, new Payloads.LightFx(1, variant, at, Config.PILLAR_RADIUS.get().floatValue(), 20));
        level.playSound(null, at.x, at.y, at.z, variant == 1 ? SoundEvents.BLAZE_SHOOT : SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5F, 0.8F);
    }

    private static void firePillar(ServerPlayer p, Vec3 at, int variant) {
        ServerLevel level = (ServerLevel) p.level();
        double r = Config.PILLAR_RADIUS.get();
        float damage = Config.PILLAR_DAMAGE.get().floatValue() * (variant == 1 ? 0.8F : variant == 2 ? 0.9F : 1.0F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r, 4.0D, r), e -> e != p && e.isAlive())) {
            if (ally(p, e) && !(e instanceof Player) || !canHurt(p, e)) continue;
            lightDamage(e, p.damageSources().indirectMagic(p, p), damage, p);
            if (variant == 0 && e.is(net.minecraft.tags.EntityTypeTags.UNDEAD)) e.igniteForSeconds(5.0F);
            if (variant == 1) {                                               // erup\u00e7\u00e3o: joga para cima
                e.push(0.0D, 0.9D, 0.0D);
                e.needsSync = true;
            }
            if (variant == 2) e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.LEVITATION, 40, 0), p);
        }
        fx(level, new Payloads.LightFx(2, variant, at, (float) r, 34));          // a coluna 3D (cliente)
        level.sendParticles(variant == 1 ? ParticleTypes.FLAME : variant == 2 ? ParticleTypes.PORTAL : ParticleTypes.END_ROD,
                at.x, at.y + 0.5D, at.z, 60, r * 0.6D, 0.3D, r * 0.6D, 0.25D);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFF4C8), at.x, at.y + 1.0D, at.z, 2, 0.5D, 0.5D, 0.5D, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, variant == 2 ? 0.8F : 1.2F);
        level.playSound(null, at.x, at.y, at.z, variant == 1 ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.LIGHTNING_BOLT_IMPACT,
                SoundSource.PLAYERS, 1.0F, 1.6F);
    }

    // ---------- tick, limpeza ----------

    static void tick(MinecraftServer server) {
        if (!FORMS.isEmpty()) formTick(server);
        if (!HELD.isEmpty()) heldTick(server);
        if (!SCABBARD.isEmpty() || !SHEATHING.isEmpty()) scabbardTick(server);
        if (!BELLS.isEmpty()) bellTick(server);
        if (!ORBITS.isEmpty()) {
            for (UUID id : new ArrayList<>(ORBITS.keySet())) {
                Orbit o = ORBITS.get(id);
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                long now = p == null ? 0 : p.level().getGameTime();
                o.swords.removeIf(sw -> !sw.isAlive());
                if (p == null || !p.isAlive() || now >= o.until || o.swords.isEmpty()
                        || o.swords.get(0).level() != p.level()) {
                    endOrbit(id);
                    continue;
                }
                orbitTick(p, o, now);
            }
        }
        if (!PILLARS.isEmpty()) {
            PILLARS.removeIf(pl -> {
                ServerPlayer p = server.getPlayerList().getPlayer(pl.owner());
                if (p == null) return true;
                ServerLevel level = (ServerLevel) p.level();
                if (level.getGameTime() >= pl.fireAt()) {
                    firePillar(p, pl.at(), pl.variant());
                    return true;
                }
                for (int i = 0; i < 8; i++) {                                 // aviso: um c\u00edrculo dourado no ch\u00e3o
                    double a = level.getGameTime() * 0.3D + i * Math.PI / 4.0D, r = Config.PILLAR_RADIUS.get();
                    level.sendParticles(ParticleTypes.WAX_OFF, pl.at().x + Math.cos(a) * r, pl.at().y + 0.2D, pl.at().z + Math.sin(a) * r, 1, 0, 0, 0, 0);
                }
                return false;
            });
        }
    }

    static void forget(UUID player) {
        READY.remove(player);
        DODGES.remove(player);
        endOrbit(player);
        LightSword held = HELD.remove(player);
        if (held != null) held.discard();
        FORMS.remove(player);
        SCABBARD.remove(player);
        SHEATHING.remove(player);
    }

    static void clear() {
        READY.clear();
        DODGES.clear();
        for (UUID id : new ArrayList<>(ORBITS.keySet())) endOrbit(id);
        HELD.clear();
        FORMS.clear();
        SCABBARD.clear();
        SHEATHING.clear();
        STORED.clear();
        PILLARS.clear();
        BELLS.clear();
    }

    /**
     * Antimagia: desfaz Sinos de Luz e Pilares de Luz na área anulada, apaga a Forma de Luz de quem está nela e as
     * espadas de luz voando. Devolve quantos.
     */
    static int negate(ServerLevel level, Vec3 center, double r) {
        int n = 0;
        for (Iterator<Bell> it = BELLS.iterator(); it.hasNext(); ) {
            Bell b = it.next();
            if (b.dim != level.dimension() || b.at.distanceToSqr(center) > (r + BELL_RADIUS) * (r + BELL_RADIUS)) continue;
            it.remove();
            fx(level, new Payloads.LightFx(0, b.id, b.at, (float) BELL_RADIUS, 0));    // some sem a explosão
            n++;
        }
        int before = PILLARS.size();
        PILLARS.removeIf(pl -> pl.at().distanceToSqr(center) <= r * r);
        n += before - PILLARS.size();
        for (ServerPlayer p : level.players()) {
            if (FORMS.containsKey(p.getUUID()) && p.position().distanceToSqr(center) <= r * r) {
                formOff(p, false);
                n++;
            }
        }
        for (LightSword s : level.getEntitiesOfClass(LightSword.class, new AABB(center, center).inflate(r))) {
            s.discard();
            n++;
        }
        return n;
    }
}
