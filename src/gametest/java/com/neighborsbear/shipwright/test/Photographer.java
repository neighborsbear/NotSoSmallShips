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
