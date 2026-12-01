package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.DisguiseAbilities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Jogadores transformados (transmutação): em Forma de Sapo ou disfarçados de um mob. No lugar do jogador, o jogo
 * desenha um mob "de mentira" (só visual, fora do mundo) na mesma posição e virado para o mesmo lado. Se algum mob não
 * puder ser desenhado assim, o jogador aparece normal (sem travar o jogo).
 */
final class ClientFrogs {
    /** Marca no estado de desenho do jogador: o id dele, se ele estiver transformado. */
    static final ContextKey<Integer> FROG = new ContextKey<>(ChronoBubble.id("frog_form"));

    private record Form(EntityType<?> type, long until) {
    }

    /** Jogador -> no que ele está transformado e até quando (Long.MAX_VALUE = até o servidor avisar que acabou). */
    private static final Map<Integer, Form> FORMS = new HashMap<>();
    /** Um mob de mentira por jogador (para guardar a animação de cada um). */
    private static final Map<Integer, Entity> DUMMIES = new HashMap<>();
    /** Tipos que deram erro ao desenhar: esses jogadores aparecem normais. */
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();
    /** A câmera do quadro (guardada no desenho do mundo, usada para desenhar o mob). */
    static CameraRenderState camera;

    private ClientFrogs() {
    }

    /** Forma de Sapo por {@code ticks} (0 = acabou). */
    static void set(int entityId, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (ticks <= 0) remove(entityId, EntityTypes.FROG);
        else FORMS.put(entityId, new Form(EntityTypes.FROG, mc.level.getGameTime() + ticks));
    }

    /** Disfarce de {@code type} ("minecraft:spider"); vazio = acabou. */
    static void setDisguise(int entityId, String type) {
        if (type.isEmpty()) {
            Form f = FORMS.get(entityId);
            if (f != null && f.until == Long.MAX_VALUE) {
                FORMS.remove(entityId);
                DUMMIES.remove(entityId);
            }
            return;
        }
        Identifier id = Identifier.tryParse(type);
        EntityType<?> t = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getValue(id);
        if (t != null) FORMS.put(entityId, new Form(t, Long.MAX_VALUE));
    }

    private static void remove(int entityId, EntityType<?> type) {
        Form f = FORMS.get(entityId);
        if (f != null && f.type == type) {
            FORMS.remove(entityId);
            DUMMIES.remove(entityId);
        }
    }

    private static Form form(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        Form f = FORMS.get(entityId);
        if (f == null || mc.level == null || mc.level.getGameTime() >= f.until) return null;
        return f;
    }

    static boolean isFrog(int entityId) {
        Form f = form(entityId);
        return f != null && !BROKEN.contains(f.type);
    }

    /** O tipo de disfarce do jogador (ou null). */
    static String disguiseOf(int entityId) {
        Form f = form(entityId);
        return f == null ? null : BuiltInRegistries.ENTITY_TYPE.getKey(f.type).toString();
    }

    static void clear() {
        FORMS.clear();
        DUMMIES.clear();
    }

    /**
     * A cada tick, para o jogador local disfarçado: aranha escala paredes encostando nelas; voadores sobem segurando o
     * pulo (a queda lenta vem do servidor).
     */
    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        // o passo do mob de mentira anda junto com o jogador, um tick por vez (igual o jogo faz com os mobs). Antes s\u00f3 a
        // velocidade era copiada a cada quadro, sem a passada andar: as patas pulavam entre duas posi\u00e7\u00f5es e tremiam.
        for (Map.Entry<Integer, Entity> e : DUMMIES.entrySet()) {
            Entity player = mc.level.getEntity(e.getKey());
            if (player == null || !(e.getValue() instanceof LivingEntity d)) continue;
            double dx = player.getX() - player.xo, dz = player.getZ() - player.zo;
            float target = Math.min((float) Math.sqrt(dx * dx + dz * dz) * 4.0F, 1.0F);
            d.walkAnimation.update(target, 0.4F, d.isBaby() ? 3.0F : 1.0F);
        }
        String type = disguiseOf(mc.player.getId());
        if (type == null) return;
        Vec3 v = mc.player.getDeltaMovement();
        if (DisguiseAbilities.CLIMBERS.contains(type) && mc.player.horizontalCollision) {
            mc.player.setDeltaMovement(v.x, Math.max(v.y, 0.2D), v.z);
            mc.player.fallDistance = 0.0F;
        } else if (DisguiseAbilities.FLYERS.contains(type) && mc.options.keyJump.isDown()) {
            mc.player.setDeltaMovement(v.x, Math.max(v.y, 0.25D), v.z);
        }
    }

    /** Antes de desenhar um jogador: se ele estiver transformado, desenha o mob no lugar dele. */
    static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        if (!(event.getRenderState() instanceof AvatarRenderState state)) return;
        Integer id = state.getRenderData(FROG);
        if (id == null) return;
        Minecraft mc = Minecraft.getInstance();
        Entity player = mc.level == null ? null : mc.level.getEntity(id);
        Form f = form(id);
        if (player == null || camera == null || f == null) return;
        Entity dummy = DUMMIES.get(id);
        if (dummy == null || dummy.getType() != f.type) {
            dummy = f.type.create(mc.level, EntitySpawnReason.LOAD);
            if (dummy == null) {
                BROKEN.add(f.type);
                return;
            }
            // o mob de mentira não entra no mundo, então não ganha id sozinho; sem id o jogo trava ao desenhar
            // (o desenho dos itens na mão pede o id). Usa um id negativo, que nenhuma entidade de verdade tem.
            dummy.setId(-1_000_000 - id);
            DUMMIES.put(id, dummy);
        }
        // copia posição e direção do jogador (o passo anda no tick, em {@link #tick})
        dummy.setPos(player.getX(), player.getY(), player.getZ());
        dummy.xo = player.xo;
        dummy.yo = player.yo;
        dummy.zo = player.zo;
        dummy.setYRot(player.getYRot());
        dummy.yRotO = player.yRotO;
        dummy.setXRot(player.getXRot());
        dummy.xRotO = player.xRotO;
        dummy.tickCount = player.tickCount;
        if (player instanceof LivingEntity living && dummy instanceof LivingEntity d) {
            d.yBodyRot = living.yBodyRot;
            d.yBodyRotO = living.yBodyRotO;
            d.yHeadRot = living.yHeadRot;
            d.yHeadRotO = living.yHeadRotO;
        }
        try {
            EntityRenderState mobState = mc.getEntityRenderDispatcher().extractEntity(dummy, event.getPartialTick());
            event.setCanceled(true);
            mc.getEntityRenderDispatcher().submit(mobState, camera, 0.0D, 0.0D, 0.0D, event.getPoseStack(), event.getSubmitNodeCollector());
        } catch (RuntimeException e) {
            // este mob não dá para desenhar no lugar do jogador: daqui em diante, mostra o jogador normal
            BROKEN.add(f.type);
            DUMMIES.remove(id);
            ChronoBubble.LOGGER.warn("Não deu para desenhar o disfarce {}: {}", BuiltInRegistries.ENTITY_TYPE.getKey(f.type), e.toString());
        }
    }
}
