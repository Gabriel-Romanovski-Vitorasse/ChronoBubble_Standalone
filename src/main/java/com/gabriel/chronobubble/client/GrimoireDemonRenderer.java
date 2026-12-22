package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.contract.DemonAttack;
import com.gabriel.chronobubble.contract.GrimoireDemon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.Map;

/** Desenha O Sem-Nome: a pose do golpe em curso, a espada na mão, as quatro em volta e, selado o contrato, a forma pequena. */
final class GrimoireDemonRenderer extends EntityRenderer<GrimoireDemon, GrimoireDemonRenderer.State> {
    static final RenderType TYPE = RenderTypes.entityCutout(ChronoBubble.id("textures/effect/white.png"));
    static final FreeModel MODEL = new FreeModel("grimoire_demon");
    private static final ItemStackRenderState ITEM = new ItemStackRenderState();
    /** Tamanho de cada espada com ele (o modelo do item tem uns 46 px) e do cabo até o meio do item, em pixels. */
    private static final float[] SCALE = { 0.85F, 0.72F, 0.78F, 0.74F };
    private static final float GRIP = 13.0F;
    /** Em que ticks do selo ele encolhe. */
    private static final float SHRINK = 26.0F, SHRUNK = 36.0F;
    static final float SMALL = 0.75F;

    static final class State extends EntityRenderState {
        int state, part;
        DemonAttack attack;
        float stateTime, attackTime, yaw, walk, walkSpeed;
        boolean hurt;
    }

    GrimoireDemonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.6F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GrimoireDemon e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.state = e.state();
        s.part = e.part();
        s.attack = e.attack();
        s.stateTime = e.stateTime(partial);
        s.attackTime = e.attackTime(partial);
        s.yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        s.walk = e.walkAnimation.position(partial);
        s.walkSpeed = Math.min(1.0F, e.walkAnimation.speed(partial));
        s.hurt = e.hurtTime > 0;
    }

    @Override
    public void submit(State s, PoseStack stack, SubmitNodeCollector out, CameraRenderState camera) {
        super.submit(s, stack, out, camera);
        int overlay = s.hurt ? OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(true)) : OverlayTexture.NO_OVERLAY;
        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(180.0F - s.yaw));
        if (s.state == GrimoireDemon.SEAL && s.stateTime >= SHRUNK) {
            small(s, stack, out, overlay);
            stack.popPose();
            return;
        }
        if (s.state == GrimoireDemon.SEAL && s.stateTime > SHRINK) {
            float k = 1.0F - 0.65F * (s.stateTime - SHRINK) / (SHRUNK - SHRINK);
            stack.scale(k, k, k);
        }
        int sword = s.state == GrimoireDemon.FIGHT && s.attack != null ? s.attack.sword() : -1;
        MODEL.submit(stack, out, TYPE, pose(s), s.lightCoords, overlay, sword < 0 ? null : st -> held(st, out, sword, s.lightCoords));
        stack.popPose();
        orbit(s, stack, out, sword);
    }

    private static Map<String, float[]> pose(State s) {
        float t = s.stateTime;
        return switch (s.state) {
            case GrimoireDemon.INTRO -> MODEL.pose("INTRO", t);
            case GrimoireDemon.CHANGE -> MODEL.pose("CHANGE", t);
            case GrimoireDemon.KNEEL -> MODEL.pose("KNEEL", t);
            case GrimoireDemon.SEAL -> MODEL.pose("SEAL", t);
            default -> {
                if (s.attack != null) yield MODEL.pose(s.attack.name(), s.attackTime);
                Map<String, float[]> p = MODEL.pose("IDLE", s.ageInTicks % MODEL.length("IDLE"));
                float swing = (float) Math.sin(s.walk * 0.66F) * 26.0F * s.walkSpeed, other = -swing;
                FreeModel.turn(p, "leg_r", swing, 0, 0);
                FreeModel.turn(p, "leg_l", other, 0, 0);
                FreeModel.turn(p, "shin_r", -Math.max(0.0F, -swing) * 0.8F, 0, 0);
                FreeModel.turn(p, "shin_l", -Math.max(0.0F, -other) * 0.8F, 0, 0);
                FreeModel.turn(p, "arm_r", other * 0.5F, 0, 0);
                FreeModel.turn(p, "arm_l", swing * 0.5F, 0, 0);
                yield p;
            }
        };
    }

    /** Na mão, com a lâmina apontada para a frente e o fio de pé. */
    private static void held(PoseStack stack, SubmitNodeCollector out, int sword, int light) {
        stack.translate(0.0F, 0.0F, -0.04F);
        stack.rotate(Axis.XP.rotationDegrees(-90.0F));
        stack.rotate(Axis.YP.rotationDegrees(90.0F));
        sword(stack, out, sword, light);
    }

    /** O modelo da espada do jogador, de pé (ponta para cima), com o cabo na origem. */
    static void sword(PoseStack stack, SubmitNodeCollector out, int sword, int light) {
        Minecraft mc = Minecraft.getInstance();
        float k = SCALE[sword];
        stack.scale(k, k, k);
        stack.translate(0.0F, GRIP / 16.0F, 0.0F);
        var item = switch (sword) {
            case 0 -> ChronoBubble.DEMON_SLAYER_SWORD;
            case 1 -> ChronoBubble.DEMON_DWELLER_SWORD;
            case 2 -> ChronoBubble.DEMON_DESTROYER_SWORD;
            default -> ChronoBubble.DEMON_SLASHER_KATANA;
        };
        mc.getItemModelResolver().updateForTopItem(ITEM, new ItemStack(item.get()), ItemDisplayContext.NONE, mc.level, null, 0);
        ITEM.submit(stack, out, light, OverlayTexture.NO_OVERLAY, 0);
    }

    /** Na segunda parte as espadas giram em volta dele, de ponta para baixo; saem dele no fim da mudança. */
    private static void orbit(State s, PoseStack stack, SubmitNodeCollector out, int held) {
        float grow = s.state == GrimoireDemon.CHANGE ? Math.clamp((s.stateTime - 30.0F) / 10.0F, 0.0F, 1.0F) : 1.0F;
        if (s.part != 2 || s.state != GrimoireDemon.FIGHT && s.state != GrimoireDemon.CHANGE || grow <= 0.0F) return;
        for (int i = 0; i < 4; i++) {
            if (i == held) continue;
            if (s.attack == DemonAttack.RAIN && s.attackTime >= DemonAttack.RAIN.hit + DemonAttack.RAIN_STEP * i - 4 && s.attackTime < DemonAttack.RAIN_BACK) continue;
            double a = s.ageInTicks * 0.09D + i * Math.PI / 2;
            float r = (6.0F + 15.0F * grow) / 16.0F, y = (20.0F + 18.0F * grow + 1.2F * (float) Math.sin(s.ageInTicks * 0.1F + i)) / 16.0F;
            stack.pushPose();
            stack.translate(Math.cos(a) * r, y, Math.sin(a) * r);
            stack.rotate(Axis.YP.rotationDegrees((float) Math.toDegrees(-a)));
            stack.rotate(Axis.ZP.rotationDegrees(180.0F));
            sword(stack, out, i, s.lightCoords);
            stack.popPose();
        }
    }

    /** A forma pequena sai de onde ele estava e paira ao lado. */
    private static void small(State s, PoseStack stack, SubmitNodeCollector out, int overlay) {
        float t = s.stateTime - SHRUNK, k = Math.min(1.0F, t / 14.0F);
        stack.translate(-1.2F * k, 0.9F + 0.15F * (float) Math.sin(t * 0.18F), -0.8F * k);
        stack.scale(SMALL, SMALL, SMALL);
        MODEL.submitSmall(stack, out, TYPE, s.lightCoords, overlay);
    }

    @Override
    protected AABB getBoundingBoxForCulling(GrimoireDemon e, float partial) {
        return super.getBoundingBoxForCulling(e, partial).inflate(2.5D);
    }
}
