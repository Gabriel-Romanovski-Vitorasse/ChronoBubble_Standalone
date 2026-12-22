package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.Magic;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.TimeMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** O que o Arquivista faz, no servidor: aparecer na biblioteca, conversar, trocar e ler Fragmentos. */
public final class Archive {
    /** Ações do cliente ({@link Payloads.ArchivistAction}). */
    public static final int POTION = 0, BOOK = 1, MAP = 2, REPEATED = 3, READ = 4, GATHER = 5;
    /** Diante do atril, na peça {@code order_library} (antes de girar). */
    private static final Vec3 PLACE = new Vec3(7.5D, 1.0D, 5.6D);
    private static final double REACH = 8.0D;
    private static final int SEARCH_REST = 100;
    /** No dado salvo do jogador: os cinco primeiros bits são as páginas lidas; este, se já conversaram. */
    private static final int MET = 1 << ArchivistRules.PAGES;

    /** O Arquivista de cada biblioteca visitada, para nunca haver dois. */
    private static final Map<GlobalPos, Archivist> RESIDENTS = new HashMap<>();

    static void clear() {
        RESIDENTS.clear();
    }

    private Archive() {
    }

    /** Há um jogador na biblioteca: o Arquivista dela está no lugar? */
    static void visit(ServerLevel level, PoolElementStructurePiece library) {
        Vec3 at = StructureTemplate.transform(PLACE, Mirror.NONE, library.getRotation(), BlockPos.ZERO).add(Vec3.atLowerCornerOf(library.getPosition()));
        if (!level.isPositionEntityTicking(BlockPos.containing(at))) return;
        List<Archivist> here = level.getEntitiesOfClass(Archivist.class, AABB.of(library.getBoundingBox()), Archivist::isAlive);
        if (!here.isEmpty()) {                                                  // sobrou um (ovo, /tp): o residente cede o lugar
            for (Archivist extra : here) if (here.size() > 1 && !extra.shouldBeSaved()) {
                extra.discard();
                break;
            }
            return;
        }
        Archivist who = DungeonContent.ARCHIVIST.get().create(level, EntitySpawnReason.STRUCTURE);
        if (who == null) return;
        who.settle(at);
        Archivist away = RESIDENTS.put(GlobalPos.of(level.dimension(), BlockPos.containing(at)), who);
        if (away != null && !away.isRemoved()) away.discard();                  // o antigo foi levado (/tp) para um lugar não carregado
        level.addFreshEntity(who);
    }

    static void talk(ServerPlayer p, Archivist who) {
        int memory = p.getData(DungeonContent.ARCHIVIST_MEMORY);
        String line = (memory & MET) == 0 ? "intro"
                : Boolean.TRUE.equals(p.getData(com.gabriel.chronobubble.ChronoBubble.DEVIL_CONTRACT)) ? "contract" : (memory & ArchivistRules.ALL_PAGES) == ArchivistRules.ALL_PAGES ? "five_pages"
                : Magic.ANTIMAGIC.equals(TimeMagic.magic(p)) ? "antimagic" : "";
        p.setData(DungeonContent.ARCHIVIST_MEMORY, memory | MET);
        sound(who, SoundEvents.BOOK_PAGE_TURN);
        send(p, who, line, -1, true);
    }

    private static void send(ServerPlayer p, Archivist who, String line, int page, boolean open) {
        ServerLevel level = p.level();
        StructureStart start = DungeonGuard.library(level, who.blockPosition());
        int placed = 0, held = 0;
        boolean knight = false, vault = false, key = false;
        if (start != null) {
            BlockPos id = start.getChunkPos().getWorldPosition();
            placed = DungeonGuard.sealsPlaced(level, start);
            knight = KnightData.of(level).defeated(id);
            vault = DungeonGuard.vaultOpen(level, start);
            for (GuardianKind k : GuardianKind.values()) if (count(p, k.stone()) > 0) held |= 1 << k.ordinal();
            for (ItemStack s : p.getInventory()) {
                key |= s.is(DungeonContent.ARCANE_KEY.get()) && s.get(DungeonContent.DUNGEON.get()) instanceof net.minecraft.core.GlobalPos at && at.pos().equals(id) && at.dimension() == level.dimension();
            }
        }
        String tip = start == null ? "tip_away" : ArchivistRules.tip(placed, held, knight, vault, key);
        PacketDistributor.sendToPlayer(p, new Payloads.ArchivistState(who.getId(), open, line.isEmpty() ? tip : line, tip, start != null,
                placed | held << 3 | (knight ? 64 : 0) | (vault ? 128 : 0), p.getData(DungeonContent.ARCHIVIST_MEMORY) & ArchivistRules.ALL_PAGES, page));
    }

    /** Um pedido da tela. O cliente não decide nada: distância, itens e preço são conferidos aqui. */
    public static void action(ServerPlayer p, int entity, int action) {
        if (!(p.level().getEntity(entity) instanceof Archivist who) || !who.isAlive() || !p.isAlive() || p.isSpectator()
                || p.distanceToSqr(who) > REACH * REACH) return;
        int page = -1;
        String line = switch (action) {
            case POTION -> buy(p, ArchivistConfig.POTION_PRICE.get(), new ItemStack(DungeonContent.MANA_POTION.get()));
            case BOOK -> buy(p, ArchivistConfig.BOOK_PRICE.get(), EnchantmentHelper.enchantItem(p.getRandom(), new ItemStack(Items.BOOK), 30, p.registryAccess(),
                    p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.ON_RANDOM_LOOT)));
            case MAP -> map(p, who);
            case REPEATED -> repeated(p);
            case READ -> {
                page = read(p);
                yield page < 0 ? "no_fragment" : "read";
            }
            case GATHER -> gather(p);
            default -> null;
        };
        if (line == null) return;
        if (line.equals("gathered")) sound(who, SoundEvents.WITHER_AMBIENT);
        else if (line.equals("traded") || line.equals("read")) sound(who, line.equals("read") ? SoundEvents.ENCHANTMENT_TABLE_USE : SoundEvents.AMETHYST_BLOCK_CHIME);
        send(p, who, line, page, false);
    }

    private static String buy(ServerPlayer p, int price, ItemStack goods) {
        if (!pay(p, price)) return "no_crystals";
        give(p, goods);
        return "traded";
    }

    private static String map(ServerPlayer p, Archivist who) {
        ServerLevel level = p.level();
        int price = ArchivistConfig.MAP_PRICE.get();
        if (count(p, DungeonContent.VOID_CRYSTAL.get()) < price) return "no_crystals";
        if (level.getGameTime() < who.nextSearch) return "map_wait";
        who.nextSearch = level.getGameTime() + SEARCH_REST;
        DungeonGuard.claim(level, who.blockPosition());                         // a masmorra dele não serve de resposta
        BlockPos to = level.findNearestMapStructure(DungeonGuard.DUNGEONS, who.blockPosition(), ArchivistConfig.MAP_RADIUS.get(), true);
        if (to == null) return "map_none";
        if (!pay(p, price)) return "no_crystals";
        ItemStack map = MapItem.create(level, to.getX(), to.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, to, "+", MapDecorationTypes.RED_X);
        map.set(net.minecraft.core.component.DataComponents.ITEM_NAME, Component.translatable("item.chrono_bubble.order_map"));
        give(p, map);
        return "traded";
    }

    private static String repeated(ServerPlayer p) {
        int page = ArchivistRules.repeated(GrimoirePageItem.copies(p));
        if (page < 0) return "no_repeated";
        for (ItemStack s : p.getInventory()) {
            if (GrimoirePageItem.page(s) != page) continue;
            s.shrink(1);
            give(p, new ItemStack(DungeonContent.VOID_CRYSTAL.get(), ArchivistConfig.REPEATED_VALUE.get()));
            return "traded";
        }
        return "no_repeated";
    }

    /** Junta as cinco páginas no Grimório Negro. */
    private static String gather(ServerPlayer p) {
        if (!ArchivistRules.complete(GrimoirePageItem.copies(p))) return "pages_missing";
        int taken = 0;
        for (ItemStack s : p.getInventory()) {
            int page = GrimoirePageItem.page(s);
            if (page < 0 || (taken >> page & 1) != 0) continue;
            taken |= 1 << page;
            s.shrink(1);
        }
        p.getInventory().setChanged();
        give(p, new ItemStack(com.gabriel.chronobubble.ChronoBubble.BLACK_GRIMOIRE.get()));
        return "gathered";
    }

    /** Lê um Fragmento Ilegível: devolve a página, ou -1 se faltou o fragmento ou o pagamento. */
    private static int read(ServerPlayer p) {
        if (count(p, DungeonContent.ILLEGIBLE_FRAGMENT.get()) < 1 || !pay(p, ArchivistConfig.READING_PRICE.get())) return -1;
        take(p.getInventory(), DungeonContent.ILLEGIBLE_FRAGMENT.get(), 1);
        int memory = p.getData(DungeonContent.ARCHIVIST_MEMORY), held = 0;
        for (ItemStack s : p.getInventory()) if (GrimoirePageItem.page(s) >= 0) held |= 1 << GrimoirePageItem.page(s);
        int page = ArchivistRules.nextPage(memory & ArchivistRules.ALL_PAGES, held, p.getRandom().nextDouble());
        p.setData(DungeonContent.ARCHIVIST_MEMORY, memory | 1 << page);
        give(p, GrimoirePageItem.of(page));
        return page;
    }

    public static int count(net.minecraft.world.entity.player.Player p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory()) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static boolean pay(ServerPlayer p, int crystals) {
        if (count(p, DungeonContent.VOID_CRYSTAL.get()) < crystals) return false;
        take(p.getInventory(), DungeonContent.VOID_CRYSTAL.get(), crystals);
        return true;
    }

    private static void take(Inventory inv, Item item, int n) {
        for (ItemStack s : inv) {
            if (n <= 0) return;
            if (!s.is(item)) continue;
            int k = Math.min(n, s.getCount());
            s.shrink(k);
            n -= k;
        }
        inv.setChanged();
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        p.addItem(stack);
        if (!stack.isEmpty()) p.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    private static void sound(Archivist who, SoundEvent s) {
        who.level().playSound(null, who.getX(), who.getY() + 1.5D, who.getZ(), s, SoundSource.NEUTRAL, 1.0F, 0.9F);
    }

    private static void sound(Archivist who, net.minecraft.core.Holder<SoundEvent> s) {
        sound(who, s.value());
    }
}
