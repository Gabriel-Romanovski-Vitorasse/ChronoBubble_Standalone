package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tempo avançado: quando o Chrono Stasis acaba sozinho, o tempo do alvo salta à frente. Quem congelou paga Time
 * pela vida do alvo ({@link AgingRule}): se o Time cobre a vida toda, o alvo vira pó; senão, leva o dano que o Time
 * pagou. Chefes só levam dano. Efeito tirado antes do fim (leite) não avança o tempo.
 */
public final class TimeAging {
    /** Alvo congelado -> quem congelou. */
    private static final Map<UUID, UUID> CASTER = new HashMap<>();

    private TimeAging() {
    }

    static void mark(LivingEntity target, ServerPlayer caster) {
        if (TimeConfig.AGING_ENABLED.get()) CASTER.put(target.getUUID(), caster.getUUID());
    }

    static void forget(LivingEntity target) {
        CASTER.remove(target.getUUID());
    }

    static boolean isBoss(LivingEntity e) {
        return e instanceof WitherBoss || e instanceof EnderDragon || e.typeHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || e instanceof com.gabriel.chronobubble.dungeon.Archivist;               // nada o transforma nem prende
    }

    /** O Chrono Stasis acabou sozinho em {@code target}. */
    static void expired(LivingEntity target) {
        UUID casterId = CASTER.remove(target.getUUID());
        if (casterId == null || !TimeConfig.AGING_ENABLED.get() || !target.isAlive()) return;
        if (target instanceof Player && !TimeConfig.AGING_PLAYERS.get()) return;
        if (!(target.level() instanceof ServerLevel level)) return;
        ServerPlayer caster = level.getServer().getPlayerList().getPlayer(casterId);
        if (caster == null || !caster.isAlive() || caster == target) return;

        float health = target.getHealth() + target.getAbsorptionAmount();
        int time = caster.isCreative() ? Integer.MAX_VALUE / 2 : TimeMagic.get(caster).time();
        AgingRule.Result r = AgingRule.resolve(health, target.getMaxHealth(), time, Config.f(TimeConfig.AGING_TIME_PER_HP),
                isBoss(target), Config.f(TimeConfig.AGING_BOSS_FRACTION), true);
        if (r.timeCost <= 0) {
            Messages.bar(caster, ChatFormatting.GRAY, "aging_no_time", target.getDisplayName());
            return;
        }
        TimeMagic.spend(caster, 0.0F, r.timeCost);
        target.hurtServer(level, caster.damageSources().indirectMagic(caster, caster), r.kill ? health + 1.0F : r.damage);
        double y = target.getY() + target.getBbHeight() * 0.5D;
        level.sendParticles(r.kill ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, target.getX(), y, target.getZ(),
                r.kill ? 60 : 25, target.getBbWidth() * 0.5D, target.getBbHeight() * 0.4D, target.getBbWidth() * 0.5D, 0.02D);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), y, target.getZ(), 20, 0.3D, 0.4D, 0.3D, 0.05D);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ChronoBubble.STASIS_END.get(), SoundSource.PLAYERS,
                1.0F, r.kill ? 0.5F : 0.7F);
        if (r.kill) Messages.bar(caster, ChatFormatting.AQUA, "aging_kill", target.getDisplayName(), r.timeCost);
        else Messages.bar(caster, ChatFormatting.AQUA, "aging_damage", target.getDisplayName(),
                Messages.seconds(r.damage), r.timeCost);
    }

    static void clear() {
        CASTER.clear();
    }
}
