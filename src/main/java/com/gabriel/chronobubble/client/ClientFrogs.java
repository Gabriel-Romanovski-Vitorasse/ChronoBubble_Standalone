package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.frog.Frog;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Jogadores em Forma de Sapo (Feitiço do Sapo): no lugar do jogador, o jogo desenha um sapo "de mentira" (só visual,
 * fora do mundo) na mesma posição e virado para o mesmo lado.
 */
final class ClientFrogs {
    /** Marca no estado de desenho do jogador: o id dele, se ele estiver em forma de sapo. */
    static final ContextKey<Integer> FROG = new ContextKey<>(ChronoBubble.id("frog_form"));
    /** Jogador -> tick do mundo em que deixa de ser sapo. */
    private static final Map<Integer, Long> UNTIL = new HashMap<>();
    /** Um sapo de mentira por jogador (para guardar a animação de cada um). */
    private static final Map<Integer, Frog> DUMMIES = new HashMap<>();
    /** A câmera do quadro (guardada no desenho do mundo, usada para desenhar o sapo). */
    static CameraRenderState camera;

    private ClientFrogs() {
    }

    static void set(int entityId, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (ticks <= 0) {
            UNTIL.remove(entityId);
            DUMMIES.remove(entityId);
        } else {
            UNTIL.put(entityId, mc.level.getGameTime() + ticks);
        }
    }

    static boolean isFrog(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        Long until = UNTIL.get(entityId);
        return until != null && mc.level != null && mc.level.getGameTime() < until;
    }

    static void clear() {
        UNTIL.clear();
        DUMMIES.clear();
    }

    /** Antes de desenhar um jogador: se ele for sapo, cancela o jogador e desenha o sapo no lugar. */
    static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        if (!(event.getRenderState() instanceof AvatarRenderState state)) return;
        Integer id = state.getRenderData(FROG);
        if (id == null) return;
        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        Entity player = mc.level == null ? null : mc.level.getEntity(id);
        if (player == null || camera == null) return;
        Frog frog = DUMMIES.computeIfAbsent(id, k -> {
            Frog f = new Frog(EntityTypes.FROG, mc.level);
            // o sapo de mentira n\u00e3o entra no mundo, ent\u00e3o n\u00e3o ganha id sozinho; sem id o jogo trava ao desenhar
            // (o desenho dos itens na m\u00e3o pede o id). Usa um id negativo, que nenhuma entidade de verdade tem.
            f.setId(-1_000_000 - k);
            return f;
        });
        // copia posição, direção e o "andar" do jogador para o sapo
        frog.setOldPosAndRot();
        frog.setPos(player.getX(), player.getY(), player.getZ());
        frog.xo = player.xo;
        frog.yo = player.yo;
        frog.zo = player.zo;
        frog.setYRot(player.getYRot());
        frog.yRotO = player.yRotO;
        frog.setXRot(0.0F);
        if (player instanceof net.minecraft.world.entity.LivingEntity living) {
            frog.yBodyRot = living.yBodyRot;
            frog.yBodyRotO = living.yBodyRotO;
            frog.yHeadRot = living.yHeadRot;
            frog.yHeadRotO = living.yHeadRotO;
            frog.walkAnimation.setSpeed(living.walkAnimation.speed());
        }
        frog.tickCount = player.tickCount;
        EntityRenderState frogState = mc.getEntityRenderDispatcher().extractEntity(frog, event.getPartialTick());
        mc.getEntityRenderDispatcher().submit(frogState, camera, 0.0D, 0.0D, 0.0D, event.getPoseStack(), event.getSubmitNodeCollector());
    }
}
