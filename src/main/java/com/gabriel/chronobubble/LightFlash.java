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
import static com.gabriel.chronobubble.LightMagic.*;
import static com.gabriel.chronobubble.LightStored.*;
import static com.gabriel.chronobubble.LightForm.*;
import static com.gabriel.chronobubble.LightGliding.*;
import static com.gabriel.chronobubble.LightScabbard.*;
import static com.gabriel.chronobubble.LightArrow.*;
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;

/** Clarão, Sino de Luz e Pilar de Luz (separado de {@link LightMagic}). */
public final class LightFlash {
    private LightFlash() {
    }

    // ---------- Clar\u00e3o ----------

    /**
     * Tecla: o Sino de Luz desce sobre voc\u00ea. Enquanto dura, protege quem est\u00e1 dentro: golpes e magias vindos de fora
     * batem nele (gastam a resist\u00eancia dele), proj\u00e9teis de fora somem e monstros s\u00e3o empurrados para fora. No fim (ou
     * se quebrar), ele se parte num clar\u00e3o que fere, cega e atordoa os inimigos em volta.
     */
    static void bell(ServerPlayer p) {
        if (!pay(p, FLASH, LightConfig.BELL_MANA.get(), LightConfig.BELL_COOLDOWN.get())) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 at = p.position();
        Bell b = new Bell(p.getUUID(), level.dimension(), at, level.getGameTime() + LightConfig.BELL_SECONDS.get() * 20L,
                LightConfig.BELL_HP.get().floatValue(), nextBellId++);
        BELLS.add(b);
        fx(level, new Payloads.LightFx(0, b.id, at, (float) BELL_RADIUS, LightConfig.BELL_SECONDS.get() * 20));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2.0F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 1.4F);
        Messages.bar(p, ChatFormatting.GOLD, "light_bell_on", LightConfig.BELL_SECONDS.get());
    }

    /** Avisa os jogadores perto para desenharem um efeito de luz. */
    static void fx(ServerLevel level, Payloads.LightFx payload) {
        PacketDistributor.sendToPlayersNear(level, null, payload.at().x, payload.at().y, payload.at().z, 96.0D, payload);
    }

    /** O sino se parte: peda\u00e7os voando e um clar\u00e3o que fere, cega e atordoa os inimigos em volta. */
    static void shatter(MinecraftServer server, Bell b) {
        ServerLevel level = server.getLevel(b.dim);
        if (level == null) return;
        fx(level, new Payloads.LightFx(0, b.id, b.at, (float) BELL_RADIUS, 0));
        ServerPlayer p = server.getPlayerList().getPlayer(b.owner);
        double r = LightConfig.FLASH_RADIUS.get();
        int ticks = LightConfig.FLASH_SECONDS.get() * 20;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(b.at, b.at).inflate(r, 3.0D, r), LivingEntity::isAlive)) {
            if (p == null || e == p || Combat.ally(p, e) || !Combat.canHurt(p, e)) continue;
            lightDamage(e, p.damageSources().indirectMagic(p, p), LightConfig.BELL_BURST_DAMAGE.get().floatValue(), p);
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
    static Bell bellOf(LivingEntity e) {
        if (BELLS.isEmpty() || !(e.level() instanceof ServerLevel level)) return null;
        for (Bell b : BELLS) {
            if (!b.inside(e)) continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(b.owner);
            if (owner != null && (e instanceof Player || Combat.ally(owner, e))) return b;
        }
        return null;
    }

    /** Golpes e magias de fora batem no sino em vez de em quem est\u00e1 dentro. */
    static void onBellDamage(LivingIncomingDamageEvent event) {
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

    static void bellTick(MinecraftServer server) {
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
    static int pillarVariant(ServerLevel level) {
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
    static void pillar(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        int variant = pillarVariant(level);
        if (variant == 0 && !level.isBrightOutside()) {
            Messages.bar(p, ChatFormatting.GRAY, "light_pillar_night");
            return;
        }
        if (variant == 0 && radiance(p) < 1.0F) {
            Messages.bar(p, ChatFormatting.GRAY, "light_pillar_dim", String.format(java.util.Locale.ROOT, "%.1f", radiance(p)));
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
            Messages.bar(p, ChatFormatting.GRAY, "light_pillar_sky");
            return;
        }
        if (!pay(p, FLASH, LightConfig.PILLAR_MANA.get(), LightConfig.PILLAR_COOLDOWN.get())) return;
        PILLARS.add(new Pillar(p.getUUID(), at, level.getGameTime() + 20, variant));
        fx(level, new Payloads.LightFx(1, variant, at, LightConfig.PILLAR_RADIUS.get().floatValue(), 20));
        level.playSound(null, at.x, at.y, at.z, variant == 1 ? SoundEvents.BLAZE_SHOOT : SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5F, 0.8F);
    }

    static void firePillar(ServerPlayer p, Vec3 at, int variant) {
        ServerLevel level = (ServerLevel) p.level();
        double r = LightConfig.PILLAR_RADIUS.get();
        float damage = LightConfig.PILLAR_DAMAGE.get().floatValue() * (variant == 1 ? 0.8F : variant == 2 ? 0.9F : 1.0F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r, 4.0D, r), e -> e != p && e.isAlive())) {
            if (Combat.ally(p, e) && !(e instanceof Player) || !Combat.canHurt(p, e)) continue;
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
}
