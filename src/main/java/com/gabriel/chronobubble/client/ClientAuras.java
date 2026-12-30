package com.gabriel.chronobubble.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Quem está com o Manto de Raios (0), o Campo Estático (1) ou a Forma de Luz (2) ligados. O Manto e o Campo são desenhados pelo {@link ClientLightningFx}. */
final class ClientAuras {
    /** Jogador -> auras ligadas -> o estágio do Mana Method de cada uma. */
    private static final Map<Integer, Map<Integer, Integer>> AURAS = new HashMap<>();
    /** Quando (tempo do jogo) cada jogador come\u00e7ou a guardar a Katana de Luz (aura 4). */
    private static final Map<Integer, Long> SHEATH_START = new HashMap<>();

    private ClientAuras() {
    }

    static void set(int entityId, int kind, boolean on, int stage) {
        if (kind == 4) {
            var mc = Minecraft.getInstance();
            if (on && mc.level != null) SHEATH_START.put(entityId, mc.level.getGameTime());
            else SHEATH_START.remove(entityId);
        }
        if (on && kind == com.gabriel.chronobubble.AntimagicMagic.AURA_UNION) ClientContractFx.union(entityId);
        if (on) AURAS.computeIfAbsent(entityId, k -> new HashMap<>()).put(kind, stage);
        else {
            Map<Integer, Integer> s = AURAS.get(entityId);
            if (s != null) {
                s.remove(kind);
                if (s.isEmpty()) AURAS.remove(entityId);
            }
        }
    }

    static boolean has(int entityId, int kind) {
        return stage(entityId, kind) >= 0;
    }

    /** O estágio com que a aura foi ligada, ou -1 se está desligada. */
    static int stage(int entityId, int kind) {
        Map<Integer, Integer> s = AURAS.get(entityId);
        return s == null ? -1 : s.getOrDefault(kind, -1);
    }

    /** Quem está com a aura {@code kind} ligada. */
    static List<Integer> with(int kind) {
        if (AURAS.isEmpty()) return List.of();
        return AURAS.entrySet().stream().filter(e -> e.getValue().containsKey(kind)).map(Map.Entry::getKey).toList();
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

    /** A cada tick: o brilho que cai das asas da Forma de Luz. */
    static void tick(Minecraft mc) {
        if (mc.level == null || AURAS.isEmpty()) return;
        RandomSource r = mc.level.getRandom();
        for (Map.Entry<Integer, Map<Integer, Integer>> en : AURAS.entrySet()) {
            Entity e = mc.level.getEntity(en.getKey());
            if (e == null) continue;
            if (en.getValue().containsKey(2) && r.nextInt(4) == 0) {           // Forma de Luz: brilho caindo das asas
                double a = e.getYRot() * Math.PI / 180.0D;
                double back = 0.35D, side = (r.nextDouble() - 0.5D) * 1.6D;
                mc.level.addParticle(ParticleTypes.END_ROD, e.getX() + Math.sin(a) * back + Math.cos(a) * side,
                        e.getY() + 0.9D + r.nextDouble() * 0.9D, e.getZ() - Math.cos(a) * back + Math.sin(a) * side, 0, -0.02D, 0);
            }
        }
    }
}
