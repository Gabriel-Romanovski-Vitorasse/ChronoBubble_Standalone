package com.gabriel.chronobubble;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A anulação da Antimagia: desfaz as magias do mod (e as bolas de fogo e projéteis mágicos do jogo) numa área ou numa
 * criatura. Cada magia sabe se desfazer ({@code negate} em ChronoZone, StarMagic, LightMagic, LightningArts e
 * MatterGolem); aqui fica a lista do que é magia e o efeito visual. Cada coisa anulada enche a Energia Negra.
 */
public final class Negation {
    private static final DustParticleOptions DARK = new DustParticleOptions(0x1A1420, 0.9F);

    private Negation() {
    }

    /** Efeitos que são magia do mod (somem quando a Antimagia corta). */
    static List<Holder<MobEffect>> magicEffects() {
        return List.of(ChronoBubble.STASIS, ChronoBubble.FROG_FORM, ChronoBubble.GIANT, ChronoBubble.TINY, ChronoBubble.SHRUNK,
                ChronoBubble.DISGUISE, ChronoBubble.LIGHT_REFLEX);
    }

    /** Tira da criatura toda magia do mod que está nela (efeitos e sustentados). Devolve quantas coisas tirou. */
    static int entity(LivingEntity e) {
        int n = 0;
        for (Holder<MobEffect> m : magicEffects()) {
            if (e.hasEffect(m)) {
                e.removeEffect(m);
                n++;
            }
        }
        Sustain.releaseTarget(e);
        if (MatterGolem.negate(e)) n++;
        if (e instanceof ServerPlayer p && ManaCircles.breakCircle(p)) n++;
        return n;
    }

    /**
     * Anula tudo o que é magia num raio: zonas, estrelas, escudos, sinos, raios a caminho, golens, projéteis mágicos e
     * os efeitos mágicos das criaturas (menos de quem anulou). Devolve quantas coisas desfez.
     */
    static int area(ServerLevel level, Vec3 c, double r, ServerPlayer by) {
        int n = ChronoZone.negate(level, c, r) + StarGarden.negate(level, c, r) + LightMagic.negate(level, c, r)
                + LightningArts.negate(level, c, r) + SpatialNegate.negate(level, c, r);
        AABB box = new AABB(c, c).inflate(r);
        for (Entity e : level.getEntities((Entity) null, box, e -> e.position().distanceToSqr(c) <= r * r)) {
            if (e instanceof StasisOrb || e instanceof LightSword || e instanceof AbstractHurtingProjectile) {
                puff(level, e.position());
                e.discard();
                n++;
            } else if (e instanceof LivingEntity le && le != by) {
                int k = entity(le);
                if (k > 0) puff(level, le.position().add(0, le.getBbHeight() * 0.5D, 0));
                n += k;
            }
        }
        if (n > 0) {
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 0.5F);
            if (by != null) AntimagicMagic.addEnergy(by, n * AntimagicConfig.ANTI_NEGATE_GAIN.get());
        }
        return n;
    }

    /** Fiapo negro onde uma magia foi desfeita. */
    static void puff(ServerLevel level, Vec3 at) {
        level.sendParticles(DARK, at.x, at.y, at.z, 5, 0.25D, 0.25D, 0.25D, 0.0D);
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 2, 0.2D, 0.2D, 0.2D, 0.02D);
    }
}
