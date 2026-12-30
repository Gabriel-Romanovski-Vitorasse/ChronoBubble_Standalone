package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.gabriel.chronobubble.LightningArts.*;
import static com.gabriel.chronobubble.LightningHoming.*;
import static com.gabriel.chronobubble.LightningSky.*;
import static com.gabriel.chronobubble.LightningOrbs.*;
import static com.gabriel.chronobubble.LightningCircles.*;

/** Keraunos: a investida com o Manto de Raios (separado de {@link LightningArts}). */
public final class LightningCharge {
    private LightningCharge() {
    }

    // ---------- Keraunos: investida com o Manto ----------

    /** Vira relâmpago sobre cinco anéis de runa e atravessa até o fim do caminho, ferindo tudo (mais longe e mais forte). */
    static void keraunos(ServerPlayer p) {
        if (!LightningMagic.COOLDOWNS.ready(p, LightningSpells.FLASH_STEP)) return;
        // o caminho vem antes do custo: bloqueado, não gasta nada
        Vec3 dest = LightningMagic.destination(p, LightningConfig.DASH_DISTANCE.get() * LightningConfig.KERAUNOS_DISTANCE.get() * (TimeMagic.boots(p) ? 1.5D : 1.0D));
        if (dest == null) {
            Messages.bar(p, ChatFormatting.GRAY, "dash_blocked");
            return;
        }
        List<LivingEntity> crossed = LightningMagic.crossed(p, p.position(), dest, 1.0D);
        if (!LightningMagic.pay(p, LightningSpells.FLASH_STEP, LightningConfig.PIERCE_MANA.get(), LightningConfig.KERAUNOS_CHARGE.get(), LightningMagic.dashCooldown(p, crossed))) return;
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.position();
        for (int ring = 0; ring < 5; ring++) {                               // cinco anéis de runa sob os pés
            double r = 0.6D + ring * 0.35D, y = from.y + 0.05D + ring * 0.25D;
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2 / 16 + ring * 0.3D;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x + Math.cos(a) * r, y, from.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
        }
        Vec3 mid = new Vec3(0, p.getBbHeight() * 0.55D, 0);
        for (LivingEntity e : crossed) {
            LightningMagic.shock(p, e, LightningConfig.KERAUNOS_DAMAGE.get());
            Vec3 push = e.position().subtract(from).multiply(1, 0, 1);
            if (push.lengthSqr() > 1.0E-4D && !TimeAging.isBoss(e)) e.push(push.normalize().scale(0.6D).add(0, 0.3D, 0));
        }
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0.0F;
        LightningMagic.drawBolt(p, from.add(mid), dest.add(mid), 0.28F);
        LightningMagic.drawBolt(p, from.add(mid).add(0, 0.4D, 0), dest.add(mid), 0.12F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, dest.x, dest.y + 1.0D, dest.z, 40, 0.5D, 0.8D, 0.5D, 0.4D);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.7F, 1.6F);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }
}
