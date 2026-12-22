package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.ChronoBubble;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Blocos, itens e dados da Masmorra Arcana, registrados junto com os do mod. */
public final class DungeonContent {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ChronoBubble.MODID);

    /** Parede Selada: fecha a arena até as três Pedras de Selo estarem nos pedestais. */
    public static final DeferredBlock<Block> SEALED_WALL = ChronoBubble.BLOCKS.registerBlock("sealed_wall", Block::new, () -> unbreakable().lightLevel(s -> 7));
    public static final DeferredBlock<SealPedestalBlock> SEAL_PEDESTAL = ChronoBubble.BLOCKS.registerBlock("seal_pedestal", SealPedestalBlock::new,
            () -> unbreakable().noOcclusion().lightLevel(s -> s.getValue(SealPedestalBlock.FILLED) ? 10 : 0));
    public static final DeferredBlock<ArcaneDoorBlock> ARCANE_DOOR = ChronoBubble.BLOCKS.registerBlock("arcane_door", ArcaneDoorBlock::new, DungeonContent::unbreakable);
    public static final DeferredBlock<OrderBookshelfBlock> ORDER_BOOKSHELF = ChronoBubble.BLOCKS.registerBlock("order_bookshelf", OrderBookshelfBlock::new, DungeonContent::unbreakable);
    public static final DeferredBlock<GuardianRuneBlock> GUARDIAN_RUNE = ChronoBubble.BLOCKS.registerBlock("guardian_rune", GuardianRuneBlock::new,
            () -> unbreakable().lightLevel(s -> s.getValue(GuardianRuneBlock.SPENT) ? 0 : 7));
    public static final Supplier<BlockEntityType<GuardianRuneBlockEntity>> GUARDIAN_RUNE_ENTITY = BLOCK_ENTITIES.register("guardian_rune",
            () -> new BlockEntityType<>(GuardianRuneBlockEntity::new, GUARDIAN_RUNE.get()));

    /** De qual masmorra é a Chave Arcana (dimensão e chunk de início). Sem isto, abre portas postas fora de uma masmorra. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> DUNGEON = ChronoBubble.COMPONENTS.registerComponentType("dungeon",
            b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    /** Marca no mob: é o guardião da runa que está em {@code rune}. */
    public record Guardian(GuardianKind kind, GlobalPos rune) {
        static final com.mojang.serialization.MapCodec<Guardian> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                GuardianKind.CODEC.fieldOf("kind").forGetter(Guardian::kind), GlobalPos.CODEC.fieldOf("rune").forGetter(Guardian::rune)).apply(i, Guardian::new));
    }

    public static final Supplier<AttachmentType<Guardian>> GUARDIAN = ChronoBubble.ATTACHMENTS.register("dungeon_guardian",
            () -> AttachmentType.<Guardian>builder(() -> {
                throw new IllegalStateException("só com setData");
            }).serialize(Guardian.CODEC).build());

    public static final Map<GuardianKind, DeferredItem<Item>> SEAL_STONES = new EnumMap<>(GuardianKind.class);
    public static final DeferredItem<Item> ARCANE_KEY = lore("arcane_key", Rarity.RARE, 1);
    public static final DeferredItem<Item> VOID_CRYSTAL = lore("void_crystal", Rarity.UNCOMMON, 64);
    public static final DeferredItem<Item> ILLEGIBLE_FRAGMENT = lore("illegible_fragment", Rarity.RARE, 16);

    static {
        for (GuardianKind k : GuardianKind.values()) SEAL_STONES.put(k, lore("seal_stone_" + k.getSerializedName(), Rarity.RARE, 16));
        for (DeferredBlock<?> b : List.of(SEALED_WALL, SEAL_PEDESTAL, ARCANE_DOOR, ORDER_BOOKSHELF, GUARDIAN_RUNE)) ChronoBubble.ITEMS.registerSimpleBlockItem(b);
    }

    public static final DeferredItem<VoidKnightSword> VOID_KNIGHT_SWORD = ChronoBubble.ITEMS.registerItem("void_knight_sword", VoidKnightSword::new,
            () -> new Item.Properties().sword(net.minecraft.world.item.ToolMaterial.NETHERITE, 3.0F, -2.4F).rarity(Rarity.EPIC).fireResistant());
    /** O chefe não é salvo no mundo: a arena o põe de volta no trono ({@link KnightArena}). */
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<VoidKnight>> VOID_KNIGHT =
            ChronoBubble.ENTITIES.registerEntityType("void_knight", VoidKnight::new, net.minecraft.world.entity.MobCategory.MONSTER,
                    b -> b.sized(1.4F, 3.7F).eyeHeight(3.3F).fireImmune().noSave().clientTrackingRange(10).updateInterval(1));
    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> VOID_KNIGHT_EGG = ChronoBubble.ITEMS.registerItem("void_knight_spawn_egg",
            net.minecraft.world.item.SpawnEggItem::new, () -> new Item.Properties().spawnEgg(VOID_KNIGHT.get()));

    /** Qual das cinco páginas (0 a 4). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PAGE = ChronoBubble.COMPONENTS.registerComponentType("page",
            b -> b.persistent(Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
    public static final DeferredItem<GrimoirePageItem> GRIMOIRE_PAGE = ChronoBubble.ITEMS.registerItem("black_grimoire_page", GrimoirePageItem::new,
            () -> new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<ManaPotionItem> MANA_POTION = ChronoBubble.ITEMS.registerItem("mana_potion", ManaPotionItem::new,
            () -> new Item.Properties().stacksTo(16).component(net.minecraft.core.component.DataComponents.CONSUMABLE, net.minecraft.world.item.component.Consumables.DEFAULT_DRINK)
                    .usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE).useCooldown(10.0F));
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<Archivist>> ARCHIVIST =
            ChronoBubble.ENTITIES.registerEntityType("archivist", Archivist::new, net.minecraft.world.entity.MobCategory.MISC,
                    b -> b.sized(0.8F, 2.1F).eyeHeight(1.75F).fireImmune().clientTrackingRange(8));
    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> ARCHIVIST_EGG = ChronoBubble.ITEMS.registerItem("archivist_spawn_egg",
            net.minecraft.world.item.SpawnEggItem::new, () -> new Item.Properties().spawnEgg(ARCHIVIST.get()));
    /** O que o Arquivista lembra do jogador: as páginas lidas e se já conversaram ({@link Archive}). */
    public static final Supplier<AttachmentType<Integer>> ARCHIVIST_MEMORY = ChronoBubble.ATTACHMENTS.register("archivist",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("v")).copyOnDeath().build());

    private DungeonContent() {
    }

    private static BlockBehaviour.Properties unbreakable() {
        return BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).noLootTable();
    }

    /** Item simples com uma linha de história na dica ({@code item.chrono_bubble.<id>.lore}). */
    private static DeferredItem<Item> lore(String id, Rarity rarity, int stack) {
        return ChronoBubble.ITEMS.registerItem(id, LoreItem::new, () -> new Item.Properties().stacksTo(stack).rarity(rarity));
    }

    static final class LoreItem extends Item {
        LoreItem(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
                                    Consumer<net.minecraft.network.chat.Component> builder, net.minecraft.world.item.TooltipFlag flag) {
            builder.accept(net.minecraft.network.chat.Component.translatable(getDescriptionId() + ".lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    /** Chamado no construtor do mod, antes dos registros (carrega esta classe). */
    public static void register(IEventBus modBus, IEventBus gameBus) {
        BLOCK_ENTITIES.register(modBus);
        DungeonGuard.register(gameBus);
        GuardianRuneBlockEntity.register(gameBus);
        KnightArena.register(gameBus);
        KnightCollapse.register(gameBus);
        VoidKnightSword.register(gameBus);
    }
}
