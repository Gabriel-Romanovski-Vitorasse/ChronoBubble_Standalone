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
import static com.gabriel.chronobubble.LightArrow.*;
import static com.gabriel.chronobubble.LightSpear.*;
import static com.gabriel.chronobubble.LightStep.*;
import static com.gabriel.chronobubble.JudgmentSwords.*;
import static com.gabriel.chronobubble.HealingLight.*;
import static com.gabriel.chronobubble.LightFlash.*;

/** Bainha da Katana de Luz e o gesto de guardar (separado de {@link LightMagic}). */
public final class LightScabbard {
    private LightScabbard() {
    }

    // ---------- bainha da Katana de Luz ----------

    static void scabbardAura(ServerPlayer p, int kind, boolean on) {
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
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 1.7F);
        return true;
    }

    /** A katana se foi sem ser guardada (jogada fora, perdeu a magia): a bainha some junto. */
    public static void scabbardGone(Player owner) {
        if (owner instanceof ServerPlayer p && !SHEATHING.containsKey(p.getUUID()) && SCABBARD.remove(p.getUUID())) {
            scabbardAura(p, AURA_SCABBARD, false);
        }
    }

    static boolean hasBlade(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(ChronoBubble.LIGHT_BLADE.get())) return true;
        }
        return p.containerMenu.getCarried().is(ChronoBubble.LIGHT_BLADE.get());
    }

    static void scabbardTick(MinecraftServer server) {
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
            Fx.sound(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 1.0F, 1.8F);                       // o "clique" da bainha
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.4F);
            Messages.bar(p, ChatFormatting.GOLD, "light_blade_sheathed");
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
    static Vec3 hand(ServerPlayer p) {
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
            if (e.getBoundingBox().inflate(width).clip(eye, end).isPresent() && Combat.canHurt(p, e)) hit.add(e);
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

    /** O desenho do feixe: um fio de partículas brancas e douradas. */
    static void draw(ServerLevel level, Vec3 from, Vec3 to, double width) {
        double length = from.distanceTo(to);
        int steps = (int) Math.max(2, length * (width > 0.4D ? 5 : 3));
        double spread = Math.min(0.25D, width * 0.5D);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, width > 0.4D ? 2 : 1, spread, spread, spread, 0.0D);
            if (i % 3 == 0) level.sendParticles(ParticleTypes.WAX_OFF, at.x, at.y, at.z, 1, spread, spread, spread, 0.0D);
        }
    }
}
