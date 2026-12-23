package com.gabriel.chronobubble;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** ChronoBubble (26.3): magia de Tempo independente, sem o Block Clover. */
@Mod(ChronoBubble.MODID)
public class ChronoBubble {
    public static final String MODID = "chrono_bubble";
    public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(MODID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    public static final DeferredHolder<MobEffect, ChronoStasisEffect> STASIS = EFFECTS.register("chrono_stasis", ChronoStasisEffect::new);
    /** Forma de Sapo: o Feiti\u00e7o do Sapo em jogadores. */
    public static final DeferredHolder<MobEffect, FrogFormEffect> FROG_FORM = EFFECTS.register("frog_form", FrogFormEffect::new);
    /** Tamanho (transmuta\u00e7\u00e3o): gigante, min\u00fasculo e encolhido. */
    public static final DeferredHolder<MobEffect, SizeEffect> GIANT = EFFECTS.register("giant", SizeEffect::giant);
    public static final DeferredHolder<MobEffect, SizeEffect> TINY = EFFECTS.register("tiny", SizeEffect::tiny);
    public static final DeferredHolder<MobEffect, SizeEffect> SHRUNK = EFFECTS.register("shrunk", SizeEffect::shrunk);
    /** Disfarce (transmuta\u00e7\u00e3o): o jogador vira o mob que copiou. */
    public static final DeferredHolder<MobEffect, DisguiseEffect> DISGUISE = EFFECTS.register("disguise", DisguiseEffect::new);
    /** Reflexo de Luz (magia da luz): os pr\u00f3ximos golpes s\u00e3o desviados sozinhos. */
    /** Sem magia (Corte da Magia do Cavaleiro do Vazio). */
    public static final DeferredHolder<MobEffect, MagicCut.Effect> MAGIC_CUT = EFFECTS.register("magic_cut", MagicCut.Effect::new);
    public static final DeferredHolder<MobEffect, LightReflexEffect> LIGHT_REFLEX = EFFECTS.register("light_reflex", LightReflexEffect::new);

    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<StasisOrb>> STASIS_ORB = ENTITIES.registerEntityType("stasis_orb",
            StasisOrb::new, MobCategory.MISC, b -> b.sized(0.3F, 0.3F).clientTrackingRange(4).updateInterval(10));
    /** Mobs da Masmorra Arcana (veja dungeon.DungeonMobs). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.gabriel.chronobubble.dungeon.DungeonMobs.RunicSentinel>> RUNIC_SENTINEL =
            ENTITIES.registerEntityType("runic_sentinel", com.gabriel.chronobubble.dungeon.DungeonMobs.RunicSentinel::new, MobCategory.MONSTER,
                    b -> b.sized(0.6F, 1.95F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<com.gabriel.chronobubble.dungeon.DungeonMobs.ManaWraith>> MANA_WRAITH =
            ENTITIES.registerEntityType("mana_wraith", com.gabriel.chronobubble.dungeon.DungeonMobs.ManaWraith::new, MobCategory.MONSTER,
                    b -> b.sized(0.4F, 0.8F).fireImmune().clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<com.gabriel.chronobubble.dungeon.DungeonMobs.RenegadeMage>> RENEGADE_MAGE =
            ENTITIES.registerEntityType("renegade_mage", com.gabriel.chronobubble.dungeon.DungeonMobs.RenegadeMage::new, MobCategory.MONSTER,
                    b -> b.sized(0.6F, 1.95F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<com.gabriel.chronobubble.dungeon.DungeonMobs.WanderingBlade>> WANDERING_BLADE =
            ENTITIES.registerEntityType("wandering_blade", com.gabriel.chronobubble.dungeon.DungeonMobs.WanderingBlade::new, MobCategory.MONSTER,
                    b -> b.sized(0.6F, 1.99F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<com.gabriel.chronobubble.dungeon.DungeonMobs.RunicKnight>> RUNIC_KNIGHT =
            ENTITIES.registerEntityType("runic_knight", com.gabriel.chronobubble.dungeon.DungeonMobs.RunicKnight::new, MobCategory.MONSTER,
                    b -> b.sized(0.7F, 2.4F).fireImmune().clientTrackingRange(8));
    /** Espada de luz (Espadas do Julgamento). */
    public static final DeferredHolder<EntityType<?>, EntityType<LightSword>> LIGHT_SWORD_ENTITY = ENTITIES.registerEntityType("light_sword",
            LightSword::new, MobCategory.MISC, b -> b.sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(2));

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    public static final DeferredHolder<SoundEvent, SoundEvent> STASIS_START = SOUNDS.register("stasis_start",
            () -> SoundEvent.createVariableRangeEvent(id("stasis_start")));
    public static final DeferredHolder<SoundEvent, SoundEvent> STASIS_END = SOUNDS.register("stasis_end",
            () -> SoundEvent.createVariableRangeEvent(id("stasis_end")));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    /** Altar dos Grim\u00f3rios (Torre dos Grim\u00f3rios): sorteia o grim\u00f3rio de cada jogador, uma vez s\u00f3. */
    public static final DeferredBlock<GrimoireAltarBlock> GRIMOIRE_ALTAR = BLOCKS.registerBlock("grimoire_altar", GrimoireAltarBlock::new,
            () -> BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).lightLevel(s -> 10).noLootTable());
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredItem<BlockItem> GRIMOIRE_ALTAR_ITEM = ITEMS.registerSimpleBlockItem(GRIMOIRE_ALTAR);
    /** Grim\u00f3rio do Tempo: desperta a magia do tempo para sempre e depois abre o menu das magias. */
    public static final DeferredItem<TimeGrimoire> TIME_GRIMOIRE = ITEMS.registerItem("time_grimoire",
            props -> new TimeGrimoire(props, Magic.TIME), () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** Grim\u00f3rio do Rel\u00e2mpago: desperta a magia do rel\u00e2mpago (recurso: Carga). */
    public static final DeferredItem<TimeGrimoire> LIGHTNING_GRIMOIRE = ITEMS.registerItem("lightning_grimoire",
            props -> new TimeGrimoire(props, Magic.LIGHTNING), () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** Grim\u00f3rio da Transmuta\u00e7\u00e3o: transforma\u00e7\u00f5es (a primeira \u00e9 o Feiti\u00e7o do Sapo). */
    public static final DeferredItem<TimeGrimoire> TRANSMUTATION_GRIMOIRE = ITEMS.registerItem("transmutation_grimoire",
            props -> new TimeGrimoire(props, Magic.TRANSMUTATION), () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** S\u00f3 o desenho da espada de luz voando (n\u00e3o aparece no criativo). */
    public static final DeferredItem<Item> LIGHT_SWORD = ITEMS.registerSimpleItem("light_sword");
    /** Espada de Luz empunhada (Alt da Flecha de Luz): tempor\u00e1ria, dano pela Radi\u00e2ncia. */
    public static final DeferredItem<LightBladeItem> LIGHT_BLADE = ITEMS.registerItem("light_blade", LightBladeItem::new);
    /** Espadas da Antimagia (saem do Grimório Negro): dano e velocidade de cada uma. */
    public static final DeferredItem<AntimagicSwordItem> DEMON_SLAYER_SWORD = ITEMS.registerItem("demon_slayer_sword",
            props -> new AntimagicSwordItem(props, AntimagicMagic.SLAYER, 13.0D, -3.3D), () -> new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<AntimagicSwordItem> DEMON_DWELLER_SWORD = ITEMS.registerItem("demon_dweller_sword",
            props -> new AntimagicSwordItem(props, AntimagicMagic.DWELLER, 8.0D, -2.5D), () -> new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<AntimagicSwordItem> DEMON_DESTROYER_SWORD = ITEMS.registerItem("demon_destroyer_sword",
            props -> new AntimagicSwordItem(props, AntimagicMagic.DESTROYER, 10.0D, -2.9D), () -> new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<AntimagicSwordItem> DEMON_SLASHER_KATANA = ITEMS.registerItem("demon_slasher_katana",
            props -> new AntimagicSwordItem(props, AntimagicMagic.SLASHER, 7.0D, -2.0D), () -> new Item.Properties().rarity(Rarity.EPIC));
    /** Grimório Negro de cinco folhas: desperta a Antimagia. */
    public static final DeferredItem<TimeGrimoire> BLACK_GRIMOIRE = ITEMS.registerItem("antimagic_grimoire",
            props -> new TimeGrimoire(props, Magic.ANTIMAGIC), () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** Ovos de spawn dos mobs da Masmorra Arcana. */
    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> RUNIC_SENTINEL_EGG = ITEMS.registerItem("runic_sentinel_spawn_egg",
            net.minecraft.world.item.SpawnEggItem::new, () -> new Item.Properties().spawnEgg(RUNIC_SENTINEL.get()));
    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> MANA_WRAITH_EGG = ITEMS.registerItem("mana_wraith_spawn_egg",
            net.minecraft.world.item.SpawnEggItem::new, () -> new Item.Properties().spawnEgg(MANA_WRAITH.get()));
    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> RENEGADE_MAGE_EGG = ITEMS.registerItem("renegade_mage_spawn_egg",
            net.minecraft.world.item.SpawnEggItem::new, () -> new Item.Properties().spawnEgg(RENEGADE_MAGE.get()));
    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> WANDERING_BLADE_EGG = ITEMS.registerItem("wandering_blade_spawn_egg",
            net.minecraft.world.item.SpawnEggItem::new, () -> new Item.Properties().spawnEgg(WANDERING_BLADE.get()));
    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> RUNIC_KNIGHT_EGG = ITEMS.registerItem("runic_knight_spawn_egg",
            net.minecraft.world.item.SpawnEggItem::new, () -> new Item.Properties().spawnEgg(RUNIC_KNIGHT.get()));
    /** Grim\u00f3rio da Luz: feixes, teleporte de luz e cura (recurso: Radi\u00e2ncia). */
    public static final DeferredItem<TimeGrimoire> LIGHT_GRIMOIRE = ITEMS.registerItem("light_grimoire",
            props -> new TimeGrimoire(props, Magic.LIGHT), () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    /** Grim\u00f3rio da Estrela: estrelas no mundo, constela\u00e7\u00f5es e teleporte (recurso: Brilho Estelar). */
    public static final DeferredItem<TimeGrimoire> STAR_GRIMOIRE = ITEMS.registerItem("star_grimoire",
            props -> new TimeGrimoire(props, Magic.STAR), () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    /** Grim\u00f3rio do Espa\u00e7o: cortes que recortam o espa\u00e7o (recurso extra: Fragmentos de Espa\u00e7o). */
    public static final DeferredItem<TimeGrimoire> SPATIAL_GRIMOIRE = ITEMS.registerItem("spatial_grimoire",
            props -> new TimeGrimoire(props, Magic.SPATIAL), () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    /** Conjunto do Rei Mago: estrela, manto, vestes e botas (visual tirado da skin do Rei Mago feita pelo Gabriel). */
    public static final ArmorMaterial WIZARD_KING = new ArmorMaterial(20,
            java.util.Map.of(ArmorType.BOOTS, 2, ArmorType.LEGGINGS, 5, ArmorType.CHESTPLATE, 6, ArmorType.HELMET, 2, ArmorType.BODY, 5),
            25, SoundEvents.ARMOR_EQUIP_LEATHER, 1.0F, 0.0F, ItemTags.WOOL,
            ResourceKey.create(EquipmentAssets.ROOT_ID, id("wizard_king")));
    public static final DeferredItem<WizardKingArmor> WIZARD_KING_STAR = ITEMS.registerItem("wizard_king_star",
            WizardKingArmor::new, () -> new Item.Properties().humanoidArmor(WIZARD_KING, ArmorType.HELMET).rarity(Rarity.EPIC));
    public static final DeferredItem<WizardKingArmor> WIZARD_KING_BOOTS = ITEMS.registerItem("wizard_king_boots",
            WizardKingArmor::new, () -> new Item.Properties().humanoidArmor(WIZARD_KING, ArmorType.BOOTS).rarity(Rarity.EPIC));
    public static final DeferredItem<WizardKingArmor> WIZARD_KING_ROBE = ITEMS.registerItem("wizard_king_robe",
            WizardKingArmor::new, () -> new Item.Properties().humanoidArmor(WIZARD_KING, ArmorType.CHESTPLATE).rarity(Rarity.EPIC));
    public static final DeferredItem<WizardKingArmor> WIZARD_KING_LEGGINGS = ITEMS.registerItem("wizard_king_leggings",
            WizardKingArmor::new, () -> new Item.Properties().humanoidArmor(WIZARD_KING, ArmorType.LEGGINGS).rarity(Rarity.EPIC));

    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    /** Time guardado numa Swallowtail. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_TIME = COMPONENTS.registerComponentType("stored_time",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** At\u00e9 quando (tick do mundo) a Espada de Luz empunhada existe. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> LIGHT_BLADE_UNTIL = COMPONENTS.registerComponentType("light_blade_until",
            b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
    /** Swallowtail: guarda Time; com 1500 ou mais guardado, paga a Ressurrei\u00e7\u00e3o do Tempo. */
    public static final DeferredItem<SwallowtailItem> SWALLOWTAIL = ITEMS.registerItem("swallowtail", SwallowtailItem::new,
            () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);
    /** Mana e Time do jogador: salvos, copiados ao morrer e enviados só para o próprio jogador. */
    public static final Supplier<AttachmentType<TimeData>> TIME_DATA = ATTACHMENTS.register("time_data",
            () -> AttachmentType.builder(() -> TimeData.EMPTY)
                    .serialize(TimeData.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, TimeData.STREAM_CODEC)
                    .build());
    /** Pontos marcados da Magia Espacial: salvos, copiados ao morrer e enviados só para o próprio jogador (o menu lê). */
    public static final Supplier<AttachmentType<SpatialMarkData>> SPATIAL_MARKS = ATTACHMENTS.register("spatial_marks",
            () -> AttachmentType.builder(() -> SpatialMarkData.EMPTY)
                    .serialize(SpatialMarkData.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, SpatialMarkData.STREAM_CODEC)
                    .build());
    /** Antimagia: o jogador já fez o contrato com o demônio do Grimório Negro (libera a Forma União). */
    public static final Supplier<AttachmentType<Boolean>> DEVIL_CONTRACT = ATTACHMENTS.register("devil_contract",
            () -> AttachmentType.builder(() -> Boolean.FALSE).serialize(Codec.BOOL.fieldOf("v")).copyOnDeath().build());
    /** O jogador j\u00e1 recebeu o grim\u00f3rio do altar (um s\u00f3, para sempre; continua depois de morrer). */
    public static final Supplier<AttachmentType<Boolean>> GRIMOIRE_RECEIVED = ATTACHMENTS.register("grimoire_received",
            () -> AttachmentType.builder(() -> Boolean.FALSE).serialize(Codec.BOOL.fieldOf("v")).copyOnDeath().build());
    /** Marca no mob: "fui eu que desliguei a IA dele" (só então ela é religada). */
    /** No sapo do Feiti\u00e7o do Sapo: quem ele era e quando volta. Salvo com o sapo (sobrevive a descarregar o chunk). */
    public static final Supplier<AttachmentType<FrogHex>> FROG_HEX = ATTACHMENTS.register("frog_hex",
            () -> AttachmentType.builder(() -> new FrogHex(new net.minecraft.nbt.CompoundTag(), 0L)).serialize(FrogHex.CODEC).build());
    /** Disfarce: o tipo do mob copiado (ex.: "minecraft:spider"); vazio = sem disfarce. */
    public static final Supplier<AttachmentType<String>> DISGUISE_TYPE = ATTACHMENTS.register("disguise_type",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING.fieldOf("v")).build());
    /** Golem de Mat\u00e9ria pequeno: de que bloco ele \u00e9 feito (vai para os jogadores, que pintam o golem com a textura dele). */
    public static final Supplier<AttachmentType<String>> MATTER_BLOCK = ATTACHMENTS.register("matter_block",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING.fieldOf("v"))
                    .sync(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8).build());
    public static final Supplier<AttachmentType<Boolean>> FROZE_AI = ATTACHMENTS.register("froze_ai",
            () -> AttachmentType.builder(() -> Boolean.FALSE).serialize(Codec.BOOL.fieldOf("v")).build());

    public ChronoBubble(IEventBus modBus, ModContainer container) {
        com.gabriel.chronobubble.dungeon.DungeonContent.register(modBus, NeoForge.EVENT_BUS);   // antes: põe blocos e itens nos registros abaixo
        com.gabriel.chronobubble.contract.ContractContent.register(NeoForge.EVENT_BUS);
        EFFECTS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        container.registerConfig(ModConfig.Type.SYNCED, Config.SERVER_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
        modBus.addListener(Payloads::register);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) -> {
            e.put(RUNIC_SENTINEL.get(), com.gabriel.chronobubble.dungeon.DungeonMobs.RunicSentinel.attributes().build());
            e.put(MANA_WRAITH.get(), com.gabriel.chronobubble.dungeon.DungeonMobs.ManaWraith.attributes().build());
            e.put(RENEGADE_MAGE.get(), com.gabriel.chronobubble.dungeon.DungeonMobs.RenegadeMage.attributes().build());
            e.put(WANDERING_BLADE.get(), com.gabriel.chronobubble.dungeon.DungeonMobs.WanderingBlade.attributes().build());
            e.put(RUNIC_KNIGHT.get(), com.gabriel.chronobubble.dungeon.DungeonMobs.RunicKnight.attributes().build());
            e.put(com.gabriel.chronobubble.dungeon.DungeonContent.VOID_KNIGHT.get(), com.gabriel.chronobubble.dungeon.VoidKnight.attributes().build());
            e.put(com.gabriel.chronobubble.dungeon.DungeonContent.ARCHIVIST.get(), com.gabriel.chronobubble.dungeon.Archivist.attributes().build());
            e.put(com.gabriel.chronobubble.contract.ContractContent.GRIMOIRE_DEMON.get(), com.gabriel.chronobubble.contract.GrimoireDemon.attributes().build());
        });
        ServerEvents.register(NeoForge.EVENT_BUS);
        GrimoireEvents.register(NeoForge.EVENT_BUS);
        TimeResurrection.register(NeoForge.EVENT_BUS);
        TimeArts.register(NeoForge.EVENT_BUS);
        TransmutationMagic.register(NeoForge.EVENT_BUS);
        LightMagic.register(NeoForge.EVENT_BUS);
        StarMagic.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) -> {
            SpatialCracks.forget(e.getEntity().getUUID());
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) {
                SpatialDominion.changedDimension(p);
                HeavenThird.sendTo(p);
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW, false, net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class,
                SpatialDominion::onIncoming);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) HeavenThird.sendTo(p);
        });
        AntimagicMagic.register(NeoForge.EVENT_BUS);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(TIME_GRIMOIRE.get());
                e.accept(LIGHTNING_GRIMOIRE.get());
                e.accept(TRANSMUTATION_GRIMOIRE.get());
                e.accept(LIGHT_GRIMOIRE.get());
                e.accept(STAR_GRIMOIRE.get());
                e.accept(SPATIAL_GRIMOIRE.get());
                e.accept(BLACK_GRIMOIRE.get());
                e.accept(SWALLOWTAIL.get());
                e.accept(GRIMOIRE_ALTAR_ITEM.get());
                for (var stone : com.gabriel.chronobubble.dungeon.DungeonContent.SEAL_STONES.values()) e.accept(stone.get());
                e.accept(com.gabriel.chronobubble.dungeon.DungeonContent.ARCANE_KEY.get());
                e.accept(com.gabriel.chronobubble.dungeon.DungeonContent.VOID_CRYSTAL.get());
                e.accept(com.gabriel.chronobubble.dungeon.DungeonContent.ILLEGIBLE_FRAGMENT.get());
                for (int i = 0; i < com.gabriel.chronobubble.dungeon.ArchivistRules.PAGES; i++) e.accept(com.gabriel.chronobubble.dungeon.GrimoirePageItem.of(i));
                e.accept(com.gabriel.chronobubble.dungeon.DungeonContent.MANA_POTION.get());
            }
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                e.accept(RUNIC_SENTINEL_EGG.get());
                e.accept(MANA_WRAITH_EGG.get());
                e.accept(RENEGADE_MAGE_EGG.get());
                e.accept(WANDERING_BLADE_EGG.get());
                e.accept(RUNIC_KNIGHT_EGG.get());
                e.accept(com.gabriel.chronobubble.dungeon.DungeonContent.VOID_KNIGHT_EGG.get());
                e.accept(com.gabriel.chronobubble.dungeon.DungeonContent.ARCHIVIST_EGG.get());
            }
            if (e.getTabKey() == CreativeModeTabs.COMBAT) {
                e.accept(DEMON_DWELLER_SWORD.get());
                e.accept(DEMON_DESTROYER_SWORD.get());
                e.accept(DEMON_SLAYER_SWORD.get());
                e.accept(DEMON_SLASHER_KATANA.get());
                e.accept(com.gabriel.chronobubble.dungeon.DungeonContent.VOID_KNIGHT_SWORD.get());
                e.accept(WIZARD_KING_STAR.get());
                e.accept(WIZARD_KING_ROBE.get());
                e.accept(WIZARD_KING_LEGGINGS.get());
                e.accept(WIZARD_KING_BOOTS.get());
            }
        });
    }
}
