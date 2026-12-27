package com.neighborsbear.shipwright.build;

import com.neighborsbear.shipwright.Config;
import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.net.Payloads;
import com.talhanation.smallships.api.ShipRegistry;
import com.talhanation.smallships.api.ShipType;
import com.talhanation.smallships.world.dockyard.DockyardRecipe;
import com.talhanation.smallships.world.dockyard.WaterSpawnFinder;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 건조 중인 배 하나의 상태. 재료는 단계마다 쌓이고, 넣은 만큼만 망치질로 진행된다. */
public class BerthBlockEntity extends BlockEntity {
    public static final String BUILDER_TAG = "shipwright:builder";
    public static final int LAUNCH_TICKS = 80;

    @Nullable private ResourceLocation shipId;
    private Boat.Type wood = Boat.Type.OAK;
    @Nullable private BlockPos spot;
    @Nullable private UUID builder;
    @Nullable private StagePlan plan;
    private int stage;
    private int work;
    private int[] delivered = new int[0];
    /** 0이면 진수 전. 진수를 시작하면 LAUNCH_TICKS에서 줄어든다. */
    private int launching;

    /** 화면을 연 사람만 시작이나 취소를 보낼 수 있다. 땅 보호가 블록 사용을 막으면 여기에 들지 못한다. */
    private final Set<UUID> viewers = new HashSet<>();

    public BerthBlockEntity(BlockPos pos, BlockState state) {
        super(Content.BERTH_ENTITY.get(), pos, state);
    }

    /* ---------- 상태 읽기 ---------- */

    public boolean isBuilding() {
        return shipId != null && plan != null && spot != null;
    }

    public boolean isFinished() {
        return isBuilding() && stage >= Stage.values().length;
    }

    public boolean isLaunching() {
        return launching > 0;
    }

    @Nullable
    public ShipType shipType() {
        return ShipRegistry.get(shipId);
    }

    @Nullable
    public ResourceLocation shipId() {
        return shipId;
    }

    public Boat.Type wood() {
        return wood;
    }

    @Nullable
    public BlockPos spot() {
        return spot;
    }

    @Nullable
    public StagePlan plan() {
        return plan;
    }

    public int stageIndex() {
        return stage;
    }

    public int delivered(int need) {
        return need < delivered.length ? delivered[need] : 0;
    }

    public float yaw() {
        return spot == null ? 0 : WaterSpawnFinder.getSpawnYaw(worldPosition, spot);
    }

    /** 지금 단계의 진행도 0..1 */
    public float stageProgress() {
        if (!isBuilding() || isFinished()) return 1;
        return Math.min(1, work / (float) plan.get(Stage.byIndex(stage)).swings());
    }

    /** 진수로 내려간 정도 0..1 */
    public float launchProgress(float partial) {
        return launching == 0 ? 0 : Math.clamp((LAUNCH_TICKS - launching + partial) / LAUNCH_TICKS, 0, 1);
    }

    /* ---------- 시작과 취소 ---------- */

    public void openFor(ServerPlayer player) {
        viewers.add(player.getUUID());
        PacketDistributor.sendToPlayer(player, Payloads.OpenBerth.create(worldPosition));
    }

    private boolean mayControl(ServerPlayer player) {
        return viewers.contains(player.getUUID()) && player.distanceToSqr(worldPosition.getCenter()) < 100;
    }

    public void start(ServerPlayer player, ResourceLocation id, int woodOrdinal) {
        if (!mayControl(player) || isBuilding()) return;
        ShipType type = ShipRegistry.get(id);
        if (type == null || woodOrdinal < 0 || woodOrdinal >= Boat.Type.values().length) return;
        Boat.Type chosen = Boat.Type.values()[woodOrdinal];
        if (!DockyardRecipe.isWoodSelectable(chosen, player)) {
            player.displayClientMessage(Component.translatable("message.shipwright.wood_unknown"), true);
            return;
        }
        BlockPos found = findSpot(level, worldPosition, type);
        if (found == null) {
            player.displayClientMessage(Component.translatable("message.shipwright.no_water"), true);
            return;
        }
        shipId = id;
        wood = chosen;
        spot = found;
        builder = player.getUUID();
        plan = StagePlan.of(type);
        stage = 0;
        launching = 0;
        beginStage();
        level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, 0.8F);
        sync();
    }

    public void cancel(ServerPlayer player) {
        if (!mayControl(player) || !isBuilding() || isLaunching()) return;
        dropMaterials();
        shipId = null;
        plan = null;
        spot = null;
        sync();
    }

    /** 건조를 그만두면 이번 단계에서 아직 쓰지 않은 재료는 모두, 이미 지은 부분은 절반을 돌려준다. */
    public void dropMaterials() {
        if (!isBuilding() || level == null || level.isClientSide() || isLaunching()) return;
        for (int s = 0; s < Math.min(stage + 1, Stage.values().length); s++) {
            List<Need> needs = plan.get(Stage.byIndex(s)).needs();
            for (int n = 0; n < needs.size(); n++) {
                int amount;
                if (s < stage) amount = needs.get(n).count() / 2;
                else {
                    int used = Math.min(delivered[n], (int) Math.ceil(needs.get(n).count() * stageProgress()));
                    amount = delivered[n] - used + used / 2;
                }
                while (amount > 0) {
                    ItemStack out = new ItemStack(needs.get(n).icon(wood));
                    int size = Math.min(amount, out.getMaxStackSize());
                    out.setCount(size);
                    Block.popResource(level, worldPosition.above(), out);
                    amount -= size;
                }
            }
        }
    }

    /** Small Ships의 자리 검사를 쓰되, 긴 배가 물가에서 충분히 떨어지도록 더 멀리까지 찾는다. */
    @Nullable
    public static BlockPos findSpot(Level level, BlockPos origin, ShipType type) {
        List<ShipPartEntity.Definition> hull = WaterSpawnFinder.getHull(level, type);
        int depth = WaterSpawnFinder.getRequiredDepth(hull);
        float reach = 0;
        for (ShipPartEntity.Definition part : hull) reach = Math.max(reach, Math.abs(part.v()) + part.width() / 2);
        int max = (int) reach + 16;
        for (int r = Math.max(1, (int) reach - 1); r <= max; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int dy = -4; dy <= 4; dy++) {
                        BlockPos at = origin.offset(dx, dy, dz);
                        if (!level.isLoaded(at)) continue;
                        if (WaterSpawnFinder.isValidSpawnSpot(level, origin, at, hull, depth)) return at;
                    }
                }
            }
        }
        return null;
    }

    /* ---------- 짓기 ---------- */

    private void beginStage() {
        work = 0;
        delivered = stage < Stage.values().length ? new int[plan.get(Stage.byIndex(stage)).needs().size()] : new int[0];
    }

    public boolean accepts(ItemStack stack) {
        if (!isBuilding() || isFinished()) return false;
        List<Need> needs = plan.get(Stage.byIndex(stage)).needs();
        for (int i = 0; i < needs.size(); i++) {
            if (delivered(i) < needs.get(i).count() && needs.get(i).matches(stack, wood)) return true;
        }
        return false;
    }

    public void deliver(ServerPlayer player, ItemStack stack, int amount) {
        List<Need> needs = plan.get(Stage.byIndex(stage)).needs();
        for (int i = 0; i < needs.size() && amount > 0; i++) {
            if (!needs.get(i).matches(stack, wood)) continue;
            int take = Math.min(Math.min(amount, stack.getCount()), needs.get(i).count() - delivered[i]);
            if (take <= 0) continue;
            delivered[i] += take;
            amount -= take;
            player.displayClientMessage(Component.translatable("message.shipwright.delivered", stack.getHoverName(), delivered[i], needs.get(i).count()), true);
            stack.consume(take, player);
        }
        level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.1F);
        sync();
    }

    /** 넣은 재료로 할 수 있는 망치질 횟수 */
    private int allowedWork() {
        StagePlan.StageWork now = plan.get(Stage.byIndex(stage));
        float share = 1;
        for (int i = 0; i < now.needs().size(); i++) share = Math.min(share, delivered[i] / (float) now.needs().get(i).count());
        return (int) Math.floor(now.swings() * share);
    }

    public void swing(ServerPlayer player, ItemStack mallet, InteractionHand hand) {
        if (isLaunching()) return;
        player.getCooldowns().addCooldown(mallet.getItem(), Config.MALLET_COOLDOWN.get());
        if (isFinished()) {
            launch(player);
            return;
        }
        if (work >= allowedWork()) {
            player.displayClientMessage(Component.translatable("message.shipwright.need_materials", missing()), true);
            level.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 0.6F);
            return;
        }
        work++;
        mallet.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        level.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.3F);
        if (level instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_PLANKS.defaultBlockState()),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0);
        }
        StagePlan.StageWork now = plan.get(Stage.byIndex(stage));
        if (work >= now.swings()) {
            Component done = Stage.byIndex(stage).title();
            stage++;
            beginStage();
            level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
            player.displayClientMessage(isFinished() ? Component.translatable("message.shipwright.ready")
                    : Component.translatable("message.shipwright.stage_done", done, Stage.byIndex(stage).title()), true);
        } else {
            player.displayClientMessage(Component.translatable("message.shipwright.progress", Stage.byIndex(stage).title(), work * 100 / now.swings()), true);
        }
        sync();
    }

    private Component missing() {
        List<Need> needs = plan.get(Stage.byIndex(stage)).needs();
        var text = Component.empty();
        boolean first = true;
        for (int i = 0; i < needs.size(); i++) {
            int left = needs.get(i).count() - delivered[i];
            if (left <= 0) continue;
            if (!first) text.append(", ");
            text.append(needs.get(i).icon(wood).getDescription()).append(" " + left);
            first = false;
        }
        return text;
    }

    /* ---------- 진수 ---------- */

    private void launch(Player player) {
        ShipType type = shipType();
        if (type == null) return;
        List<ShipPartEntity.Definition> hull = WaterSpawnFinder.getHull(level, type);
        if (!WaterSpawnFinder.isValidSpawnSpot(level, worldPosition, spot, hull, WaterSpawnFinder.getRequiredDepth(hull))) {
            BlockPos other = findSpot(level, worldPosition, type);
            if (other == null) {
                player.displayClientMessage(Component.translatable("message.shipwright.launch_blocked"), true);
                return;
            }
            spot = other;
        }
        launching = LAUNCH_TICKS;
        level.playSound(null, spot, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 3, 0.5F);
        sync();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, BerthBlockEntity berth) {
        if (berth.launching <= 0) return;
        if (level.isClientSide()) {
            if (berth.launching > 1) berth.launching--;
            return;
        }
        if (--berth.launching > 0) return;
        berth.spawnShip();
    }

    private void spawnShip() {
        ShipType type = shipType();
        if (type == null) return;
        List<ShipPartEntity.Definition> hull = WaterSpawnFinder.getHull(level, type);
        // 내려가는 사이에 다른 배가 들어왔으면 멈추고 다시 진수하게 한다
        if (!WaterSpawnFinder.isValidSpawnSpot(level, worldPosition, spot, hull, WaterSpawnFinder.getRequiredDepth(hull))) {
            sync();
            return;
        }
        Ship ship = type.summon(level, spot.getX() + 0.5, spot.getY() + 1.0, spot.getZ() + 0.5);
        if (ship == null) return;
        ship.setVariant(wood);
        ship.setYRot(yaw());
        ship.yRotO = ship.getYRot();
        if (builder != null) ship.getPersistentData().putUUID(BUILDER_TAG, builder);
        level.addFreshEntity(ship);
        level.playSound(null, spot, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.BLOCKS, 4, 0.8F);
        if (level instanceof ServerLevel server) {
            for (ShipPartEntity.Definition part : hull) {
                AABB box = part.boxAt(ship.getX(), ship.getY(), ship.getZ(), ship.getYRot());
                server.sendParticles(ParticleTypes.SPLASH, box.getCenter().x, ship.getY() + 0.2, box.getCenter().z, 20, part.width() / 2, 0.2, part.width() / 2, 0.2);
            }
        }
        shipId = null;
        plan = null;
        spot = null;
        builder = null;
        sync();
    }

    /* ---------- 저장과 동기화 ---------- */

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!isBuilding()) {
            // 빈 태그는 클라이언트가 무시해서 치운 배가 화면에 남는다
            tag.putBoolean("Empty", true);
            return;
        }
        tag.putString("Ship", shipId.toString());
        tag.putString("Wood", wood.getName());
        tag.put("Spot", NbtUtils.writeBlockPos(spot));
        if (builder != null) tag.putUUID("Builder", builder);
        tag.putInt("Stage", stage);
        tag.putInt("Work", work);
        tag.putIntArray("Delivered", delivered);
        tag.putInt("Launching", launching);
        // 계획은 시작할 때 정해진다. 도중에 데이터팩이 바뀌어도 짓던 배는 그대로 간다.
        CompoundTag planTag = new CompoundTag();
        for (Stage s : Stage.values()) {
            CompoundTag one = new CompoundTag();
            one.putInt("Swings", plan.get(s).swings());
            CompoundTag needs = new CompoundTag();
            List<Need> list = plan.get(s).needs();
            for (int i = 0; i < list.size(); i++) {
                CompoundTag need = new CompoundTag();
                need.putString("Key", list.get(i).key());
                need.putInt("Count", list.get(i).count());
                needs.put("" + i, need);
            }
            one.put("Needs", needs);
            planTag.put(s.name(), one);
        }
        tag.put("Plan", planTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        shipId = tag.contains("Ship") ? ResourceLocation.tryParse(tag.getString("Ship")) : null;
        if (shipId == null) {
            plan = null;
            spot = null;
            launching = 0;
            return;
        }
        wood = Boat.Type.byName(tag.getString("Wood"));
        spot = NbtUtils.readBlockPos(tag, "Spot").orElse(null);
        builder = tag.hasUUID("Builder") ? tag.getUUID("Builder") : null;
        stage = tag.getInt("Stage");
        work = tag.getInt("Work");
        launching = tag.getInt("Launching");
        CompoundTag planTag = tag.getCompound("Plan");
        java.util.ArrayList<StagePlan.StageWork> stages = new java.util.ArrayList<>();
        for (Stage s : Stage.values()) {
            CompoundTag one = planTag.getCompound(s.name());
            CompoundTag needs = one.getCompound("Needs");
            java.util.ArrayList<Need> list = new java.util.ArrayList<>();
            for (int i = 0; needs.contains("" + i); i++) {
                CompoundTag need = needs.getCompound("" + i);
                list.add(new Need(need.getString("Key"), Math.max(1, need.getInt("Count"))));
            }
            stages.add(new StagePlan.StageWork(List.copyOf(list), Math.max(1, one.getInt("Swings"))));
        }
        plan = new StagePlan(List.copyOf(stages));
        int size = stage < Stage.values().length ? plan.get(Stage.byIndex(stage)).needs().size() : 0;
        delivered = java.util.Arrays.copyOf(tag.getIntArray("Delivered"), size);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
