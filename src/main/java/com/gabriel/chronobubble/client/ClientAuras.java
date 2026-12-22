package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.LightningConfig;
import com.gabriel.chronobubble.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Quem está com o Manto de Raios (0), o Campo Estático (1) ou a Forma de Luz (2) ligados, e as partículas de cada um. */
final class ClientAuras {
    private static final Map<Integer, Set<Integer>> AURAS = new HashMap<>();
    /** Quando (tempo do jogo) cada jogador come\u00e7ou a guardar a Katana de Luz (aura 4). */
    private static final Map<Integer, Long> SHEATH_START = new HashMap<>();

    private ClientAuras() {
    }

    static void set(int entityId, int kind, boolean on) {
        if (kind == 4) {
            var mc = Minecraft.getInstance();
            if (on && mc.level != null) SHEATH_START.put(entityId, mc.level.getGameTime());
            else SHEATH_START.remove(entityId);
        }
        if (on && kind == com.gabriel.chronobubble.AntimagicMagic.AURA_UNION) ClientContractFx.union(entityId);
        if (on) AURAS.computeIfAbsent(entityId, k -> new HashSet<>()).add(kind);
        else {
            Set<Integer> s = AURAS.get(entityId);
            if (s != null) {
                s.remove(kind);
                if (s.isEmpty()) AURAS.remove(entityId);
            }
        }
    }

    static boolean has(int entityId, int kind) {
        Set<Integer> s = AURAS.get(entityId);
        return s != null && s.contains(kind);
    }

    /** Ticks desde que o jogador come\u00e7ou a guardar a katana, ou -1. */
    static int sheathing(int entityId) {
        Long start = SHEATH_START.get(entityId);
        var mc = Minecraft.getInstance();
        return start == null || mc.level == null ? -1 : (int) Math.max(0, mc.level.getGameTime() - start);
    }

    static void clear() {
        AURAS.clear();
        SHEATH_START.clear();
    }

    /**
     * Voo de luz (s\u00f3 o jogador local, na Forma de Luz): segurar Pular no ar sobe (ou paira, encostado num teto),
     * Shift no ar plana para a frente. O servidor s\u00f3 tira o dano de queda e n\u00e3o deixa ser chutado por "voar".
     */
    private static boolean wasShift;

    static void flight(Minecraft mc) {
        var p = mc.player;
        boolean shift = mc.options.keyShift.isDown(), shiftPressed = shift && !wasShift;
        wasShift = shift;
        if (p == null || !has(p.getId(), 2) || p.onGround() || p.getAbilities().flying || p.isInWater()
                || p.isInLava() || p.isPassenger() || p.isSpectator()) return;
        Vec3 v = p.getDeltaMovement();
        double boost = com.gabriel.chronobubble.TimeMagic.boots(p) ? 1.5D : 1.0D;   // Botas do Rei Mago: voo 50% mais r\u00e1pido
        if (p.isFallFlying()) {                                               // planando como de elytra
            if (mc.options.keyJump.isDown()) {                                // Pular: impulso de luz para onde olha
                Vec3 look = p.getLookAngle();
                if (v.length() < 1.1D * boost) p.setDeltaMovement(v.add(look.scale(0.05D * boost)));
            }
            return;
        }
        if (shiftPressed) {                                                   // Shift no ar: abre as asas e plana
            p.startFallFlying();
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.gabriel.chronobubble.Payloads.LightGlide(true));
            return;
        }
        if (mc.options.keyJump.isDown()) {
            p.setDeltaMovement(v.x, Math.max(v.y, 0.16D + 0.08D * boost), v.z);  // sobe
        } else if (v.y < -0.12D) {                                            // as asas seguram a queda
            p.setDeltaMovement(v.x, -0.12D, v.z);
        }
    }

    /** A cada tick: faíscas na casca do Campo Estático e, de vez em quando, um arco elétrico pulando pela casca. */
    static void tick(Minecraft mc) {
        if (mc.level == null || AURAS.isEmpty()) return;
        RandomSource r = mc.level.getRandom();
        double radius = LightningConfig.FIELD_RADIUS.get();
        for (Map.Entry<Integer, Set<Integer>> en : AURAS.entrySet()) {
            Entity e = mc.level.getEntity(en.getKey());
            if (e == null) continue;
            if (en.getValue().contains(0) && r.nextInt(3) == 0) {           // Manto: faíscas saindo do corpo
                mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, e.getX() + (r.nextDouble() - 0.5D) * 0.8D,
                        e.getY() + r.nextDouble() * e.getBbHeight(), e.getZ() + (r.nextDouble() - 0.5D) * 0.8D, 0, 0.05D, 0);
            }
            if (en.getValue().contains(2) && r.nextInt(4) == 0) {           // Forma de Luz: brilho caindo das asas
                double a = e.getYRot() * Math.PI / 180.0D;
                double back = 0.35D, side = (r.nextDouble() - 0.5D) * 1.6D;
                mc.level.addParticle(ParticleTypes.END_ROD, e.getX() + Math.sin(a) * back + Math.cos(a) * side,
                        e.getY() + 0.9D + r.nextDouble() * 0.9D, e.getZ() - Math.cos(a) * back + Math.sin(a) * side, 0, -0.02D, 0);
            }
            if (!en.getValue().contains(1)) continue;
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5D, 0);
            for (int i = 0; i < 3; i++) {
                Vec3 p = c.add(onSphere(r).scale(radius));
                mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 0, 0, 0);
            }
            if (r.nextInt(4) == 0) {
                Vec3 a = onSphere(r);
                Vec3 b = a.add(onSphere(r).scale(0.5D)).normalize();
                ClientBolts.add(c.add(a.scale(radius)), c.add(b.scale(radius)), r.nextInt(), 0.04F, mc.level.getGameTime());
            }
        }
    }

    private static Vec3 onSphere(RandomSource r) {
        double u = r.nextDouble() * 2 - 1, t = r.nextDouble() * Math.PI * 2, s = Math.sqrt(1 - u * u);
        return new Vec3(s * Math.cos(t), u, s * Math.sin(t));
    }
}
