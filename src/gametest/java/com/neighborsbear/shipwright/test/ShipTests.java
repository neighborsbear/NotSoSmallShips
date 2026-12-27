package com.neighborsbear.shipwright.test;

import com.mojang.authlib.GameProfile;
import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.BerthBlockEntity;
import com.neighborsbear.shipwright.build.BuildSite;
import com.neighborsbear.shipwright.build.Need;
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
        helper.runAfterDelay(BerthBlockEntity.LAUNCH_TICKS + 60, () -> {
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
            helper.succeed();
        });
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
