package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.BubbleFx;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * A cúpula dourada da Chrono Anastasis: a bolha do tempo, enorme e dourada, centrada nos pés de quem lançou (a metade de
 * baixo fica escondida no chão, então parece uma cúpula). Cresce, fica enquanto os blocos voltam e some devagar.
 */
final class ClientTimeArts {
    private static final List<Dome> DOMES = new ArrayList<>();
    private static final float GROW = 12.0F, FADE = 15.0F;

    private record Dome(double x, double y, double z, float radius, long start, int ticks) {
    }

    private ClientTimeArts() {
    }

    static void anastasis(double x, double y, double z, float radius, int ticks, long now) {
        DOMES.add(new Dome(x, y, z, radius, now, Math.max(ticks, (int) (GROW + FADE))));
    }

    static void submit(PoseStack stack, SubmitNodeCollector out, Vec3 cam, long now, float partial) {
        for (Iterator<Dome> it = DOMES.iterator(); it.hasNext(); ) {
            Dome d = it.next();
            float age = now - d.start + partial;
            if (age > d.ticks || age < -40) {
                it.remove();
                continue;
            }
            float grow = BubbleFx.easeOutBack(BubbleFx.clamp01(age / GROW));
            float fade = BubbleFx.clamp01((d.ticks - age) / FADE);
            float radius = d.radius * grow;
            if (radius < 0.05F) continue;
            stack.pushPose();
            stack.translate(d.x - cam.x, d.y - cam.y, d.z - cam.z);
            // a faixa de numerais fica presa no mundo e gira devagar ao contrário (o tempo voltando)
            BubbleRenderer.submit(stack, out, radius, 0.55F * fade, age, 0.05F, (int) d.start, -age * 1.5F,
                    BubbleFx.clamp01(age / GROW), null, now + partial, true);
            stack.popPose();
        }
    }

    static void clear() {
        DOMES.clear();
    }
}
