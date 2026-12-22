package com.gabriel.chronobubble.client;

import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.dungeon.Archive;
import com.gabriel.chronobubble.dungeon.Archivist;
import com.gabriel.chronobubble.dungeon.ArchivistConfig;
import com.gabriel.chronobubble.dungeon.ArchivistRules;
import com.gabriel.chronobubble.dungeon.DungeonContent;
import com.gabriel.chronobubble.dungeon.GrimoirePageItem;
import com.gabriel.chronobubble.dungeon.GuardianKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * A tela do Arquivista: conversa (com o caminho da masmorra), trocas e fragmentos. Só mostra o que o servidor mandou
 * ({@link Payloads.ArchivistState}) e pede ações; quem confere preço, itens e distância é o servidor.
 */
public final class ArchivistScreen extends Screen {
    private static final int TALK = 0, TRADES = 1, PAGES = 2;
    private static final int H = 200, SIDE = 92, ROW = 38, TAB_H = 15;
    private static final int INK = 0xFFE8E2D0, SOFT = 0xFF96929F, FAINT = 0xFF64626E, GOLD = 0xFFF0CE78, BLUE = 0xFF78D2FF, GREEN = 0xFF6EDC8C,
            EDGE = 0xFFB09660, BACK = 0xF2121424, LINE = 0xFF3A3A58, CARD = 0xFF1E2138;

    /** Uma troca da lista: o que dá, o que recebe, os textos e a ação do servidor. */
    private record Trade(ItemStack give, ItemStack get, String name, Object[] args, int action) {
    }

    private Payloads.ArchivistState state;
    private Component line;
    /** O resultado da última troca ou leitura, até trocar de aba. */
    private Component notice;
    private int tab, page = -1, w, px, py, x, right;
    private final List<Trade> trades = new ArrayList<>();
    private final List<Button> tradeButtons = new ArrayList<>(), pageButtons = new ArrayList<>(), talkButtons = new ArrayList<>(), tabs = new ArrayList<>();
    private Button read, gather;

    ArchivistScreen(Payloads.ArchivistState state) {
        super(Component.translatable("entity.chrono_bubble.archivist"));
        this.state = state;
        this.line = say(state.line());
    }

    private static Component say(String key) {
        return Component.translatable("archivist.chrono_bubble." + key);
    }

    /** Chegou um estado do servidor: abre a tela ou atualiza a que está aberta com ele. */
    static void receive(Payloads.ArchivistState s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof ArchivistScreen open && open.state.entity() == s.entity()) open.update(s);
        else if (s.open()) mc.gui.setScreen(new ArchivistScreen(s));
    }

    private void update(Payloads.ArchivistState s) {
        state = s;
        notice = line = say(s.line());
        if (s.page() >= 0) page = s.page();
        refresh();
    }

    @Override
    protected void init() {
        w = Math.min(340, width - 8);
        px = (width - w) / 2;
        py = (height - H) / 2 + TAB_H / 2;
        x = px + SIDE + 6;
        right = px + w - 8;
        int inner = right - x;
        tabs.clear();
        talkButtons.clear();
        tradeButtons.clear();
        pageButtons.clear();
        String[] names = { "tab_talk", "tab_trades", "tab_pages" };
        int tw = Math.min(76, (inner + 4) / 3 - 4);
        for (int i = 0; i < 3; i++) {
            int t = i;
            tabs.add(add(say(names[i]), x + i * (tw + 4), py - TAB_H, tw, TAB_H, () -> {
                tab = t;
                line = say(state.tip());
                notice = null;
                refresh();
            }));
        }
        String[] asks = { "ask_who", "ask_knight", "ask_now" };
        int spare = inner - 4, bx = x;                                          // o que sobra dos textos é dividido por igual
        for (String ask : asks) spare -= font.width(say(ask));
        for (int i = 0; i < 3; i++) {
            int q = i, bw = font.width(say(asks[i])) + spare / 3;
            talkButtons.add(add(say(asks[i]), bx, py + H - 24, bw, 16, () -> line = say(
                    q == 0 ? "who" : q == 2 ? state.tip() : knightDown() ? "knight_after" : "knight")));
            bx += bw + 2;
        }
        trades.clear();
        ItemStack crystal = new ItemStack(DungeonContent.VOID_CRYSTAL.get());
        trades.add(new Trade(crystal.copyWithCount(ArchivistConfig.POTION_PRICE.get()), new ItemStack(DungeonContent.MANA_POTION.get()), "potion",
                new Object[] { Math.round(ArchivistConfig.POTION_MANA.get()) }, Archive.POTION));
        trades.add(new Trade(crystal.copyWithCount(ArchivistConfig.BOOK_PRICE.get()), new ItemStack(Items.ENCHANTED_BOOK), "book", new Object[0], Archive.BOOK));
        trades.add(new Trade(crystal.copyWithCount(ArchivistConfig.MAP_PRICE.get()), new ItemStack(Items.FILLED_MAP), "map", new Object[0], Archive.MAP));
        trades.add(new Trade(GrimoirePageItem.of(0), crystal.copyWithCount(ArchivistConfig.REPEATED_VALUE.get()), "repeated",
                new Object[] { ArchivistConfig.REPEATED_VALUE.get() }, Archive.REPEATED));
        for (int i = 0; i < trades.size(); i++) {
            int action = trades.get(i).action;
            tradeButtons.add(add(say("trade"), right - 52, rowY(i) + 9, 46, 16, () -> send(action)));
        }
        int cw = (inner + 4) / ArchivistRules.PAGES - 4;
        for (int i = 0; i < ArchivistRules.PAGES; i++) {
            int n = i;
            pageButtons.add(add(Component.literal(GrimoirePageItem.ROMAN[i]), x + i * (cw + 4), py + 21, cw, 40, () -> page = page == n ? -1 : n));
        }
        read = add(say("ask_read"), right - 76, py + H - 24, 76, 16, () -> send(Archive.READ));
        gather = add(say("ask_gather"), x, py + H - 50, inner, 16, () -> {
            page = -1;                                                          // a resposta dele aparece no lugar do texto
            send(Archive.GATHER);
        });
        refresh();
    }

    private int rowY(int i) {
        return py + 24 + i * ROW;
    }

    private Button add(Component text, int bx, int by, int bw, int bh, Runnable action) {
        return addRenderableWidget(new Flat(bx, by, bw, bh, text, b -> action.run()));
    }

    private void send(int action) {
        ClientPacketDistributor.sendToServer(new Payloads.ArchivistAction(state.entity(), action));
    }

    private boolean knightDown() {
        return (state.path() & 64) != 0;
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    /** Liga e desliga os botões pela aba e pelo que o jogador tem. */
    private void refresh() {
        LocalPlayer p = player();
        if (p == null || read == null) return;
        int crystals = Archive.count(p, DungeonContent.VOID_CRYSTAL.get());
        int[] copies = GrimoirePageItem.copies(p);
        for (Button b : talkButtons) b.visible = tab == TALK;
        for (int i = 0; i < tradeButtons.size(); i++) {
            Trade t = trades.get(i);
            tradeButtons.get(i).visible = tab == TRADES;
            tradeButtons.get(i).active = t.action == Archive.REPEATED ? ArchivistRules.repeated(copies) >= 0 : crystals >= t.give.getCount();
        }
        for (int i = 0; i < pageButtons.size(); i++) {
            pageButtons.get(i).visible = tab == PAGES;
            pageButtons.get(i).active = (state.pages() >> i & 1) != 0;
        }
        read.visible = tab == PAGES;
        gather.visible = tab == PAGES && ArchivistRules.complete(copies);
        read.active = crystals >= ArchivistConfig.READING_PRICE.get() && Archive.count(p, DungeonContent.ILLEGIBLE_FRAGMENT.get()) > 0;
    }

    @Override
    public void tick() {
        super.tick();
        LocalPlayer p = player();
        if (p == null || !p.isAlive() || !(p.level().getEntity(state.entity()) instanceof Archivist who) || p.distanceToSqr(who) > 64.0D) {
            onClose();
            return;
        }
        refresh();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(px, py, px + w, py + H, EDGE);
        g.fill(px + 1, py + 1, px + w - 1, py + H - 1, BACK | 0xFF000000);
        g.fill(px + 6, py + 6, px + SIDE - 2, py + H - 28, LINE);
        g.fill(px + 7, py + 7, px + SIDE - 3, py + H - 29, 0xFF0C0D18);
        g.centeredText(font, title, px + 6 + (SIDE - 8) / 2, py + H - 20, GOLD);
        if (player() != null && player().level().getEntity(state.entity()) instanceof Archivist who) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, px + 7, py + 7, px + SIDE - 3, py + H - 29, 42, 0.1F, mouseX, mouseY, who);
        }
        switch (tab) {
            case TRADES -> trades(g);
            case PAGES -> pages(g, mouseX, mouseY);
            default -> talk(g);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private int wrapped(GuiGraphicsExtractor g, Component text, int y, int color) {
        for (FormattedCharSequence s : font.split(text, right - x)) {
            g.text(font, s, x, y, color, true);
            y += 10;
        }
        return y;
    }

    private void talk(GuiGraphicsExtractor g) {
        int y = wrapped(g, line, py + 9, INK) + 5;
        if (!state.home() || y > py + 100) return;                              // fala comprida: o caminho aparece na próxima
        g.fill(x, y, right, y + 1, LINE);
        g.text(font, say("path"), x, y + 7, GOLD, true);
        int placed = state.path() & 7, held = state.path() >> 3 & 7;
        boolean next = true;                                                    // o primeiro que falta é o de agora
        y += 20;
        for (GuardianKind k : GuardianKind.values()) {
            boolean done = (placed >> k.ordinal() & 1) != 0, with = !done && (held >> k.ordinal() & 1) != 0;
            step(g, y, new ItemStack(k.stone()).getHoverName(), done ? "done" : with ? "held" : next ? "now" : "missing");
            next &= done || with;
            y += 12;
        }
        step(g, y, Component.translatable("entity.chrono_bubble.void_knight"), knightDown() ? "done" : next ? "now" : "missing");
        step(g, y + 12, say("vault"), (state.path() & 128) != 0 ? "done" : knightDown() ? "now" : "missing");
    }

    private void step(GuiGraphicsExtractor g, int y, Component name, String status) {
        int color = switch (status) {
            case "done" -> GREEN;
            case "held" -> BLUE;
            case "now" -> GOLD;
            default -> FAINT;
        };
        g.fill(x + 1, y, x + 8, y + 7, color);
        if (!status.equals("done")) g.fill(x + 2, y + 1, x + 7, y + 6, 0xFF121424);
        g.text(font, name, x + 14, y, status.equals("missing") ? SOFT : INK, true);
        Component s = say("path_" + status);
        g.text(font, s, right - font.width(s), y, color, true);
    }

    private void trades(GuiGraphicsExtractor g) {
        LocalPlayer p = player();
        Component head = notice != null ? notice
                : say("crystals").copy().append(" " + (p == null ? 0 : Archive.count(p, DungeonContent.VOID_CRYSTAL.get())));
        g.text(font, fit(head, right - x), x, py + 10, BLUE, true);
        for (int i = 0; i < trades.size(); i++) {
            Trade t = trades.get(i);
            int y = rowY(i);
            boolean on = tradeButtons.get(i).active;
            g.fill(x, y, right, y + 34, LINE);
            g.fill(x + 1, y + 1, right - 1, y + 33, CARD);
            g.item(t.give, x + 7, y + 9);
            g.itemDecorations(font, t.give, x + 7, y + 9);
            g.text(font, "→", x + 28, y + 13, SOFT, true);
            g.item(t.get, x + 40, y + 9);
            g.itemDecorations(font, t.get, x + 40, y + 9);
            int room = right - 56 - (x + 62);
            g.text(font, fit(say("trade_" + t.name), room), x + 62, y + 8, on ? INK : SOFT, true);
            g.text(font, fit(Component.translatable("archivist.chrono_bubble.trade_" + t.name + ".info", t.args), room), x + 62, y + 19, on ? SOFT : FAINT, true);
        }
    }

    /** O texto cortado para caber em {@code room} pixels. */
    private FormattedCharSequence fit(Component text, int room) {
        return net.minecraft.locale.Language.getInstance().getVisualOrder(font.substrByWidth(text, room));
    }

    private void pages(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, Component.translatable("archivist.chrono_bubble.pages_read", Integer.bitCount(state.pages()), ArchivistRules.PAGES), x, py + 9, BLUE, true);
        wrapped(g, page >= 0 ? GrimoirePageItem.text(page) : notice != null ? notice : say(state.pages() == 0 ? "pages_none" : "pages_pick"), py + 68, page >= 0 ? INK : SOFT);
        int y = py + H - 24;
        g.fill(x, y - 6, right, y - 5, LINE);
        ItemStack fragment = new ItemStack(DungeonContent.ILLEGIBLE_FRAGMENT.get());
        g.item(fragment, x, y);
        boolean over = mouseY >= y && mouseY < y + 16 && mouseX >= x;
        if (over && mouseX < x + 18) g.setTooltipForNextFrame(font, fragment, mouseX, mouseY);
        int cost = ArchivistConfig.READING_PRICE.get();
        if (cost == 0) return;
        ItemStack price = new ItemStack(DungeonContent.VOID_CRYSTAL.get(), cost);
        g.text(font, "+", x + 20, y + 5, SOFT, true);
        g.item(price, x + 28, y);
        g.itemDecorations(font, price, x + 28, y);
        if (over && mouseX >= x + 28 && mouseX < x + 44) g.setTooltipForNextFrame(font, price, mouseX, mouseY);
    }

    /** Botão chato com borda de pergaminho, no estilo da tela; os das páginas mostram a folha. */
    private final class Flat extends Button {
        Flat(int bx, int by, int bw, int bh, Component text, OnPress press) {
            super(bx, by, bw, bh, text, press, DEFAULT_NARRATION);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            boolean isTab = tabs.contains(this), isPage = pageButtons.contains(this);
            boolean chosen = isTab ? tabs.indexOf(this) == tab : isPage && pageButtons.indexOf(this) == page;
            boolean bright = isTab ? chosen || isHoveredOrFocused() : active;
            int x0 = getX(), y0 = getY(), x1 = x0 + getWidth(), y1 = y0 + getHeight();
            g.fill(x0, y0, x1, y1, isPage ? chosen || active && isHoveredOrFocused() ? EDGE : LINE : isTab || active ? EDGE : LINE);
            int inside = isTab ? chosen ? 0xFF121424 : 0xFF24222C : isPage ? CARD : active ? isHoveredOrFocused() ? 0xFF5A5060 : 0xFF34303C : 0xFF1A1B28;
            g.fill(x0 + 1, y0 + 1, x1 - 1, isTab ? chosen ? y1 + 1 : y1 : y1 - 1, inside);
            int ty = isPage ? y1 - 11 : y0 + (getHeight() - 7) / 2;
            if (isPage) {
                g.item(GrimoirePageItem.of(pageButtons.indexOf(this)), x0 + (getWidth() - 16) / 2, y0 + 6);
                if (!active) g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 13, 0xC01E2138);
            }
            FormattedCharSequence label = fit(getMessage(), getWidth() - 2);
            g.text(font, label, x0 + (getWidth() - font.width(label)) / 2, ty, bright ? isPage ? INK : GOLD : FAINT, true);
        }
    }
}
