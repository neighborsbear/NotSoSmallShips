package com.neighborsbear.shipwright;

import com.neighborsbear.shipwright.build.BerthBlock;
import com.neighborsbear.shipwright.build.BerthBlockEntity;
import com.neighborsbear.shipwright.build.BuildSite;
import com.neighborsbear.shipwright.deck.Deck;
import com.neighborsbear.shipwright.deck.DeckBlock;
import com.neighborsbear.shipwright.found.FoundShipFeature;
import com.neighborsbear.shipwright.ice.IcebreakerBowItem;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.neighborsbear.shipwright.ship.Rowboat;
import com.talhanation.smallships.api.ShipItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class Content {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Shipwright.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Shipwright.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Shipwright.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Shipwright.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Shipwright.ID);

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Shipwright.ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Shipwright.ID);

    public static final DeferredBlock<BerthBlock> BERTH = BLOCKS.registerBlock("berth", BerthBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> BERTH_ITEM = ITEMS.registerSimpleBlockItem(BERTH);
    public static final DeferredItem<Item> MALLET = ITEMS.registerSimpleItem("mallet", new Item.Properties().durability(1024));
    public static final DeferredItem<IcebreakerBowItem> ICEBREAKER_BOW = ITEMS.registerItem("icebreaker_bow",
            p -> new IcebreakerBowItem(p, 1), new Item.Properties().stacksTo(1));
    public static final DeferredItem<IcebreakerBowItem> REINFORCED_ICEBREAKER_BOW = ITEMS.registerItem("reinforced_icebreaker_bow",
            p -> new IcebreakerBowItem(p, 2), new Item.Properties().stacksTo(1));

    /** 양묘기는 갑판 위에서만 보인다. 세상에 놓을 수 있는 아이템은 없고, 닻을 갑판에 놓으면 이 모습이 된다. */
    public static final DeferredBlock<Block> WINDLASS = BLOCKS.registerSimpleBlock("windlass",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion().noLootTable());
    public static final DeferredItem<Item> ANCHOR = ITEMS.registerSimpleItem("anchor", new Item.Properties().stacksTo(16));

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Deck>> DECK = ATTACHMENTS.register("deck", () -> AttachmentType.serializable(Deck::new).build());
    public static final DeferredHolder<Feature<?>, FoundShipFeature> FOUND_SHIP = FEATURES.register("found_ship", FoundShipFeature::new);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BerthBlockEntity>> BERTH_ENTITY = BLOCK_ENTITIES.register("berth",
            () -> BlockEntityType.Builder.of(BerthBlockEntity::new, BERTH.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<GiantShip.ShipOfTheLine>> SHIP_OF_THE_LINE = ENTITIES.register(GiantShip.ShipOfTheLine.ID,
            () -> EntityType.Builder.<GiantShip.ShipOfTheLine>of(GiantShip.ShipOfTheLine::new, MobCategory.MISC)
                    .sized(3.5F, 1.25F).clientTrackingRange(24).updateInterval(10).build(GiantShip.ShipOfTheLine.ID));
    public static final DeferredHolder<EntityType<?>, EntityType<GiantShip.TreasureShip>> TREASURE_SHIP = ENTITIES.register(GiantShip.TreasureShip.ID,
            () -> EntityType.Builder.<GiantShip.TreasureShip>of(GiantShip.TreasureShip::new, MobCategory.MISC)
                    .sized(3.5F, 1.25F).clientTrackingRange(24).updateInterval(10).build(GiantShip.TreasureShip.ID));

    public static final DeferredHolder<EntityType<?>, EntityType<Rowboat>> ROWBOAT = ENTITIES.register(Rowboat.ID,
            () -> EntityType.Builder.<Rowboat>of(Rowboat::new, MobCategory.MISC).sized(1.6F, 0.3F).clientTrackingRange(16).updateInterval(3).build(Rowboat.ID));
    public static final DeferredHolder<EntityType<?>, EntityType<DeckBlock>> DECK_BLOCK = ENTITIES.register("deck_block",
            () -> EntityType.Builder.<DeckBlock>of(DeckBlock::new, MobCategory.MISC).sized(1, 1).noSave().noSummon().fireImmune()
                    .clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).build("deck_block"));

    public static final DeferredHolder<EntityType<?>, EntityType<BuildSite>> BUILD_SITE = ENTITIES.register("build_site",
            () -> EntityType.Builder.<BuildSite>of(BuildSite::new, MobCategory.MISC).sized(1, 1).noSave().noSummon().fireImmune()
                    .clientTrackingRange(8).updateInterval(Integer.MAX_VALUE).build("build_site"));

    static {
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.shipwright"))
                .icon(() -> MALLET.get().getDefaultInstance()).displayItems((params, out) -> {
                    out.accept(BERTH_ITEM);
                    out.accept(MALLET);
                    out.accept(ICEBREAKER_BOW);
                    out.accept(REINFORCED_ICEBREAKER_BOW);
                    out.accept(ANCHOR);
                    for (Item item : ShipItems.getAll()) {
                        if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(Shipwright.ID)) out.accept(item);
                    }
                }).build());
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        ATTACHMENTS.register(bus);
        FEATURES.register(bus);
    }

    private Content() {
    }
}
