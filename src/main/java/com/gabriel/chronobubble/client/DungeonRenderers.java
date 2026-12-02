package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import net.minecraft.client.renderer.entity.EvokerRenderer;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.VexRenderer;
import net.minecraft.client.renderer.entity.WitherSkeletonRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.EvokerRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.VexRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Os mobs da Masmorra Arcana usam os desenhos do jogo com as nossas texturas (textures/entity/dungeon). */
final class DungeonRenderers {
    private DungeonRenderers() {
    }

    private static Identifier tex(String name) {
        return ChronoBubble.id("textures/entity/dungeon/" + name + ".png");
    }

    static void register(EntityRenderersEvent.RegisterRenderers e) {
        Identifier sentinel = tex("runic_sentinel"), wraith = tex("mana_wraith"), mage = tex("renegade_mage"),
                blade = tex("wandering_blade"), knight = tex("runic_knight");
        e.registerEntityRenderer(ChronoBubble.RUNIC_SENTINEL.get(), ctx -> new ZombieRenderer(ctx) {
            @Override
            public Identifier getTextureLocation(ZombieRenderState state) {
                return sentinel;
            }
        });
        e.registerEntityRenderer(ChronoBubble.MANA_WRAITH.get(), ctx -> new VexRenderer(ctx) {
            @Override
            public Identifier getTextureLocation(VexRenderState state) {
                return wraith;
            }
        });
        e.registerEntityRenderer(ChronoBubble.RENEGADE_MAGE.get(), ctx -> new EvokerRenderer<>(ctx) {
            @Override
            public Identifier getTextureLocation(EvokerRenderState state) {
                return mage;
            }
        });
        e.registerEntityRenderer(ChronoBubble.WANDERING_BLADE.get(), ctx -> new SkeletonRenderer(ctx) {
            @Override
            public Identifier getTextureLocation(SkeletonRenderState state) {
                return blade;
            }
        });
        e.registerEntityRenderer(ChronoBubble.RUNIC_KNIGHT.get(), ctx -> new WitherSkeletonRenderer(ctx) {
            @Override
            public Identifier getTextureLocation(SkeletonRenderState state) {
                return knight;
            }
        });
    }
}
