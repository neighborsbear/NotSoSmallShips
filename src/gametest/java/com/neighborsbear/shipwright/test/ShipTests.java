package com.neighborsbear.shipwright.test;

import com.mojang.authlib.GameProfile;
import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.BerthBlockEntity;
import com.neighborsbear.shipwright.build.BuildSite;
import com.neighborsbear.shipwright.build.Need;
import com.neighborsbear.shipwright.deck.Paint;
import com.neighborsbear.shipwright.deck.DeckEvents;
import com.neighborsbear.shipwright.deck.DeckRide;
import com.neighborsbear.shipwright.deck.DeckBlock;
import com.neighborsbear.shipwright.deck.Deck;
import com.neighborsbear.shipwright.deck.Anchor;
import com.neighborsbear.shipwright.build.Stage;
import com.neighborsbear.shipwright.build.StagePlan;
import com.neighborsbear.shipwright.build.Woods;
import com.neighborsbear.shipwright.ice.IceBreaking;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.talhanation.smallships.api.ShipRegistry;
import com.talhanation.smallships.api.ShipType;
import com.talhanation.smallships.world.dockyard.DockyardRecipe;
import com.talhanation.smallships.world.dockyard.DockyardRecipeManager;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import com.talhanation.smallships.world.entity.ship.seat.ShipSeat;
import com.neighborsbear.shipwright.ship.Helm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(Shipwright.ID)
@PrefixGameTestTemplate(false)
public class ShipTests {
    /** 시험마다 멀리 떨어진 하늘에 물웅덩이를 만들어 서로 겹치지 않게 한다. */
    private static BlockPos pool(GameTestHelper helper, int slot, int half, int depth, BlockState top) {
        ServerLevel level = helper.getLevel();
        BlockPos center = new BlockPos(2000 + slot * 400, 100, 2000);
        for (int cx = (center.getX() - half) >> 4; cx <= (center.getX() + half) >> 4; cx++)
            for (int cz = (center.getZ() - half) >> 4; cz <= (center.getZ() + half) >> 4; cz++) level.setChunkForced(cx, cz, true);
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) for (int y = -depth; y <= 0; y++) {
            boolean wall = Math.abs(x) == half || Math.abs(z) == half || y == -depth;
            level.setBlock(center.offset(x, y, z), wall ? Blocks.STONE.defaultBlockState() : y == 0 ? top : Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return center;
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        // FakePlayer는 탈것에 탈 수 없어서, 패킷을 버리는 연결만 빌려 쓴다
        GameProfile profile = new GameProfile(UUID.randomUUID(), "builder");
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile, ClientInformation.createDefault());
        player.connection = new FakePlayer(helper.getLevel(), profile).connection;
        player.setPos(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        return player;
    }

    @GameTest(template = "empty")
    public static void planKeepsRecipeTotals(GameTestHelper helper) {
        for (ShipType type : ShipRegistry.getAll()) {
            Map<String, Integer> want = new HashMap<>(), got = new HashMap<>();
            for (DockyardRecipe.Ingredient in : DockyardRecipeManager.get(type).ingredients()) {
                String key = in.tag() != null && in.tag().equals(ItemTags.PLANKS) ? Need.PLANKS : in.tag() != null ? "#" + in.tag().location() : BuiltInRegistries.ITEM.getKey(in.item()).toString();
                want.merge(key, in.amount(), Integer::sum);
            }
            for (StagePlan.StageWork work : StagePlan.of(type).stages()) for (Need need : work.needs())
                got.merge(need.key().equals(Need.LOGS) ? Need.PLANKS : need.key(), need.count() * (need.key().equals(Need.LOGS) ? 4 : 1), Integer::sum);
            helper.assertTrue(want.equals(got), type.getId() + " wants " + want + " but plan asks " + got);
            helper.assertFalse(ShipRegistry.isBuildable(type), "dockyard still builds " + type.getId());
        }
        helper.succeed();
    }

    private static void buildWhole(GameTestHelper helper, int slot, String id, int half, int depth, Item wood) {
        BlockPos center = pool(helper, slot, half, depth, Blocks.WATER.defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos at = center.offset(-half, 1, 0);
        level.setBlock(at, Content.BERTH.get().defaultBlockState(), 3);
        BerthBlockEntity berth = (BerthBlockEntity) level.getBlockEntity(at);
        ServerPlayer player = player(helper, at);
        ResourceLocation ship = ResourceLocation.parse(id);
        berth.start(player, ship, wood);
        helper.assertFalse(berth.isBuilding(), "started without opening the berth");
        berth.openFor(player);
        if (Woods.vanillaType(wood) == null) {
            berth.start(player, ship, wood);
            helper.assertFalse(berth.isBuilding(), "started with a wood the player never found");
        }
        player.getInventory().add(new ItemStack(wood));
        berth.start(player, ship, wood);
        helper.assertTrue(berth.isBuilding(), id + ": no spot found");

        for (Stage stage : Stage.values()) {
            helper.assertTrue(berth.stageIndex() == stage.ordinal(), "expected " + stage + " but at " + berth.stageIndex());
            StagePlan.StageWork work = berth.plan().get(stage);
            helper.assertFalse(berth.accepts(new ItemStack(Blocks.DIRT)), "accepts dirt");
            int count = berth.layout().count(stage);
            for (int n = 0; n < work.needs().size(); n++) {
                int sum = 0;
                for (int site = 0; site < count; site++) sum += berth.siteNeed(site, n);
                helper.assertTrue(sum == work.needs().get(n).count(), "sites ask " + sum + " of " + work.needs().get(n).count());
            }
            // 짝수 단계는 자리마다 손으로, 홀수 단계는 건조대에 넣어서 짓는다
            int used = 0;
            for (Need need : work.needs()) {
                boolean byHand = stage.ordinal() % 2 == 0;
                for (int site = 0; site < count && berth.stageIndex() == stage.ordinal(); site++) {
                    for (int click = 0; click < 200; click++) {
                        ItemStack stack = new ItemStack(need.icon(wood), 64);
                        if (berth.stageIndex() != stage.ordinal() || !(byHand ? berth.accepts(site, stack) : berth.accepts(stack))) break;
                        if (byHand) berth.build(player, site, stack, click % 2 == 1);
                        else berth.deliver(player, stack);
                        used += 64 - stack.getCount();
                        // 한 자리를 짓는 중에 저장했다 불러온다
                        if (click == 0 && site == 0) berth.loadWithComponents(berth.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
                    }
                }
            }
            int want = work.needs().stream().mapToInt(Need::count).sum();
            helper.assertTrue(used == want, stage + " used " + used + " of " + want);
        }
        helper.assertTrue(berth.isFinished(), "not finished");
        berth.strike(player, new ItemStack(Content.MALLET.get()), InteractionHand.MAIN_HAND);
        helper.assertTrue(berth.isLaunching(), "not launching");
        helper.startSequence().thenWaitUntil(() -> helper.assertFalse(berth.isBuilding(), "still launching")).thenIdle(40).thenExecute(() -> {
            List<Ship> ships = level.getEntitiesOfClass(Ship.class, new AABB(center).inflate(half + 8), s -> true);
            helper.assertTrue(ships.size() == 1, "ships: " + ships.size());
            Ship built = ships.get(0);
            helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(built.getType()).equals(ship), "wrong ship");
            helper.assertTrue(Woods.of(built) == wood, "wrong wood " + Woods.of(built));
            checkDroppedItem(helper, built, wood);
            helper.assertTrue(player.getUUID().equals(built.getPersistentData().getUUID(BerthBlockEntity.BUILDER_TAG)), "no builder");
            helper.assertFalse(berth.isBuilding(), "berth not free again");
            helper.assertTrue(Math.abs(built.getY() - (center.getY() + 1)) < 1.2, "floats at " + built.getY());
            if (built instanceof GiantShip giant) checkGiant(helper, giant);
            Shipwright.LOGGER.info("[test] {} afloat at y={} parts={} seats={}", id, built.getY(), built.getParts().size(), built.getMaxPassengers());
            built.discard();
        }).thenSucceed();
    }

    /** 배에 직접 재료를 우클릭해서 짓는다. 자리가 생기고, 채우면 사라지는지 본다. */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "sites")
    public static void buildByClickingTheShip(GameTestHelper helper) {
        BlockPos center = pool(helper, 20, 20, 5, Blocks.WATER.defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos at = center.offset(-20, 1, 0);
        level.setBlock(at, Content.BERTH.get().defaultBlockState(), 3);
        BerthBlockEntity berth = (BerthBlockEntity) level.getBlockEntity(at);
        ServerPlayer player = player(helper, at);
        berth.openFor(player);
        berth.start(player, ResourceLocation.parse("smallships:cog"), Items.OAK_PLANKS);
        AABB area = new AABB(center).inflate(24);
        int sites = berth.layout().count(Stage.KEEL);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getEntitiesOfClass(BuildSite.class, area).size() == sites, "sites not ready"))
                .thenExecute(() -> {
                    BuildSite site = level.getEntitiesOfClass(BuildSite.class, area).get(0);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.DIRT));
                    site.interact(player, InteractionHand.MAIN_HAND);
                    helper.assertTrue(berth.stageProgress() == 0, "built with dirt");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG, 64));
                    for (int i = 0; i < 4 && site.isOpen(); i++) site.interact(player, InteractionHand.MAIN_HAND);
                    helper.assertTrue(berth.siteProgress(site.index()) >= 1, "four clicks do not fill a site");
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(level.getEntitiesOfClass(BuildSite.class, area).size() == sites - 1, "finished site stays"))
                .thenExecute(() -> berth.cancel(player))
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(level.getEntitiesOfClass(BuildSite.class, area).isEmpty(), "sites stay after cancel"))
                .thenSucceed();
    }

    private static Ship afloat(GameTestHelper helper, String type, BlockPos center) {
        Ship ship = ShipRegistry.get(ResourceLocation.parse(type)).summon(helper.getLevel(), center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5);
        helper.getLevel().addFreshEntity(ship);
        return ship;
    }

    private static void put(GameTestHelper helper, ServerPlayer player, Ship ship, ItemStack stack, double v, double h) {
        int before = Deck.of(ship).pieces().size();
        DeckEvents.place(player, ship, stack, Deck.toWorld(ship, v, Deck.deckAt(ship, v, h), h));
        helper.assertTrue(Deck.of(ship).pieces().size() == before + 1, "could not place " + stack + " on the deck, deck " + Deck.deckAt(ship, v, h) + " free " + Deck.of(ship).isFree(ship, v, Deck.deckAt(ship, v, h), h) + " count " + before + "/" + Deck.limit(ship));
    }

    /** 갑판에 놓은 상자, 화로, 양조기가 배와 함께 움직이고 저장되고, 배가 부서지면 내용물을 돌려준다 */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "deck")
    public static void deckBlocks(GameTestHelper helper) {
        BlockPos center = pool(helper, 24, 24, 5, Blocks.WATER.defaultBlockState());
        ServerLevel level = helper.getLevel();
        Ship ship = afloat(helper, "shipwright:ship_of_the_line", center);
        ship.setYRot(37);
        ServerPlayer player = player(helper, center);
        Vec3 world = Deck.toWorld(ship, 5, 2, -1.5);
        Vec3 back = Deck.toLocal(ship, world);
        helper.assertTrue(Math.abs(back.x - 5) < 0.01 && Math.abs(back.z + 1.5) < 0.01, "ship coordinates do not round trip");
        ItemStack box = new ItemStack(Items.BLUE_SHULKER_BOX);
        box.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(Items.MAP, 5))));
        put(helper, player, ship, new ItemStack(Items.CHEST), 5, -2);
        put(helper, player, ship, new ItemStack(Items.FURNACE), 4, -2);
        put(helper, player, ship, new ItemStack(Items.BREWING_STAND), 3, -2);
        put(helper, player, ship, box, 5, 2);
        put(helper, player, ship, new ItemStack(Items.CRAFTING_TABLE), 4, 2);
        int count = Deck.of(ship).pieces().size();
        DeckEvents.place(player, ship, new ItemStack(Items.BARREL), Deck.toWorld(ship, 5, 4, -2));
        // 계단 구멍 위에는 못 놓는다
        DeckEvents.place(player, ship, new ItemStack(Items.BARREL), Deck.toWorld(ship, 5, 4, 0));
        DeckEvents.place(player, ship, new ItemStack(Items.BARREL), Deck.toWorld(ship, 0.5, 4, 0));
        DeckEvents.place(player, ship, new ItemStack(Items.BARREL), Deck.toWorld(ship, 5, 4, 9));
        helper.assertTrue(Deck.of(ship).pieces().size() == count, "placed into a block, a mast or the sea");
        helper.assertFalse(DeckEvents.place(player, ship, new ItemStack(Items.TNT), Deck.toWorld(ship, 6, 1, 0)), "TNT is not deck cargo");
        var pieces = Deck.of(ship).pieces();
        pieces.get(0).slots().setItem(0, new ItemStack(Items.DIAMOND, 7));
        pieces.get(1).slots().setItem(0, new ItemStack(Items.RAW_IRON, 2));
        pieces.get(1).slots().setItem(1, new ItemStack(Items.COAL));
        pieces.get(2).slots().setItem(0, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER));
        pieces.get(2).slots().setItem(3, new ItemStack(Items.NETHER_WART));
        pieces.get(2).slots().setItem(4, new ItemStack(Items.BLAZE_POWDER));
        helper.assertTrue(pieces.get(3).slots().getItem(0).getCount() == 5, "shulker contents lost");
        // 청크가 늦게 돌기 시작할 수 있어 배가 실제로 지낸 시간을 센다
        // 선실 바닥에도 놓인다
        DeckEvents.place(player, ship, new ItemStack(Items.BARREL), Deck.toWorld(ship, -5, 1, 2));
        helper.assertTrue(Deck.of(ship).pieces().size() == count + 1, "could not furnish the hold");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ship.tickCount > 430, "still smelting")).thenExecute(() -> {
            helper.assertTrue(pieces.get(1).slots().getItem(2).is(Items.IRON_INGOT) && pieces.get(1).slots().getItem(2).getCount() == 2, "furnace made " + pieces.get(1).slots().getItem(2));
            var potion = pieces.get(2).slots().getItem(0).get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            helper.assertTrue(potion != null && potion.is(net.minecraft.world.item.alchemy.Potions.AWKWARD), "not brewed");
            // 배가 움직이면 따라간다
            ship.setPos(ship.getX() + 3, ship.getY(), ship.getZ());
        }).thenIdle(3).thenExecute(() -> {
            var at = pieces.get(0).entity();
            helper.assertTrue(at != null && at.position().distanceTo(Deck.toWorld(ship, 5, at.getY() - ship.getY(), -2)) < 0.3, "chest left behind");
            player.setPos(at.position());
            at.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu, "chest did not open");
            pieces.get(4).entity().interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu m && m.stillValid(player), "crafting table did not open");
            player.setPos(player.position().add(30, 0, 0));
        }).thenIdle(3).thenExecute(() -> {
            helper.assertTrue(player.containerMenu == player.inventoryMenu, "menu stays open from afar");
            // 저장했다 불러온다
            Ship copy = afloat(helper, "shipwright:ship_of_the_line", center);
            CompoundTag saved = ship.saveWithoutId(new CompoundTag());
            copy.load(saved);
            var loaded = Deck.of(copy).pieces();
            helper.assertTrue(loaded.size() == 6 && loaded.get(0).slots().getItem(0).getCount() == 7 && loaded.get(3).slots().getItem(0).is(Items.MAP), "deck not saved");
            copy.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
            ship.discard();
        }).thenIdle(3).thenExecute(() -> {
            AABB area = new AABB(center).inflate(30);
            var items = level.getEntitiesOfClass(ItemEntity.class, area);
            helper.assertTrue(items.stream().anyMatch(i -> i.getItem().is(Items.DIAMOND) && i.getItem().getCount() > 0), "contents lost with the ship");
            helper.assertTrue(items.stream().anyMatch(i -> i.getItem().is(Items.BLUE_SHULKER_BOX) && i.getItem().has(net.minecraft.core.component.DataComponents.CONTAINER)), "shulker box lost");
            helper.assertTrue(level.getEntitiesOfClass(DeckBlock.class, area).isEmpty(), "deck blocks outlive the ship");
        }).thenSucceed();
    }

    /** 닻을 내리면 밀어도 그 자리에 있고, 올리면 다시 움직인다. 끈으로 다른 배를 묶는다. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "anchor")
    public static void anchorAndTow(GameTestHelper helper) {
        BlockPos center = pool(helper, 20, 20, 5, Blocks.WATER.defaultBlockState());
        ServerLevel level = helper.getLevel();
        Ship ship = afloat(helper, "smallships:cog", center);
        ServerPlayer player = player(helper, center);
        put(helper, player, ship, new ItemStack(Content.ANCHOR.get()), 1.5, 0);
        Paint.set(ship, net.minecraft.world.item.DyeColor.RED);
        Ship boat = afloat(helper, "shipwright:rowboat", center.offset(0, 0, 7));
        double[] x = new double[2];
        helper.startSequence().thenIdle(40).thenExecute(() -> {
            var windlass = Deck.of(ship).pieces().get(0).entity();
            player.setPos(windlass.position());
            windlass.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(Anchor.isDown(ship), "anchor not down");
            helper.assertTrue(Anchor.depth(ship) > 2 && Anchor.depth(ship) < 7, "chain of " + Anchor.depth(ship));
            x[0] = ship.getX();
            ship.setSpeed(0.3F);
        }).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(Math.abs(ship.getX() - x[0]) < 0.1, "drifts at anchor");
            var windlass = Deck.of(ship).pieces().get(0).entity();
            boat.setLeashedTo(player, true);
            windlass.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(boat.getLeashHolder() == windlass, "boat not tied");
            helper.assertTrue(Anchor.isDown(ship), "tying weighed the anchor");
            windlass.interact(player, InteractionHand.MAIN_HAND);
            helper.assertFalse(Anchor.isDown(ship), "anchor not up");
            boat.discard();
            ship.discard();
        }).thenSucceed();
    }

    /** 움직이고 도는 배의 갑판에 선 동물과 물건이 제자리를 지키고, 사람은 날고 있는 것으로 세지 않는다 */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ride")
    public static void deckCarries(GameTestHelper helper) {
        BlockPos center = pool(helper, 28, 40, 5, Blocks.WATER.defaultBlockState());
        ServerLevel level = helper.getLevel();
        Ship ship = afloat(helper, "shipwright:ship_of_the_line", center);
        ServerPlayer player = player(helper, center);
        var pig = net.minecraft.world.entity.EntityType.PIG.create(level);
        pig.setNoAi(false);
        pig.goalSelector.removeAllGoals(goal -> true);
        pig.addTag("smallships_stay_on_deck");
        Vec3[] before = new Vec3[3];
        double[] deck = new double[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ship.tickCount > 40, "ship not ticking")).thenExecute(() -> {
            deck[0] = Deck.deckAt(ship, 4, 1);
            pig.setPos(Deck.toWorld(ship, 4, deck[0] + 0.01, 1));
            level.addFreshEntity(pig);
            ItemEntity item = new ItemEntity(level, 0, 0, 0, new ItemStack(Items.DIAMOND), 0, 0, 0);
            item.setPos(Deck.toWorld(ship, 4, deck[0] + 0.01, -1));
            level.addFreshEntity(item);
            player.setPos(Deck.toWorld(ship, 3, deck[0] + 0.01, 0));
            helper.assertTrue(DeckRide.under(player) == ship, "deck is not ground");
        }).thenIdle(10).thenExecute(() -> {
            before[0] = Deck.toLocal(ship, pig.position());
            before[1] = ship.position();
        }).thenExecuteFor(40, () -> {
            ship.setSpeed(0.25F);
            ship.setYRot(ship.getYRot() + 1);
        }).thenExecute(() -> {
            Vec3 now = Deck.toLocal(ship, pig.position());
            helper.assertTrue(ship.position().distanceTo(before[1]) > 4, "ship moved only " + ship.position().distanceTo(before[1]));
            helper.assertTrue(now.distanceTo(before[0]) < 0.6, "pig slid from " + before[0] + " to " + now);
            var items = level.getEntitiesOfClass(ItemEntity.class, ship.getBoundingBox().inflate(20), i -> i.getItem().is(Items.DIAMOND));
            helper.assertTrue(items.size() == 1 && Deck.toLocal(ship, items.get(0).position()).distanceTo(new Vec3(4, deck[0], -1)) < 0.6, "item slid off");
            pig.discard();
            ship.discard();
        }).thenSucceed();
    }

    /** 거대한 배의 선실, 계단, 선장실 문, 줄사다리를 배가 어느 쪽을 보고 있든 실제로 지나갈 수 있는지 걸어 본다 */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "inside")
    public static void walkInside(GameTestHelper helper) {
        BlockPos center = pool(helper, 29, 40, 5, Blocks.WATER.defaultBlockState());
        ServerLevel level = helper.getLevel();
        for (String type : new String[]{"shipwright:ship_of_the_line", "shipwright:treasure_ship"}) {
            GiantShip ship = (GiantShip) afloat(helper, type, center);
            var d = ship.design();
            float stern = -d.length / 2 + d.sternLength, fore = d.length / 2 - d.foreLength, side = (d.stairsFrom() + d.stairsTo()) / 2;
            for (float yaw : new float[]{0, 23, 45, 118, 270}) {
                ship.setYRot(yaw);
                var walker = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
                walker.setNoAi(true);
                float hatch = d.hatches[0];
                // 아래 선실에서 계단으로 갑판에 올라, 이물 갑판을 거쳐 고물 갑판까지
                walker.setPos(Deck.toWorld(ship, hatch - 5, d.floor + 0.01, 0));
                walk(helper, ship, walker, yaw, new double[][]{{hatch + 0.8, d.deck, 0}, {hatch + 0.8, d.deck, side}, {fore + 1.5, d.foreDeck, side}, {hatch + 0.8, d.deck, side}, {stern + 4, d.deck, side}, {stern - 1.5, d.sternDeck, side}});
                // 갑판에서 선장실 문으로
                walker.setPos(Deck.toWorld(ship, stern + 3, d.deck + 0.01, 0));
                walk(helper, ship, walker, yaw, new double[][]{{stern - 1.2, d.deck, 0}});
                // 선실 벽은 막혀 있다
                walker.setPos(Deck.toWorld(ship, d.gateV - 3, d.floor + 0.01, 1.5));
                for (int n = 0; n < 200; n++) walker.move(net.minecraft.world.entity.MoverType.SELF, Deck.toWorld(ship, 0.01 * (n % 3), -0.1, 0.2).subtract(ship.position()));
                Vec3 at = Deck.toLocal(ship, walker.position());
                helper.assertTrue(Math.abs(at.z) < d.beam / 2 && Math.abs(at.y - d.floor) < 0.02, type + " yaw " + yaw + " went through the wall to " + at);
                // 물에서 줄사다리를 타고 뱃전 문으로
                walker.setPos(Deck.toWorld(ship, d.gateV, -0.5, d.ladderSide() + 0.8));
                helper.assertTrue(level.noCollision(walker), type + " ladder is blocked at yaw " + yaw + " " + walker.getBoundingBox() + " ship " + ship.position() + " hull " + com.neighborsbear.shipwright.ship.Hulls.shapes(level, walker, walker.getBoundingBox()) + " blocks " + level.noBlockCollision(walker, walker.getBoundingBox()) + " others " + level.getEntities(walker, walker.getBoundingBox()));
                helper.assertTrue(walker.onClimbable(), type + " no ladder at yaw " + yaw);
                for (int n = 0; n < 60 && Deck.toLocal(ship, walker.position()).y < d.deck; n++) walker.move(net.minecraft.world.entity.MoverType.SELF, Deck.toWorld(ship, 0, walker.onClimbable() ? 0.12 : 0, -0.1).subtract(ship.position()));
                walk(helper, ship, walker, yaw, new double[][]{{d.gateV, d.deck, d.beam / 2 - 2}});
                walker.discard();
            }
            helper.assertTrue(Float.isNaN(d.grid.floorBelow(d.hatches[0] - 1, d.deck, 0)) && d.grid.floorBelow(stern + 4, d.floor + 0.1, 1.5) == d.floor, type + " floors");
            ship.discard();
        }
        helper.succeed();
    }

    private static void walk(GameTestHelper helper, Ship ship, net.minecraft.world.entity.LivingEntity walker, float yaw, double[][] path) {
        for (double[] to : path) {
            Vec3 at = Deck.toLocal(ship, walker.position());
            for (int n = 0; n < 400 && (Math.hypot(at.x - to[0], at.z - to[2]) > 0.25 || Math.abs(at.y - to[1]) > 0.02); n++) {
                double dv = to[0] - at.x, dh = to[2] - at.z, far = Math.max(0.2, Math.hypot(dv, dh));
                walker.move(net.minecraft.world.entity.MoverType.SELF, Deck.toWorld(ship, dv / far * 0.2, -0.1, dh / far * 0.2).subtract(ship.position()));
                at = Deck.toLocal(ship, walker.position());
            }
            helper.assertTrue(Math.hypot(at.x - to[0], at.z - to[2]) <= 0.25 && Math.abs(at.y - to[1]) <= 0.02, ship.getType() + " yaw " + yaw + " stuck at " + at + " on the way to " + java.util.Arrays.toString(to));
        }
    }

    /** 타륜을 눌러야 키를 잡고, 다른 곳을 누르면 자리에 앉고, 선실에서는 앉지 않는다 */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "helm")
    public static void steerByWheel(GameTestHelper helper) {
        BlockPos center = pool(helper, 30, 24, 5, Blocks.WATER.defaultBlockState());
        GiantShip ship = (GiantShip) afloat(helper, "shipwright:ship_of_the_line", center);
        var d = ship.design();
        ServerPlayer player = player(helper, center);
        Vec3 wheel = Deck.toWorld(ship, Helm.seat(ship).v() + Helm.AHEAD, d.sternDeck + 1, 0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ship.tickCount > 5, "ship not ticking")).thenExecute(() -> {
            player.setPos(Deck.toWorld(ship, 0, d.floor + 0.01, 1.5));
            // 앉지 않으면 Small Ships가 짐칸을 연다. 시험용 사람은 화면을 열 수 없어서 앉을 수 있는지만 묻는다.
            ship.touch(Deck.toWorld(ship, 0, d.floor + 1, 4));
            helper.assertTrue(!ship.canAddPassenger(player), "sat down from inside the hold");
        }).thenIdle(2).thenExecute(() -> {
            player.setPos(Deck.toWorld(ship, 0, 0, 7));
            touch(player, ship, Deck.toWorld(ship, 0, 1, 4.5));
            helper.assertTrue(player.getVehicle() == ship && !Helm.isSteering(player), "outside click should take a seat, not the helm");
            player.stopRiding();
        }).thenIdle(2).thenExecute(() -> {
            player.setPos(Deck.toWorld(ship, Helm.seat(ship).v() - 0.5, d.sternDeck + 0.01, 0));
            touch(player, ship, wheel);
            helper.assertTrue(Helm.isSteering(player), "wheel does not take the helm");
            ship.positionRider(player);
            double feet = player.getY() - ship.getY();
            helper.assertTrue(Math.abs(feet - d.sternDeck) < 0.05, "helmsman stands at " + feet);
            player.stopRiding();
            ship.discard();
        }).thenSucceed();
    }

    private static void touch(ServerPlayer player, Ship ship, Vec3 at) {
        ShipPartEntity part = ship.level().getEntitiesOfClass(ShipPartEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(2), one -> one.getParent() == ship && !one.isMast()).get(0);
        if (net.neoforged.neoforge.common.CommonHooks.onInteractEntityAt(player, part, at.subtract(part.position()), InteractionHand.MAIN_HAND) == null
                && !part.interactAt(player, at.subtract(part.position()), InteractionHand.MAIN_HAND).consumesAction()) part.interact(player, InteractionHand.MAIN_HAND);
    }

    /** 물가에 남겨진 건조대는 사람이 다가오면 짓다 만 배가 되고, 이어서 지을 수 있다 */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "found")
    public static void foundShip(GameTestHelper helper) {
        BlockPos center = pool(helper, 20, 20, 5, Blocks.WATER.defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos at = center.offset(-20, 1, 0);
        level.setBlock(at, Content.BERTH.get().defaultBlockState(), 3);
        BerthBlockEntity berth = (BerthBlockEntity) level.getBlockEntity(at);
        berth.markFound();
        berth.loadWithComponents(berth.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        ServerPlayer near = player(helper, at);
        level.addNewPlayer(near);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(berth.isBuilding(), "nothing found"))
                .thenExecute(() -> {
                    helper.assertFalse(berth.isFinished(), "found ship is finished");
                    helper.assertTrue(berth.stageProgress() < 1, "nothing left to build");
                    level.removeBlock(at, false);
                    level.removePlayerImmediately(near, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                }).thenSucceed();
    }

    /** 부서져 아이템이 된 배를 다시 놓아도 나무가 그대로인지 */
    private static void checkDroppedItem(GameTestHelper helper, Ship ship, Item wood) {
        ItemEntity drop = ship.spawnAtLocation(new ItemStack(ship.getDropItem()), 0);
        Ship again = (Ship) ship.getType().create(helper.getLevel());
        EntityType.updateCustomEntityTag(helper.getLevel(), null, again, drop.getItem().getOrDefault(DataComponents.ENTITY_DATA, CustomData.EMPTY));
        again.setVariant(ship.getVariant());
        helper.assertTrue(Woods.of(again) == wood, "item forgot the wood: " + Woods.of(again));
        drop.discard();
    }

    @GameTest(template = "empty")
    public static void findsModWoods(GameTestHelper helper) {
        int mods = 0;
        for (Item planks : Woods.all()) {
            Item log = Woods.logOf(planks), stripped = Woods.strippedOf(planks);
            Shipwright.LOGGER.info("[test] wood {} log={} stripped={}", Woods.id(planks), Woods.id(log), Woods.id(stripped));
            if (Woods.vanillaType(planks) == null) mods++;
        }
        helper.assertTrue(mods > 5, "mod woods: " + mods);
        helper.succeed();
    }

    private static void checkGiant(GameTestHelper helper, GiantShip ship) {
        ServerLevel level = helper.getLevel();
        List<ShipPartEntity> parts = level.getEntitiesOfClass(ShipPartEntity.class, ship.getBoundingBox().inflate(40), p -> p.getParent() == ship);
        helper.assertTrue(parts.size() >= ship.getParts().size(), "parts " + parts.size());
        HashSet<Integer> ids = new HashSet<>();
        for (ShipSeat seat : ship.getSeats()) helper.assertTrue(ids.add(seat.id()), "duplicate seat " + seat.id());
        // 좌석 수만큼 태워 본다
        int seats = ship.getMaxPassengers(), mounted = 0;
        for (int i = 0; i < seats; i++) {
            var villager = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
            villager.setPos(ship.position());
            level.addFreshEntity(villager);
            if (villager.startRiding(ship)) mounted++;
        }
        StringBuilder free = new StringBuilder();
        for (ShipSeat seat : ship.getSeats()) if (ship.isSeatFree(seat.id())) free.append(seat.type()).append(' ');
        helper.assertTrue(mounted >= seats - 1, "only " + mounted + " of " + seats + " could board, passengers " + ship.getPassengers().size() + ", free: " + free);
        ship.setItem(ship.getContainerSize() - 1, new ItemStack(Blocks.STONE, 5));
        CompoundTag tag = new CompoundTag();
        ship.saveWithoutId(tag);
        GiantShip copy = (GiantShip) ship.getType().create(level);
        copy.load(tag);
        helper.assertTrue(copy.getItem(ship.getContainerSize() - 1).getCount() == 5, "last slot lost on reload");
        for (int slot = 0; slot < ship.getTotalCannonSlots(); slot++) ship.setCannonInSlot(slot, true);
        helper.assertTrue(ship.getCannonCount() == ship.getTotalCannonSlots(), "guns " + ship.getCannonCount());
        List.copyOf(ship.getPassengers()).forEach(p -> p.discard());
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "cog")
    public static void buildCog(GameTestHelper helper) {
        buildWhole(helper, 1, "smallships:cog", 20, 5, BuiltInRegistries.ITEM.get(ResourceLocation.parse("biomesoplenty:jacaranda_planks")));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "line")
    public static void buildShipOfTheLine(GameTestHelper helper) {
        buildWhole(helper, 2, "shipwright:ship_of_the_line", 36, 7, Items.SPRUCE_PLANKS);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "treasure")
    public static void buildTreasureShip(GameTestHelper helper) {
        buildWhole(helper, 3, "shipwright:treasure_ship", 48, 8, BuiltInRegistries.ITEM.get(ResourceLocation.parse("biomesoplenty:magic_planks")));
    }

    private static void ice(GameTestHelper helper, int slot, int tier, BlockState ice, boolean protect, boolean shouldBreak) {
        BlockPos center = pool(helper, slot, 16, 6, ice);
        ServerLevel level = helper.getLevel();
        // 배가 놓일 자리만 비운다
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.setBlock(center.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
        Ship ship = ShipRegistry.get(ResourceLocation.parse("smallships:cog")).summon(level, center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5);
        level.addFreshEntity(ship);
        IceBreaking.install(ship, tier);
        ServerPlayer player = player(helper, center.above(3));
        Consumer<BlockEvent.BreakEvent> guard = event -> {
            if (protect && event.getPos().closerThan(center, 40)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(guard);
        BlockPos probe = center.offset(0, 0, 7);
        // 청크가 늦게 켜질 수 있으므로 배가 실제로 움직이기 시작한 뒤부터 센다
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(ship.tickCount > 5, "ship is not ticking"))
                .thenExecute(() -> helper.assertTrue(player.startRiding(ship, true), "cannot board"))
                .thenIdle(5)
                .thenExecute(() -> ship.setPos(center.getX() + 0.5, ship.getY(), center.getZ() + 6.5))
                .thenIdle(20)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(guard);
                    BlockState now = level.getBlockState(probe);
                    String state = "ice is " + now + " helmsman=" + ship.getHelmsman() + " passengers=" + ship.getPassengers() + " tier=" + IceBreaking.tierOf(ship)
                            + " at " + ship.position().subtract(center.getX(), center.getY(), center.getZ()) + " ticks=" + ship.tickCount;
                    boolean blocked = Boolean.FALSE.equals(IceBreaking.canPass(ship, ice));
                    ship.discard();
                    helper.assertTrue(now.is(ice.getBlock()) != shouldBreak, state);
                    if (protect) helper.assertTrue(blocked, "ship is not stopped by protected ice: " + state);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "ice1")
    public static void bowBreaksIce(GameTestHelper helper) {
        ice(helper, 10, 1, Blocks.ICE.defaultBlockState(), false, true);
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "ice2")
    public static void bowStopsAtPackedIce(GameTestHelper helper) {
        ice(helper, 11, 1, Blocks.PACKED_ICE.defaultBlockState(), false, false);
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "ice3")
    public static void reinforcedBowBreaksBlueIce(GameTestHelper helper) {
        ice(helper, 12, 2, Blocks.BLUE_ICE.defaultBlockState(), false, true);
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "ice4")
    public static void protectedIceStays(GameTestHelper helper) {
        ice(helper, 13, 2, Blocks.ICE.defaultBlockState(), true, false);
    }
}
