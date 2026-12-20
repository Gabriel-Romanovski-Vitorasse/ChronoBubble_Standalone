package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Fx;
import com.gabriel.chronobubble.common.Combat;
import com.gabriel.chronobubble.common.Messages;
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
import static com.gabriel.chronobubble.LightStored.*;
import static com.gabriel.chronobubble.LightForm.*;
import static com.gabriel.chronobubble.LightGliding.*;
import static com.gabriel.chronobubble.LightScabbard.*;
import static com.gabriel.chronobubble.LightArrow.*;
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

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
    static final Cooldowns COOLDOWNS = new Cooldowns();
    /** Espadas em volta do jogador: quantas restam, at\u00e9 quando e se \u00e9 o escudo (Alt). */
    static final class Orbit {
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

    static final Map<UUID, Orbit> ORBITS = new HashMap<>();

    /** Pilares de luz carregando (Alt do slot 5). */
    record Pillar(UUID owner, Vec3 at, long fireAt, int variant) {
    }

    static final List<Pillar> PILLARS = new ArrayList<>();

    /** Sino de Luz: dono, onde est\u00e1, at\u00e9 quando, quanto dano ainda aguenta e o id do efeito no cliente. */
    static final class Bell {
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

    static final List<Bell> BELLS = new ArrayList<>();
    static int nextBellId = 1;
    /** Raio do Sino de Luz (blocos); o desenho tem o mesmo tamanho. */
    static final double BELL_RADIUS = 2.75D;
    /** Forma de Luz ligada: com qual id de entidade o jogador foi anunciado e quanto Fulgor juntou (0 a {@link #MAX_FULGOR}). */
    static final class Form {
        int entityId;
        int fulgor;

        Form(int entityId) {
            this.entityId = entityId;
        }
    }

    /** Fulgor m\u00e1ximo; com ele cheio a forma est\u00e1 no \u00c1pice. */
    static final int MAX_FULGOR = 5;
    /** Chave da recarga da Forma de Luz (separada do Sino e do Pilar, que usam o slot 5). */
    static final int FORM_KEY = 100;

    static final Map<UUID, Form> FORMS = new HashMap<>();
    public static final int AURA_LIGHT_FORM = 2, AURA_SCABBARD = 3, AURA_SHEATHING = 4;
    /** Quanto dura a animação de guardar a Katana de Luz na bainha (ticks; o cliente usa o mesmo número). */
    public static final int SHEATH_TICKS = 30;
    /** Quem está com a bainha na cintura, e quem está guardando a katana (até quando). */
    static final java.util.Set<UUID> SCABBARD = new java.util.HashSet<>();
    static final Map<UUID, Long> SHEATHING = new HashMap<>();
    /** Reflexo de Luz: quantos desvios ainda restam. */
    static final Map<UUID, Integer> DODGES = new HashMap<>();

    private LightMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener(LightStep::onIncomingDamage);
        bus.addListener(LightSpear::onBladeHit);
        bus.addListener(LightFlash::onBellDamage);
        bus.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent e) -> {   // jogada no ch\u00e3o, some
            if (e.getEntity().getItem().is(ChronoBubble.LIGHT_BLADE.get())) e.getEntity().discard();
        });
        bus.addListener(LightStored::onStasisExpired);
        bus.addListener(LightStored::onStasisRemoved);
    }

    // ---------- comum ----------

    /** Recarga pronta e mana suficiente? Se sim, gasta e começa a recarga. */
    static boolean pay(ServerPlayer p, int spell, double mana, int cooldown) {
        if (!COOLDOWNS.ready(p, spell)) return false;
        if (!TimeMagic.canAffordCharge(p, (float) mana, 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return false;
        }
        TimeMagic.spendCharge(p, (float) mana, 0);
        if (TimeMagic.leggings(p)) cooldown = Math.round(cooldown * 0.8F);    // Vestes: recargas 20% mais curtas
        cooldown = Math.round(cooldown * (1.0F - Config.f(LightConfig.FULGOR_COOLDOWN) * fulgor(p)));   // Fulgor: recargas mais curtas
        COOLDOWNS.start(p, spell, cooldown);
        Payloads.cooldown(p, spell, cooldown);
        gainFulgor(p);
        return true;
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
                    double a = level.getGameTime() * 0.3D + i * Math.PI / 4.0D, r = LightConfig.PILLAR_RADIUS.get();
                    level.sendParticles(ParticleTypes.WAX_OFF, pl.at().x + Math.cos(a) * r, pl.at().y + 0.2D, pl.at().z + Math.sin(a) * r, 1, 0, 0, 0, 0);
                }
                return false;
            });
        }
    }

    static void forget(UUID player) {
        COOLDOWNS.forget(player);
        DODGES.remove(player);
        endOrbit(player);
        LightSword held = HELD.remove(player);
        if (held != null) held.discard();
        FORMS.remove(player);
        SCABBARD.remove(player);
        SHEATHING.remove(player);
    }

    static void clear() {
        COOLDOWNS.clear();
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
        return negate(level, center, r, u -> false);
    }

    /** O mesmo, poupando o que é de quem {@code spare} aceita. */
    static int negate(ServerLevel level, Vec3 center, double r, java.util.function.Predicate<java.util.UUID> spare) {
        int n = 0;
        for (Iterator<Bell> it = BELLS.iterator(); it.hasNext(); ) {
            Bell b = it.next();
            if (b.dim != level.dimension() || spare.test(b.owner) || b.at.distanceToSqr(center) > (r + BELL_RADIUS) * (r + BELL_RADIUS)) continue;
            it.remove();
            fx(level, new Payloads.LightFx(0, b.id, b.at, (float) BELL_RADIUS, 0));    // some sem a explosão
            n++;
        }
        int before = PILLARS.size();
        PILLARS.removeIf(pl -> !spare.test(pl.owner()) && pl.at().distanceToSqr(center) <= r * r);
        n += before - PILLARS.size();
        for (ServerPlayer p : level.players()) {
            if (FORMS.containsKey(p.getUUID()) && !spare.test(p.getUUID()) && p.position().distanceToSqr(center) <= r * r) {
                formOff(p, false);
                n++;
            }
        }
        for (LightSword s : level.getEntitiesOfClass(LightSword.class, new AABB(center, center).inflate(r))) {
            if (s.getOwner() != null && spare.test(s.getOwner().getUUID())) continue;
            s.discard();
            n++;
        }
        return n;
    }
}
