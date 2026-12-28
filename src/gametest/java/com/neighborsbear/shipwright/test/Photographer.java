package com.neighborsbear.shipwright.test;

import com.mojang.authlib.GameProfile;
import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.BerthBlockEntity;
import com.neighborsbear.shipwright.build.BuildSite;
import com.neighborsbear.shipwright.build.Need;
import com.neighborsbear.shipwright.build.Stage;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** -Dshipwright.photos=true 로 켜면 바다 월드를 만들어 단계마다 사진을 찍고 끝낸다. */
@EventBusSubscriber(modid = Shipwright.ID, value = Dist.CLIENT)
public final class Photographer {
    private record Step(int ticks, Runnable run) {}

    private static final boolean ON = Boolean.getBoolean("shipwright.photos");
    /** 사진에 쓸 나무. 여러 나무를 한 번에 보도록 배마다 다르게 고른다. */
    private static Item wood(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static final int SEA = -12;
    private static final List<Step> STEPS = new ArrayList<>();
    private static boolean created, planned;
    private static int wait, next;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON) return;
        if (!created) {
            if (mc.screen instanceof TitleScreen) {
                created = true;
                createWorld(mc);
            }
            return;
        }
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        if (!planned) {
            planned = true;
            plan();
            wait = 40;
        }
        if (--wait > 0) return;
        if (next >= STEPS.size()) {
            mc.stop();
            return;
        }
        Step step = STEPS.get(next++);
        step.run.run();
        wait = step.ticks;
    }

    private static void createWorld(Minecraft mc) {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        LevelSettings settings = new LevelSettings("photos", GameType.SPECTATOR, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("photos-" + System.currentTimeMillis(), settings, new WorldOptions(1, false, false), access -> {
            var flat = new FlatLevelGeneratorSettings(Optional.empty(), access.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.OCEAN), List.of());
            flat.getLayersInfo().add(new FlatLayerInfo(38, Blocks.STONE));
            flat.getLayersInfo().add(new FlatLayerInfo(2, Blocks.SAND));
            flat.getLayersInfo().add(new FlatLayerInfo(13, Blocks.WATER));
            flat.updateLayers();
            return access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions()
                    .replaceOverworldGenerator(access, new FlatLevelSource(flat));
        }, mc.screen);
    }

    private static void server(java.util.function.Consumer<ServerLevel> job) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> job.accept(server.overworld()));
    }

    /** 배 가운데를 바라보는 자리로 옮긴다 */
    private static void look(double x, double y, double z, double tx, double ty, double tz) {
        server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().get(0);
            Vec3 d = new Vec3(tx - x, ty - y, tz - z);
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(level, x, y, z, yaw, pitch);
        });
    }

    private static void shoot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), text -> {});
    }

    private static void add(int wait, Runnable run) {
        STEPS.add(new Step(wait, run));
    }

    private static void plan() {
        add(20, () -> {
            Minecraft.getInstance().options.hideGui = true;
            server(level -> level.setDayTime(3500));
        });
        // -Dshipwright.photos.only=extras 면 새 기능만 찍는다
        if ("bows".equals(System.getProperty("shipwright.photos.only"))) {
            ride();
            bows();
            return;
        }
        if ("logo".equals(System.getProperty("shipwright.photos.only"))) {
            logo();
            return;
        }
        if (System.getProperty("shipwright.photos.only", "").matches("inside|helms")) {
            if ("inside".equals(System.getProperty("shipwright.photos.only"))) inside();
            helms();
            return;
        }
        if ("extras".equals(System.getProperty("shipwright.photos.only"))) {
            extras();
            return;
        }
        String[] ships = {"smallships:cog", "shipwright:ship_of_the_line", "shipwright:treasure_ship"};
        String[] woods = {"biomesoplenty:jacaranda_planks", "biomesoplenty:redwood_planks", "biomesoplenty:magic_planks"};
        double[] size = {9, 26, 40};
        for (int s = 0; s < ships.length; s++) {
            BlockPos at = new BlockPos(s * 160, SEA + 1, 0);
            double r = size[s];
            int index0 = s;
            String id = ships[s], name = id.substring(id.indexOf(':') + 1);
            BlockPos[] spot = new BlockPos[1];
            add(60, () -> look(at.getX() + r, SEA + r * 0.7, at.getZ() + r, at.getX(), SEA + 2, at.getZ()));
            add(20, () -> server(level -> {
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setBlock(at.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
                level.setBlock(at, Content.BERTH.get().defaultBlockState(), 3);
                BerthBlockEntity berth = (BerthBlockEntity) level.getBlockEntity(at);
                FakePlayer builder = builder(level, at);
                berth.openFor(builder);
                builder.getInventory().add(new ItemStack(wood(woods[index0])));
                berth.start(builder, ResourceLocation.parse(id), wood(woods[index0]));
                if (!berth.isBuilding()) Shipwright.LOGGER.error("[photo] {} did not start", id);
                spot[0] = berth.spot();
            }));
            add(20, () -> {
                double angle = Math.toRadians(-s2yaw(at) - 90) + 0.9;
                look(spot[0].getX() + Math.cos(angle) * r * 1.15, SEA + r * 0.55, spot[0].getZ() - Math.sin(angle) * r * 1.15, spot[0].getX(), SEA + r * 0.22, spot[0].getZ());
            });
            for (int stage = 0; stage < 6; stage++) {
                int index = stage;
                add(25, () -> server(level -> work(level, at, 0.6F)));
                add(5, () -> shoot(name + "_" + index));
                add(5, () -> server(level -> work(level, at, 1)));
            }
            add(8, () -> shoot(name + "_6_done"));
            add(150, () -> server(level -> ((BerthBlockEntity) level.getBlockEntity(at)).strike(builder(level, at), new ItemStack(Content.MALLET.get()), InteractionHand.MAIN_HAND)));
            add(5, () -> shoot(name + "_7_afloat"));
            if (s == 0) continue;
            add(30, () -> server(level -> {
                for (Ship ship : level.getEntitiesOfClass(Ship.class, new AABB(spot[0]).inflate(60))) {
                    if (ship instanceof GiantShip giant) for (int g = 0; g < giant.getTotalCannonSlots(); g++) giant.setCannonInSlot(g, true);
                    for (int v = 0; v < 24; v++) {
                        var villager = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                        villager.setPos(ship.position());
                        level.addFreshEntity(villager);
                        villager.startRiding(ship);
                    }
                }
            }));
            add(2, Photographer::fullSail);
            add(5, () -> shoot(name + "_8_sails"));
            add(30, () -> look(spot[0].getX() + r * 0.1, SEA + r * 0.35, spot[0].getZ() + r * 1.25, spot[0].getX(), SEA + r * 0.25, spot[0].getZ()));
            add(5, () -> shoot(name + "_9_side"));
            add(30, () -> look(spot[0].getX() - r * 0.6, SEA + r * 0.6, spot[0].getZ() - r * 0.8, spot[0].getX(), SEA + r * 0.15, spot[0].getZ()));
            add(5, () -> shoot(name + "_10_deck"));
            add(30, () -> {
                double angle = Math.toRadians(-s2yaw(at) - 90);
                look(spot[0].getX() - Math.cos(angle) * r * 0.42, SEA + r * 0.36, spot[0].getZ() + Math.sin(angle) * r * 0.42, spot[0].getX() + Math.cos(angle) * r * 0.3, SEA + 3, spot[0].getZ() - Math.sin(angle) * r * 0.3);
            });
            add(5, () -> shoot(name + "_11_ondeck"));
        }
        // 노 젓는 배와 갑판
        extras();
        // 건조대 화면
        BlockPos at = new BlockPos(-160, SEA + 1, 0);
        add(60, () -> look(at.getX() + 4, SEA + 5, at.getZ() + 4, at.getX(), SEA + 1, at.getZ()));
        add(20, () -> server(level -> {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.setBlock(at.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            level.setBlock(at, Content.BERTH.get().defaultBlockState(), 3);
        }));
        add(5, () -> shoot("berth_block"));
        add(20, () -> server(level -> ((BerthBlockEntity) level.getBlockEntity(at)).openFor(level.getServer().getPlayerList().getPlayers().get(0))));
        add(5, () -> shoot("berth_choose"));
        add(5, () -> {
            var screen = Minecraft.getInstance().screen;
            screen.mouseClicked((screen.width - 256) / 2.0 + 20, (screen.height - 206) / 2.0 + 190, 0);
        });
        add(5, () -> shoot("berth_woods"));
        add(20, () -> server(level -> {
            BerthBlockEntity berth = (BerthBlockEntity) level.getBlockEntity(at);
            FakePlayer builder = builder(level, at);
            berth.openFor(builder);
            berth.start(builder, ResourceLocation.parse("shipwright:ship_of_the_line"), Items.OAK_PLANKS);
            work(level, at, 1);
            work(level, at, 0.4F);
        }));
        add(5, () -> shoot("berth_building"));
        // 재료를 들고 짓는 자리를 바라볼 때의 화면
        add(30, () -> {
            Minecraft.getInstance().setScreen(null);
            Minecraft.getInstance().options.hideGui = false;
            server(level -> {
                ServerPlayer player = level.getServer().getPlayerList().getPlayers().get(0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 64));
                var sites = level.getEntitiesOfClass(BuildSite.class, new AABB(at).inflate(60));
                Shipwright.LOGGER.info("[photo] sites {}", sites.size());
                sites.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(at.getCenter())));
                Vec3 target = sites.get(0).getBoundingBox().getCenter();
                Vec3 from = target.add(-7, 4, 7);
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                Vec3 d = target.subtract(from).add(0, -1.62, 0);
                player.teleportTo(level, from.x, from.y, from.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
            });
        });
        add(5, () -> shoot("hands_on"));
    }

    private static Vec3 on(Ship ship, double v, double y, double h) {
        return com.neighborsbear.shipwright.deck.Deck.toWorld(ship, v, y, h);
    }

    private static void view(Ship ship, String name, double v, double y, double h, double tv, double ty, double th) {
        Vec3 a = on(ship, v, y, h), b = on(ship, tv, ty, th);
        // 눈높이만큼 내려서 카메라가 그 자리에 오게 한다
        look(a.x, a.y - 1.62, a.z, b.x, b.y - 0, b.z);
    }

    /** 거대한 배의 선실, 계단, 선장실, 타륜, 줄사다리. 마지막에는 움직이는 배 안에서 앞으로만 걸어 갑판까지 올라간다. */
    private static void inside() {
        String[] names = {"line", "treasure"};
        for (int n = 0; n < 2; n++) {
            int index = n;
            double x = 1000 + n * 200;
            Ship[] on = new Ship[1];
            add(60, () -> look(x, SEA + 20, 0, x, SEA, 10));
            add(40, () -> server(level -> {
                Ship ship = index == 0 ? GiantShip.ShipOfTheLine.summon(level, x, SEA + 1, 0) : GiantShip.TreasureShip.summon(level, x, SEA + 1, 0);
                level.addFreshEntity(ship);
                on[0] = ship;
            }));
            var d = index == 0 ? com.neighborsbear.shipwright.ship.Designs.LINE : com.neighborsbear.shipwright.ship.Designs.TREASURE;
            float stern = -d.length / 2 + d.sternLength, fore = d.length / 2 - d.foreLength;
            Object[][] shots = {
                    {"hold", d.hatches[0] - 9.0, d.floor + 1.62, 1.0, d.hatches[0] + 0.0, d.floor + 1.2, 0.0},
                    {"hatch", d.hatches[0] - 6.0, d.deck + 2.6, 1.8, d.hatches[0] - 1.0, d.deck - 1.0, 0.0},
                    {"stern", stern + 7.0, d.deck + 2.2, 0.5, stern + 0.0, d.deck + 1.6, 0.0},
                    {"cabin", stern - 0.6, d.deck + 1.62, 1.2, -d.length / 2 + 0.0, d.deck + 1.0, -0.5},
                    {"wheel", stern - 4.5, d.sternDeck + 1.9, 1.2, stern + 0.0, d.sternDeck + 0.6, 0.0},
                    {"ladder", d.gateV + 4.0, 3.0, d.beam / 2 + 5.0, d.gateV + 0.0, 2.0, d.beam / 2 + 0.0},
                    {"outside", d.length * 0.45, d.deck + 7.0, d.beam + 6.0, 0.0, d.deck - 1.0, 0.0}};
            for (Object[] shot : shots) {
                add(12, () -> view(on[0], "", ((Number) shot[1]).doubleValue(), ((Number) shot[2]).doubleValue(), ((Number) shot[3]).doubleValue(), ((Number) shot[4]).doubleValue(), ((Number) shot[5]).doubleValue(), ((Number) shot[6]).doubleValue()));
                add(3, () -> shoot("in_" + names[index] + "_" + shot[0]));
            }
            add(20, () -> server(level -> {
                ServerPlayer player = level.getServer().getPlayerList().getPlayers().get(0);
                player.setGameMode(GameType.SURVIVAL);
                Vec3 at = on(on[0], d.hatches[0] - 5, d.floor + 0.05, 0.3);
                player.teleportTo(level, at.x, at.y, at.z, 0, 10);
            }));
            Runnable log = () -> {
                Minecraft mc = Minecraft.getInstance();
                Ship ship = (Ship) mc.level.getEntity(on[0].getId());
                Shipwright.LOGGER.info("[photo] walk {} yaw {} me {} ground {}", names[index], ship.getYRot(), com.neighborsbear.shipwright.deck.Deck.toLocal(ship, mc.player.position()), mc.player.onGround());
            };
            for (int t = 0; t < 90; t++) {
                int tick = t;
                add(1, () -> {
                    server(level -> {
                        on[0].setSpeed(0.25F);
                        on[0].setYRot(on[0].getYRot() + 0.7F);
                    });
                    Minecraft.getInstance().options.keyUp.setDown(tick < 70);
                    if (tick % 10 == 9) log.run();
                    if (tick == 28) shoot("in_" + names[index] + "_climb");
                });
            }
        }
    }

    /** 로고에 쓸 장면: 보물선 옆의 노 젓는 배 */
    private static void logo() {
        double x = 4000;
        add(60, () -> look(x, SEA + 20, -20, x, SEA, 10));
        add(60, () -> server(level -> {
            level.setDayTime(2500);
            level.addFreshEntity(GiantShip.TreasureShip.summon(level, x, SEA + 1, 0));
            Ship small = com.talhanation.smallships.api.ShipRegistry.get(ResourceLocation.parse("shipwright:rowboat")).summon(level, x + 14, SEA + 1, 37);
            small.setYRot(-25);
            level.addFreshEntity(small);
        }));
        double[][] eyes = {{27, 1.6, 47, -2, 13, 2}, {22, 1.2, 46, 0, 12, 6}, {34, 5, 40, 0, 11, 0}, {19, 2.2, 45, 2, 14, 10}};
        for (int i = 0; i < eyes.length; i++) {
            int index = i;
            double[] e = eyes[i];
            add(25, () -> look(x + e[0], SEA + e[1], e[2], x + e[3], SEA + e[4], e[5]));
            add(1, Photographer::fullSail);
            add(4, () -> shoot("logo_" + index));
        }
    }

    /** 배마다 타륜 앞에 서서 모는 모습 */
    private static void helms() {
        String[] types = {"smallships:cog", "smallships:brigg", "smallships:galley", "smallships:dhow", "smallships:drakkar", "smallships:caravel", "smallships:galleon",
                "shipwright:rowboat", "shipwright:ship_of_the_line", "shipwright:treasure_ship"};
        for (int i = 0; i < types.length; i++) {
            int index = i;
            double x = 2000 + i * 90;
            Ship[] on = new Ship[1];
            add(40, () -> look(x + 4, SEA + 6, -8, x, SEA + 2, 0));
            add(20, () -> server(level -> {
                on[0] = com.talhanation.smallships.api.ShipRegistry.get(ResourceLocation.parse(types[index])).summon(level, x, SEA + 1, 0);
                level.addFreshEntity(on[0]);
            }));
            add(20, () -> server(level -> {
                ServerPlayer player = level.getServer().getPlayerList().getPlayers().get(0);
                player.setGameMode(GameType.SURVIVAL);
                player.startRiding(on[0], true);
            }));
            add(3, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                mc.player.setYRot(mc.player.getVehicle() == null ? 0 : mc.player.getVehicle().getYRot() + (index > 7 ? 30 : 60));
                mc.player.setXRot(20);
                mc.options.keyRight.setDown(true);
            });
            add(25, () -> {});
            add(4, () -> shoot("helm_" + types[index].substring(types[index].indexOf(':') + 1)));
            add(5, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.keyRight.setDown(false);
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                mc.player.setYRot(mc.player.getVehicle() == null ? 0 : mc.player.getVehicle().getYRot());
            });
            if (index == 8) add(4, () -> shoot("helm_first"));
        }
    }

    /** 이 클라이언트의 사람이 움직이고 도는 배 위에 서 있을 때 배를 기준으로 얼마나 밀리는지 잰다 */
    private static void ride() {
        Ship[] on = new Ship[1];
        Vec3[] start = new Vec3[2];
        double z = 300;
        add(60, () -> look(0, SEA + 12, z, 0, SEA + 2, z + 5));
        add(60, () -> server(level -> {
            Ship ship = GiantShip.ShipOfTheLine.summon(level, 0, SEA + 1, z);
            level.addFreshEntity(ship);
            on[0] = ship;
        }));
        add(40, () -> server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().get(0);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 at = com.neighborsbear.shipwright.deck.Deck.toWorld(on[0], 3, com.neighborsbear.shipwright.deck.Deck.deckAt(on[0], 3, 1) + 0.1, 1);
            player.teleportTo(level, at.x, at.y, at.z, 0, 20);
            var pig = net.minecraft.world.entity.EntityType.PIG.create(level);
            pig.goalSelector.removeAllGoals(goal -> true);
            pig.setPos(com.neighborsbear.shipwright.deck.Deck.toWorld(on[0], 7, 3.6, 0));
            level.addFreshEntity(pig);
        }));
        java.util.function.Consumer<String> log = name -> {
            Minecraft mc = Minecraft.getInstance();
            Ship ship = (Ship) mc.level.getEntity(on[0].getId());
            var pig = mc.level.getEntitiesOfClass(net.minecraft.world.entity.animal.Pig.class, ship.getBoundingBox().inflate(30)).get(0);
            Shipwright.LOGGER.info("[photo] ride {} ship {} yaw {} me {} view {} pig {}", name, ship.position(), ship.getYRot(), com.neighborsbear.shipwright.deck.Deck.toLocal(ship, mc.player.position()),
                    mc.player.getYRot() - ship.getYRot(), com.neighborsbear.shipwright.deck.Deck.toLocal(ship, pig.position()));
        };
        add(1, () -> log.accept("start"));
        for (int t = 0; t < 160; t++) {
            int tick = t;
            add(1, () -> {
                server(level -> {
                    on[0].setSpeed(0.3F);
                    on[0].setYRot(on[0].getYRot() + 0.8F);
                });
                if (tick % 40 == 39) log.accept("" + tick);
                if (tick == 100) Minecraft.getInstance().options.keyJump.setDown(true);
                if (tick == 103) Minecraft.getInstance().options.keyJump.setDown(false);
            });
        }
        add(5, () -> shoot("ride"));
        add(40, () -> {});
        add(5, () -> log.accept("stopped"));
    }

    /** 모든 배의 쇄빙 선수와 올린 닻 */
    private static void bows() {
        String[] types = {"smallships:cog", "smallships:brigg", "smallships:galley", "smallships:dhow", "smallships:drakkar", "smallships:caravel", "smallships:galleon",
                "shipwright:rowboat", "shipwright:ship_of_the_line", "shipwright:treasure_ship"};
        add(60, () -> look(0, SEA + 20, 0, 0, SEA, 1));
        for (int i = 0; i < types.length; i++) {
            int index = i;
            double x = i * 90;
            float[] bow = {5};
            add(30, () -> look(x + 12, SEA + 6, 12, x, SEA + 2, 0));
            add(30, () -> server(level -> {
                Ship ship = com.talhanation.smallships.api.ShipRegistry.get(ResourceLocation.parse(types[index])).summon(level, x, SEA + 1, 0);
                level.addFreshEntity(ship);
                bow[0] = com.neighborsbear.shipwright.build.SiteLayout.of(ship.getParts()).bow();
                com.neighborsbear.shipwright.ice.IceBreaking.install(ship, 1 + index % 2);
                FakePlayer hand = builder(level, BlockPos.containing(x, SEA + 1, 0));
                for (double v = bow[0] * 0.65; v > -bow[0] && com.neighborsbear.shipwright.deck.Deck.of(ship).pieces().isEmpty(); v -= 0.5) {
                    for (double h = 1; h >= 0; h -= 0.5) if (com.neighborsbear.shipwright.deck.Deck.of(ship).pieces().isEmpty())
                        com.neighborsbear.shipwright.deck.DeckEvents.place(hand, ship, new ItemStack(Content.ANCHOR.get()), com.neighborsbear.shipwright.deck.Deck.toWorld(ship, v, com.neighborsbear.shipwright.deck.Deck.deckAt(ship, v, h), h));
                }
            }));
            // 처음 놓은 배는 남쪽(+z)을 본다. h가 양수인 쪽이 서쪽이다.
            add(20, () -> {
                double r = Math.max(4, bow[0] * 0.9);
                look(x - r * 0.9, SEA + 1.5 + r * 0.35, bow[0] + r * 0.6, x, SEA + 1 + r * 0.12, bow[0] * 0.75);
            });
            add(5, () -> shoot("bow_" + types[index].substring(types[index].indexOf(':') + 1)));
            // 옆에서 닻을 본다
            add(20, () -> look(x - Math.max(5, bow[0] * 0.8), SEA + 3 + bow[0] * 0.1, bow[0] * 0.55, x, SEA + 1.5 + bow[0] * 0.1, bow[0] * 0.5));
            add(5, () -> shoot("side_" + types[index].substring(types[index].indexOf(':') + 1)));
        }
    }

    /** 노 젓는 배 짓기, 칠한 배, 갑판에 놓인 것, 내린 닻 */
    private static void extras() {
        BlockPos at = new BlockPos(0, SEA + 1, 200);
        add(60, () -> look(at.getX() + 6, SEA + 5, at.getZ() + 6, at.getX(), SEA + 1, at.getZ()));
        add(20, () -> server(level -> {
            level.setBlock(at.below(), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            level.setBlock(at, Content.BERTH.get().defaultBlockState(), 3);
            BerthBlockEntity berth = (BerthBlockEntity) level.getBlockEntity(at);
            FakePlayer builder = builder(level, at);
            berth.openFor(builder);
            berth.start(builder, ResourceLocation.parse("shipwright:rowboat"), Items.OAK_PLANKS);
            work(level, at, 1);
            work(level, at, 1);
            work(level, at, 0.6F);
        }));
        add(5, () -> {
            BlockPos spot = ((BerthBlockEntity) Minecraft.getInstance().level.getBlockEntity(at)).spot();
            look(spot.getX() + 3.5, SEA + 3, spot.getZ() + 4, spot.getX() + 0.5, SEA + 1, spot.getZ() + 0.5);
        });
        add(20, () -> {});
        add(5, () -> shoot("rowboat_building"));
        double z = 260;
        add(80, () -> look(5, SEA + 5, z + 6, 0, SEA + 1.5, z));
        add(40, () -> server(level -> {
            String[] types = {"smallships:cog", "shipwright:rowboat", "shipwright:ship_of_the_line"};
            double[] xs = {0, 12, 60};
            net.minecraft.world.item.DyeColor[] colors = {net.minecraft.world.item.DyeColor.LIGHT_BLUE, null, net.minecraft.world.item.DyeColor.RED};
            for (int i = 0; i < 3; i++) {
                Ship ship = com.talhanation.smallships.api.ShipRegistry.get(ResourceLocation.parse(types[i])).summon(level, xs[i], SEA + 1, z);
                level.addFreshEntity(ship);
                com.neighborsbear.shipwright.deck.Paint.set(ship, colors[i]);
                FakePlayer hand = builder(level, BlockPos.containing(xs[i], SEA + 1, z));
                Object[][] cargo = i == 0 ? new Object[][]{{Items.CHEST, -0.5, 0.5}, {Items.BARREL, -0.5, -0.5}, {Content.ANCHOR.get(), 2.0, 0.0}, {Items.FURNACE, -1.5, -0.5}}
                        : i == 1 ? new Object[][]{{Items.BARREL, 1.0, 0.0}}
                        : new Object[][]{{Items.CHEST, 4.0, 1.0}, {Items.CHEST, 4.0, -1.0}, {Items.FURNACE, 5.0, 1.0}, {Items.CRAFTING_TABLE, 5.0, -1.0}, {Items.LANTERN, 3.0, 1.0}, {Items.JUKEBOX, 3.0, -1.0}, {Items.RED_SHULKER_BOX, 6.0, 1.0}, {Items.BREWING_STAND, 6.0, -1.0}, {Content.ANCHOR.get(), 12.0, 0.0}};
                for (Object[] one : cargo) com.neighborsbear.shipwright.deck.DeckEvents.place(hand, ship, new ItemStack((Item) one[0]), com.neighborsbear.shipwright.deck.Deck.toWorld(ship, (double) one[1], com.neighborsbear.shipwright.deck.Deck.deckAt(ship, (double) one[1], (double) one[2]), (double) one[2]));
                Shipwright.LOGGER.info("[photo] {} deck {} of {}", types[i], com.neighborsbear.shipwright.deck.Deck.of(ship).pieces().size(), com.neighborsbear.shipwright.deck.Deck.limit(ship));
                // 노 젓는 배와 전열함은 닻이 보이게 둔다
            }
        }));
        add(10, () -> server(level -> {
            for (var block : level.getEntitiesOfClass(com.neighborsbear.shipwright.deck.DeckBlock.class, new AABB(new BlockPos(30, SEA, (int) z)).inflate(80))) {
                if (block.state().is(Content.WINDLASS)) {
                    FakePlayer hand = builder(level, block.blockPosition());
                    hand.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    block.interact(hand, InteractionHand.MAIN_HAND);
                }
            }
        }));
        add(5, () -> shoot("cog_deck"));
        add(30, () -> look(3, SEA + 6, z + 1, 0, SEA + 1.5, z));
        add(5, () -> shoot("cog_deck_top"));
        add(30, () -> look(15, SEA + 3, z + 3, 12, SEA + 1, z));
        add(5, () -> shoot("rowboat_afloat"));
        add(40, () -> look(82, SEA + 9, z + 20, 60, SEA + 4, z));
        add(5, () -> shoot("line_painted"));
        add(30, () -> look(65, SEA + 9, z + 1, 60, SEA + 4, z + 6));
        add(5, () -> shoot("line_deck"));
        add(30, () -> look(3, SEA - 9, z + 9, 0, SEA - 11, z + 4));
        add(5, () -> shoot("anchor_under"));
    }

    /** 조타수가 없으면 서버가 돛을 접으므로 화면에서만 편다 */
    private static void fullSail() {
        for (var entity : Minecraft.getInstance().level.entitiesForRendering()) if (entity instanceof Ship ship) ship.setData(Ship.SAIL_STATE, (byte) 4);
    }

    private static float s2yaw(BlockPos at) {
        return Minecraft.getInstance().level.getBlockEntity(at) instanceof BerthBlockEntity b ? b.yaw() : 0;
    }

    private static FakePlayer builder(ServerLevel level, BlockPos at) {
        FakePlayer player = new FakePlayer(level, new GameProfile(new UUID(1, 1), "builder"));
        player.setPos(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        return player;
    }

    /** 지금 단계의 재료를 모두 넣고 주어진 만큼까지 망치질한다 */
    private static void work(ServerLevel level, BlockPos at, float until) {
        BerthBlockEntity berth = (BerthBlockEntity) level.getBlockEntity(at);
        FakePlayer player = builder(level, at);
        int stage = berth.stageIndex();
        if (berth.isFinished()) return;
        int count = berth.layout().count(Stage.byIndex(stage));
        // 절반쯤 지은 모습: 앞쪽 자리는 다 짓고, 그다음 자리는 짓는 중이고, 나머지는 비워 둔다
        for (int site = 0; site < count && berth.stageIndex() == stage; site++) {
            if (until < 1 && site > count * until) break;
            for (Need need : berth.plan().get(Stage.byIndex(stage)).needs()) {
                for (int click = 0; click < 20 && berth.stageIndex() == stage; click++) {
                    ItemStack stack = new ItemStack(need.icon(berth.wood()), 64);
                    if (!berth.accepts(site, stack) || until < 1 && site + 1 > count * until && click == 2) break;
                    berth.build(player, site, stack, until >= 1);
                }
            }
        }
    }

    private Photographer() {
    }
}
