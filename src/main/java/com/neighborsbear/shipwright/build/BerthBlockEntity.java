package com.neighborsbear.shipwright.build;

import com.neighborsbear.shipwright.Config;
import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.net.Payloads;
import com.talhanation.smallships.api.ShipRegistry;
import com.talhanation.smallships.api.ShipType;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/** 건조 중인 배 하나의 상태. 배를 여러 자리로 나누고, 자리마다 재료를 붙여 짓는다. */
public class BerthBlockEntity extends BlockEntity {
    public static final String BUILDER_TAG = "shipwright:builder";
    public static final int LAUNCH_TICKS = 80;

    @Nullable private ResourceLocation shipId;
    private Item wood = Items.OAK_PLANKS;
    @Nullable private BlockPos spot;
    @Nullable private UUID builder;
    /** 세상이 만들어질 때 놓인 건조대. 처음 가까이 가면 짓다 만 배가 된다. */
    private boolean found;
    @Nullable private StagePlan plan;
    private int stage;
    /** 지금 단계에서 자리마다 넣은 재료. [자리 * 재료 수 + 재료] */
    private int[] filled = new int[0];
    @Nullable private SiteLayout layout;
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

    public Item wood() {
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

    @Nullable
    public SiteLayout layout() {
        if (layout == null && isBuilding() && level != null && shipType() != null) layout = SiteLayout.of(WaterSpawnFinder.getHull(level, shipType()));
        return layout;
    }

    private Stage now() {
        return Stage.byIndex(stage);
    }

    /** 지금 단계에 넣은 재료의 합계 */
    public int delivered(int need) {
        int sum = 0, kinds = plan.get(now()).needs().size();
        for (int i = need; i < filled.length; i += kinds) sum += filled[i];
        return sum;
    }

    public int siteNeed(int site, int need) {
        SiteLayout l = layout();
        return l == null ? 0 : l.share(now(), site, plan.get(now()).needs().get(need).count());
    }

    public int siteFilled(int site, int need) {
        int i = site * plan.get(now()).needs().size() + need;
        return i < filled.length ? filled[i] : 0;
    }

    /** 자리 하나가 지어진 정도 0..1. 재료를 못 받는 자리는 다 지어진 것으로 본다. */
    public float siteProgress(int site) {
        if (!isBuilding() || isFinished()) return 1;
        int want = 0, have = 0;
        for (int i = 0; i < plan.get(now()).needs().size(); i++) {
            want += siteNeed(site, i);
            have += siteFilled(site, i);
        }
        return want == 0 ? 1 : have / (float) want;
    }

    public float yaw() {
        return spot == null ? 0 : WaterSpawnFinder.getSpawnYaw(worldPosition, spot);
    }

    /** 지금 단계의 진행도 0..1 */
    public float stageProgress() {
        if (!isBuilding() || isFinished()) return 1;
        int want = 0, have = 0;
        List<Need> needs = plan.get(now()).needs();
        for (int i = 0; i < needs.size(); i++) {
            want += needs.get(i).count();
            have += delivered(i);
        }
        return want == 0 ? 1 : have / (float) want;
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

    public void start(ServerPlayer player, ResourceLocation id, Item chosen) {
        if (!mayControl(player) || isBuilding()) return;
        ShipType type = ShipRegistry.get(id);
        if (type == null) return;
        if (!Woods.isSelectable(chosen, player)) {
            player.displayClientMessage(Component.translatable("message.shipwright.wood_unknown"), true);
            return;
        }
        BlockPos at = findSpot(level, worldPosition, type);
        if (at == null) {
            player.displayClientMessage(Component.translatable("message.shipwright.no_water"), true);
            return;
        }
        begin(type, id, chosen, at);
        builder = player.getUUID();
        level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, 0.8F);
        sync();
    }

    private void begin(ShipType type, ResourceLocation id, Item chosen, BlockPos at) {
        shipId = id;
        wood = chosen;
        spot = at;
        found = false;
        plan = StagePlan.of(type);
        layout = null;
        stage = 0;
        launching = 0;
        beginStage();
    }

    public void markFound() {
        found = true;
        setChanged();
    }

    /** 누가 짓다 두고 간 배를 되살린다. 둘레의 물에 맞는 배를 큰 것부터 찾고, 맞는 것이 없으면 건조대만 남는다. */
    private void revive() {
        found = false;
        setChanged();
        List<Item> woods = List.of(Items.OAK_PLANKS, Items.SPRUCE_PLANKS, Items.BIRCH_PLANKS, Items.DARK_OAK_PLANKS);
        List<String> ships = level.random.nextFloat() < 0.4F ? List.of("shipwright:rowboat") : List.of("smallships:brigg", "smallships:cog", "shipwright:rowboat");
        for (String name : ships) {
            ResourceLocation id = ResourceLocation.parse(name);
            ShipType type = ShipRegistry.get(id);
            BlockPos at = type == null ? null : findSpot(level, worldPosition, type);
            if (at == null) continue;
            begin(type, id, woods.get(level.random.nextInt(woods.size())), at);
            stage = level.random.nextInt(3);
            beginStage();
            // 몇 자리는 지어져 있고 몇 자리는 비어 있다
            int kinds = isFinished() ? 0 : plan.get(now()).needs().size();
            for (int site = 0; kinds > 0 && site < layout().count(now()) - 1; site++) {
                if (level.random.nextInt(3) == 0) continue;
                for (int n = 0; n < kinds; n++) filled[site * kinds + n] = siteNeed(site, n);
            }
            sync();
            return;
        }
    }

    public void cancel(ServerPlayer player) {
        if (!mayControl(player) || !isBuilding() || isLaunching()) return;
        dropMaterials();
        shipId = null;
        plan = null;
        spot = null;
        sync();
    }

    /** 건조를 그만두면 이번 단계에 넣은 재료는 모두, 이미 끝낸 단계는 절반을 돌려준다. */
    public void dropMaterials() {
        if (!isBuilding() || level == null || level.isClientSide() || isLaunching()) return;
        for (int s = 0; s < Math.min(stage + 1, Stage.values().length); s++) {
            List<Need> needs = plan.get(Stage.byIndex(s)).needs();
            for (int n = 0; n < needs.size(); n++) {
                int amount = s < stage ? needs.get(n).count() / 2 : delivered(n);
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
        while (!isFinished() && plan.get(now()).needs().isEmpty()) stage++;
        filled = isFinished() || layout() == null ? new int[0] : new int[layout.count(now()) * plan.get(now()).needs().size()];
        spawnSites();
    }

    /** 아직 비어 있는 자리마다 손이 닿는 상자를 놓는다. 청크를 다시 불러왔을 때도 여기서 되살린다. */
    private void spawnSites() {
        if (!(level instanceof ServerLevel server) || !isBuilding() || isFinished() || layout() == null) return;
        LongReach.track(this);
        double angle = Math.toRadians(-yaw() - 90), cos = Math.cos(angle), sin = Math.sin(angle);
        AABB area = new AABB(spot).inflate(layout.bow() + 4, 24, layout.bow() + 4);
        Set<Integer> present = new HashSet<>();
        for (BuildSite site : server.getEntitiesOfClass(BuildSite.class, area)) if (site.berth() == this && site.isOpen()) present.add(site.index());
        for (int i = 0; i < layout.count(now()); i++) {
            if (present.contains(i) || siteProgress(i) >= 1) continue;
            SiteLayout.Box box = layout.box(now(), i);
            double x = spot.getX() + 0.5 + box.v() * cos + box.h() * sin, z = spot.getZ() + 0.5 + box.h() * cos - box.v() * sin;
            if (!server.isPositionEntityTicking(BlockPos.containing(x, spot.getY(), z))) continue;
            BuildSite site = BuildSite.create(server, worldPosition, stage, i, box);
            site.setPos(x, spot.getY() + 1.0 + box.y(), z);
            server.addFreshEntity(site);
        }
    }

    /** 지금 단계의 어느 자리든 이 재료를 받는지 */
    public boolean accepts(ItemStack stack) {
        if (!isBuilding() || isFinished() || layout() == null) return false;
        for (int i = 0; i < layout.count(now()); i++) if (accepts(i, stack)) return true;
        return false;
    }

    public boolean accepts(int site, ItemStack stack) {
        if (!isBuilding() || isFinished() || stack.isEmpty()) return false;
        List<Need> needs = plan.get(now()).needs();
        for (int i = 0; i < needs.size(); i++) if (siteFilled(site, i) < siteNeed(site, i) && needs.get(i).matches(stack, wood)) return true;
        return false;
    }

    /** 자리 하나에 재료를 붙인다. 네 번이면 한 자리가 채워지고, 웅크리면 한 번에 채운다. */
    public void build(ServerPlayer player, int site, ItemStack stack, boolean all) {
        int took = put(site, stack, all, player);
        if (took == 0) return;
        SiteLayout.Box box = layout.box(now(), site);
        double angle = Math.toRadians(-yaw() - 90);
        double x = spot.getX() + 0.5 + box.v() * Math.cos(angle) + box.h() * Math.sin(angle), z = spot.getZ() + 0.5 + box.h() * Math.cos(angle) - box.v() * Math.sin(angle);
        double y = spot.getY() + 1.0 + box.y() + box.height() / 2;
        if (level instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Block.byItem(wood).defaultBlockState()), x, y, z, 12, box.width() / 3, 0.4, box.width() / 3, 0);
            server.playSound(null, x, y, z, stage == Stage.RIGGING.ordinal() ? SoundEvents.WOOL_PLACE : SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.2F, 0.85F + level.random.nextFloat() * 0.3F);
        }
        finishStage(player);
        sync();
    }

    /** 건조대에 직접 넣으면 비어 있는 자리부터 차례로 채운다 */
    public void deliver(ServerPlayer player, ItemStack stack) {
        int took = 0;
        for (int i = 0; i < layout().count(now()) && !stack.isEmpty(); i++) took += put(i, stack, true, player);
        if (took == 0) return;
        level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.1F);
        finishStage(player);
        sync();
    }

    private int put(int site, ItemStack stack, boolean all, ServerPlayer player) {
        List<Need> needs = plan.get(now()).needs();
        int size = layout().count(now()) * needs.size();
        if (filled.length != size) filled = java.util.Arrays.copyOf(filled, size);
        for (int i = 0; i < needs.size(); i++) {
            int want = siteNeed(site, i), left = want - siteFilled(site, i);
            if (left <= 0 || !needs.get(i).matches(stack, wood)) continue;
            int take = Math.min(Math.min(stack.getCount(), left), all ? left : (want + 3) / 4);
            filled[site * needs.size() + i] += take;
            stack.consume(take, player);
            return take;
        }
        return 0;
    }

    private void finishStage(ServerPlayer player) {
        if (stageProgress() < 1) return;
        Component done = now().title();
        stage++;
        beginStage();
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
        player.displayClientMessage(isFinished() ? Component.translatable("message.shipwright.ready")
                : Component.translatable("message.shipwright.stage_done", done, now().title()), true);
    }

    /** 맞지 않는 것을 들고 눌렀을 때 무엇이 필요한지 알려 준다 */
    public void explain(ServerPlayer player, int site) {
        List<Need> needs = plan.get(now()).needs();
        var text = Component.empty();
        boolean first = true;
        for (int i = 0; i < needs.size(); i++) {
            int left = siteNeed(site, i) - siteFilled(site, i);
            if (left <= 0) continue;
            if (!first) text.append(", ");
            text.append(needs.get(i).icon(wood).getDescription()).append(" " + left);
            first = false;
        }
        player.displayClientMessage(Component.translatable("message.shipwright.need_materials", text), true);
    }

    /** 다 지은 배의 받침을 나무망치로 쳐서 물에 띄운다 */
    public void strike(ServerPlayer player, ItemStack mallet, InteractionHand hand) {
        if (isLaunching()) return;
        player.getCooldowns().addCooldown(mallet.getItem(), 10);
        level.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1.0F, 0.9F);
        if (!isFinished()) {
            player.displayClientMessage(Component.translatable("message.shipwright.progress", now().title(), (int) (stageProgress() * 100)), true);
            return;
        }
        mallet.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        launch(player);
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
        if (berth.found && !level.isClientSide() && level.getGameTime() % 20 == 0 && level.hasNearbyAlivePlayer(pos.getX(), pos.getY(), pos.getZ(), 48)) berth.revive();
        if (berth.launching <= 0) {
            if (!level.isClientSide() && berth.isBuilding() && level.getGameTime() % 20 == 0) berth.spawnSites();
            return;
        }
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
        Woods.apply(ship, wood);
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
            if (found) tag.putBoolean("Found", true);
            return;
        }
        tag.putString("Ship", shipId.toString());
        tag.putString("Wood", Woods.id(wood).toString());
        tag.put("Spot", NbtUtils.writeBlockPos(spot));
        if (builder != null) tag.putUUID("Builder", builder);
        tag.putInt("Stage", stage);
        tag.putIntArray("Filled", filled);
        tag.putInt("Launching", launching);
        // 계획은 시작할 때 정해진다. 도중에 데이터팩이 바뀌어도 짓던 배는 그대로 간다.
        CompoundTag planTag = new CompoundTag();
        for (Stage s : Stage.values()) {
            CompoundTag one = new CompoundTag();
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
        layout = null;
        found = tag.getBoolean("Found");
        shipId = tag.contains("Ship") ? ResourceLocation.tryParse(tag.getString("Ship")) : null;
        if (shipId == null) {
            plan = null;
            spot = null;
            launching = 0;
            return;
        }
        wood = Woods.byId(tag.getString("Wood"));
        spot = NbtUtils.readBlockPos(tag, "Spot").orElse(null);
        builder = tag.hasUUID("Builder") ? tag.getUUID("Builder") : null;
        stage = tag.getInt("Stage");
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
            stages.add(new StagePlan.StageWork(List.copyOf(list)));
        }
        plan = new StagePlan(List.copyOf(stages));
        filled = tag.getIntArray("Filled");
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
