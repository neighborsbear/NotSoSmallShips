package com.neighborsbear.shipwright.build;

import com.neighborsbear.shipwright.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** 짓고 있는 배의 한 군데. 여기에 재료를 우클릭하면 그 자리가 지어진다. 저장하지 않고 건조대가 다시 만든다. */
public class BuildSite extends Entity {
    private static final EntityDataAccessor<BlockPos> BERTH = SynchedEntityData.defineId(BuildSite.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(BuildSite.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(BuildSite.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(BuildSite.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(BuildSite.class, EntityDataSerializers.FLOAT);

    public BuildSite(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static BuildSite create(Level level, BlockPos berth, int stage, int index, SiteLayout.Box box) {
        BuildSite site = new BuildSite(Content.BUILD_SITE.get(), level);
        site.entityData.set(BERTH, berth);
        site.entityData.set(STAGE, stage);
        site.entityData.set(INDEX, index);
        site.entityData.set(WIDTH, box.width());
        site.entityData.set(HEIGHT, box.height());
        site.refreshDimensions();
        return site;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BERTH, BlockPos.ZERO).define(STAGE, -1).define(INDEX, 0).define(WIDTH, 1F).define(HEIGHT, 1F);
    }

    public int index() {
        return entityData.get(INDEX);
    }

    @Nullable
    public BerthBlockEntity berth() {
        BlockPos at = entityData.get(BERTH);
        return level().isLoaded(at) && level().getBlockEntity(at) instanceof BerthBlockEntity berth ? berth : null;
    }

    /** 단계가 넘어갔거나 이 자리가 다 지어졌으면 더 할 일이 없다 */
    public boolean isOpen() {
        BerthBlockEntity berth = berth();
        return berth != null && berth.isBuilding() && !berth.isFinished() && berth.stageIndex() == entityData.get(STAGE) && berth.siteProgress(index()) < 1;
    }

    @Override
    public void tick() {
        if (!level().isClientSide() && !isOpen()) discard();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        BerthBlockEntity berth = berth();
        if (berth == null || !isOpen()) return InteractionResult.PASS;
        if (!berth.accepts(index(), player.getItemInHand(hand))) {
            if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) berth.explain(sp, index());
            return hand == InteractionHand.MAIN_HAND ? InteractionResult.PASS : InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer sp) berth.build(sp, index(), player.getItemInHand(hand), player.isSecondaryUseActive());
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return true;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(entityData.get(WIDTH), entityData.get(HEIGHT));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        if (WIDTH.equals(accessor) || HEIGHT.equals(accessor)) refreshDimensions();
        super.onSyncedDataUpdated(accessor);
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
