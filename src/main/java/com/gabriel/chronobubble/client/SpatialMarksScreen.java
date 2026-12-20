package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.SpatialMarkData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Menu dos pontos marcados da Magia Espacial: até 3 pontos, cada um com "Escolher" (o destino do portal) e "Apagar",
 * e "Marcar aqui" embaixo. A lista vem do attachment sincronizado; o servidor confere cada pedido.
 */
public final class SpatialMarksScreen extends Screen {
    private static final int W = 300, ROW = 26, PAD = 8;
    private static final int MARK = 0, SELECT = 1, DELETE = 2;
    private final Screen parent;
    private int px, py, ph;
    private final Button[] choose = new Button[SpatialMarkData.MAX];
    private final Button[] delete = new Button[SpatialMarkData.MAX];
    private Button markHere;

    public SpatialMarksScreen(Screen parent) {
        super(Component.translatable("menu.chrono_bubble.marks_title"));
        this.parent = parent;
    }

    private static SpatialMarkData data() {
        var p = Minecraft.getInstance().player;
        return p == null ? SpatialMarkData.EMPTY : p.getData(ChronoBubble.SPATIAL_MARKS);
    }

    private static void send(int action, int index) {
        ClientPacketDistributor.sendToServer(new Payloads.SpatialMarkAction(action, index));
    }

    @Override
    protected void init() {
        ph = 30 + SpatialMarkData.MAX * ROW + 30;
        px = (width - W) / 2;
        py = (height - ph) / 2;
        for (int i = 0; i < SpatialMarkData.MAX; i++) {
            int index = i, y = py + 26 + i * ROW;
            choose[i] = addRenderableWidget(Button.builder(Component.translatable("menu.chrono_bubble.marks_choose"), b -> send(SELECT, index))
                    .bounds(px + W - PAD - 124, y, 60, 20).build());
            delete[i] = addRenderableWidget(Button.builder(Component.translatable("menu.chrono_bubble.marks_delete"), b -> send(DELETE, index))
                    .bounds(px + W - PAD - 60, y, 60, 20).build());
        }
        markHere = addRenderableWidget(Button.builder(Component.translatable("menu.chrono_bubble.marks_here"), b -> send(MARK, 0))
                .bounds(px + PAD, py + ph - 26, 120, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("menu.chrono_bubble.marks_back"), b -> onClose())
                .bounds(px + W - PAD - 80, py + ph - 26, 80, 20).build());
        refresh();
    }

    /** Liga e desliga os botões conforme a lista (ela muda quando o servidor responde). */
    private void refresh() {
        SpatialMarkData d = data();
        int n = d.marks().size();
        for (int i = 0; i < SpatialMarkData.MAX; i++) {
            choose[i].visible = delete[i].visible = i < n;
            choose[i].active = i != d.selected();
        }
        markHere.active = n < SpatialMarkData.MAX;
    }

    @Override
    public void tick() {
        super.tick();
        refresh();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(px - 1, py - 1, px + W + 1, py + ph + 1, 0xFF7FD4FF);
        g.fill(px, py, px + W, py + ph, 0xE60C1422);
        g.text(font, title, px + PAD, py + 8, 0xFF9FE6FF, true);
        SpatialMarkData d = data();
        for (int i = 0; i < SpatialMarkData.MAX; i++) {
            int y = py + 26 + i * ROW;
            if (i >= d.marks().size()) {
                g.text(font, Component.translatable("menu.chrono_bubble.marks_empty", i + 1), px + PAD, y + 6, 0xFF5A6A80, false);
                continue;
            }
            SpatialMarkData.Mark m = d.marks().get(i);
            BlockPos pos = BlockPos.of(m.pos());
            boolean sel = i == d.selected();
            if (sel) g.fill(px + 2, y - 2, px + W - 2, y + 22, 0x3348C8FF);
            String dim = m.dim().substring(m.dim().indexOf(':') + 1);
            g.text(font, (sel ? "◆ " : "◇ ") + (i + 1) + ".  " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), px + PAD, y + 1, sel ? 0xFFBEECFF : 0xFFE8EEF8, false);
            var here = Minecraft.getInstance().player;
            boolean other = here != null && !m.dim().equals(here.level().dimension().identifier().toString());
            Component where = other ? Component.literal(dim + " — ").append(Component.translatable("menu.chrono_bubble.marks_other_dim")) : Component.literal(dim);
            g.text(font, where, px + PAD + 14, y + 11, other ? 0xFFE09060 : 0xFF8090A8, false);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }
}
