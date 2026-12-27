package com.neighborsbear.shipwright.deck;

import com.neighborsbear.shipwright.Content;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 갑판에 놓인 것이 보이고 손이 닿게 하는 엔티티. 내용은 배가 가지고 있고, 이것은 저장하지 않는다. */
public class DeckBlock extends Entity {
    private static final EntityDataAccessor<Integer> SHIP = SynchedEntityData.defineId(DeckBlock.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> V = SynchedEntityData.defineId(DeckBlock.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> Y = SynchedEntityData.defineId(DeckBlock.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> H = SynchedEntityData.defineId(DeckBlock.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TURN = SynchedEntityData.defineId(DeckBlock.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<BlockState> STATE = SynchedEntityData.defineId(DeckBlock.class, EntityDataSerializers.BLOCK_STATE);

    private float damage;

    public DeckBlock(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static void spawn(ServerLevel level, Ship ship, DeckPiece piece) {
        DeckBlock block = new DeckBlock(Content.DECK_BLOCK.get(), level);
        // 청크가 막 내려간 사이에는 같은 UUID가 아직 남아 있을 수 있다
        if (level.getEntity(piece.uuid) != null) return;
        block.setUUID(piece.uuid);
        block.entityData.set(SHIP, ship.getId());
        block.entityData.set(V, piece.v);
        block.entityData.set(Y, piece.y);
        block.entityData.set(H, piece.h);
        block.entityData.set(TURN, piece.turn);
        block.entityData.set(STATE, piece.state());
        block.follow(ship);
        if (level.addFreshEntity(block)) piece.entity = block;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SHIP, -1).define(V, 0F).define(Y, 0F).define(H, 0F).define(TURN, 0F).define(STATE, Blocks.AIR.defaultBlockState());
    }

    void show(BlockState state) {
        entityData.set(STATE, state);
    }

    public BlockState state() {
        return entityData.get(STATE);
    }

    public Vec3 local() {
        return new Vec3(entityData.get(V), entityData.get(Y), entityData.get(H));
    }

    public float turn() {
        return entityData.get(TURN);
    }

    @Nullable
    public Ship ship() {
        int id = entityData.get(SHIP);
        return id != -1 && level().getEntity(id) instanceof Ship ship ? ship : null;
    }

    @Nullable
    private DeckPiece piece(Ship ship) {
        for (DeckPiece piece : Deck.of(ship).pieces) if (piece.entity == this) return piece;
        return null;
    }

    private void follow(Ship ship) {
        Vec3 local = local();
        setPos(Deck.toWorld(ship, local.x, local.y, local.z));
        setYRot(ship.getYRot());
    }

    @Override
    public void tick() {
        xo = xOld = getX();
        yo = yOld = getY();
        zo = zOld = getZ();
        Ship ship = ship();
        if (ship == null || ship.isRemoved() || !level().isClientSide() && piece(ship) == null) {
            if (!level().isClientSide()) discard();
            return;
        }
        follow(ship);
        if (damage > 0) damage--;
    }

    /** 자리는 언제나 배가 정한다. 네트워크로 오는 반올림된 위치는 쓰지 않는다. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        Ship ship = ship();
        if (ship == null || ship.isSinking() || ship.isSunken()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            DeckPiece piece = piece(ship);
            if (piece != null) piece.use(sp, ship, hand);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide() || isRemoved() || isInvulnerableTo(source)) return false;
        // 포탄과 폭발은 배가 받는다. 짐은 사람이 직접 때려야 치워진다.
        if (!(source.getDirectEntity() instanceof Player player)) return false;
        Ship ship = ship();
        DeckPiece piece = ship == null ? null : piece(ship);
        if (piece == null) return false;
        if (piece.kind() == DeckKind.NOTE_BLOCK && !player.isSecondaryUseActive()) piece.play((ServerLevel) level());
        damage += Math.max(6, amount * 10);
        level().playSound(null, this, state().getSoundType().getHitSound(), SoundSource.BLOCKS, 0.8F, 0.9F);
        if (damage < 25 && !player.hasInfiniteMaterials()) return true;
        level().playSound(null, this, state().getSoundType().getBreakSound(), SoundSource.BLOCKS, 1, 0.9F);
        Deck.of(ship).remove(ship, piece, true);
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return state().is(Content.WINDLASS) ? Content.ANCHOR.toStack() : new ItemStack(state().getBlock());
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // 닻줄은 바닥까지 내려간다
        return state().is(Content.WINDLASS) ? getBoundingBox().inflate(30, 0, 30).expandTowards(0, -Anchor.MAX_DEPTH, 0) : getBoundingBox().inflate(0.5);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
