package com.neighborsbear.shipwright.ice;

import com.neighborsbear.shipwright.Config;
import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.Shipwright;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.abilities.IceBreakable;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 얼음을 깨며 나아가는 배.
 *
 * 깰 수 있는 얼음은 블록 태그로 정한다. 깨기 전에 조타수 이름으로 블록 부수기 이벤트를 내서
 * 땅 보호 모드에 물어보고, 막힌 곳에서는 얼음을 그대로 두고 배가 멈춘다.
 */
@EventBusSubscriber(modid = Shipwright.ID)
public final class IceBreaking {
    public static final TagKey<Block> TIER_1 = TagKey.create(Registries.BLOCK, Shipwright.id("icebreaker_tier_1"));
    public static final TagKey<Block> TIER_2 = TagKey.create(Registries.BLOCK, Shipwright.id("icebreaker_tier_2"));

    /** Small Ships의 업그레이드 묶음에 함께 저장한다. 저장과 동기화를 배가 알아서 해 준다. */
    private static final String TIER = "ShipwrightIcebreaker";
    private static final String BLOCKED = "ShipwrightIceBlocked";
    private static final double REACH = 0.6D;
    private static final int PERMISSION_TICKS = 100;

    private record Permission(boolean allowed, long until) {}

    private static final Map<Ship, Map<Long, Permission>> PERMISSIONS = new WeakHashMap<>();

    public static int tierOf(Ship ship) {
        return ship.getData(Ship.UPGRADES).getInt(TIER);
    }

    public static void install(Ship ship, int tier) {
        CompoundTag tag = ship.getData(Ship.UPGRADES).copy();
        if (tier <= 0) tag.remove(TIER);
        else tag.putInt(TIER, tier);
        ship.setData(Ship.UPGRADES, tag);
    }

    public static ItemStack stackOf(int tier) {
        return switch (tier) {
            case 1 -> new ItemStack(Content.ICEBREAKER_BOW.get());
            case 2 -> new ItemStack(Content.REINFORCED_ICEBREAKER_BOW.get());
            default -> ItemStack.EMPTY;
        };
    }

    private static boolean breaks(Ship ship, BlockState state) {
        int tier = tierOf(ship);
        if (tier >= 1 && state.is(TIER_1)) return true;
        if (tier >= 2 && state.is(TIER_2)) return true;
        return ship instanceof IceBreakable && Config.DRAKKAR_RESPECTS_PROTECTION.get() && IceBreakable.isBreakableIce(state);
    }

    /** 배가 지나갈 수 있는 얼음인가. 서버와 클라이언트가 같은 답을 내야 배가 떨리지 않는다. null이면 Small Ships의 판단을 따른다. */
    public static Boolean canPass(Ship ship, BlockState state) {
        if (!breaks(ship, state)) return null;
        return !ship.getData(Ship.UPGRADES).getBoolean(BLOCKED);
    }

    /** 서버에서 두 틱마다: 선체 둘레의 얼음을 깬다. */
    public static void tick(Ship ship) {
        if (!(ship.level() instanceof ServerLevel level) || ship.tickCount % 2 != 0) return;
        if (tierOf(ship) == 0 && !(ship instanceof IceBreakable)) return;

        boolean blocked = false;
        int broken = 0;
        ServerPlayer helmsman = ship.getHelmsman() instanceof ServerPlayer p ? p : null;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int waterline = Mth.floor(ship.getY() - 0.3D);
        for (AABB box : ShipPartEntity.hullBoxes(ship)) {
            AABB reach = box.inflate(REACH, 0, REACH);
            for (int x = Mth.floor(reach.minX); x <= Mth.floor(reach.maxX); x++) {
                for (int y = Mth.floor(reach.minY); y <= Mth.floor(reach.maxY); y++) {
                    for (int z = Mth.floor(reach.minZ); z <= Mth.floor(reach.maxZ); z++) {
                        BlockState state = level.getBlockState(pos.set(x, y, z));
                        if (state.isAir() || !breaks(ship, state)) continue;
                        if (!mayBreak(ship, level, pos, state, helmsman)) {
                            blocked = true;
                            continue;
                        }
                        // 수면 아래는 물로, 수면 위로 솟은 빙산은 공기로 바뀐다
                        level.setBlock(pos, (y <= waterline ? Blocks.WATER : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
                        if (broken++ < 6) {
                            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), x + 0.5, y + 0.8, z + 0.5, 6, 0.3, 0.2, 0.3, 0.05);
                        }
                    }
                }
            }
        }
        if (broken > 0) level.playSound(null, ship.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.5F, 0.6F + level.random.nextFloat() * 0.2F);
        if (blocked != ship.getData(Ship.UPGRADES).getBoolean(BLOCKED)) {
            CompoundTag tag = ship.getData(Ship.UPGRADES).copy();
            if (blocked) tag.putBoolean(BLOCKED, true);
            else tag.remove(BLOCKED);
            ship.setData(Ship.UPGRADES, tag);
            if (blocked && helmsman != null) helmsman.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.shipwright.ice_protected"), true);
        }
    }

    /** 청크마다 한 번 물어보고 5초 동안 기억한다. 얼음 한 칸마다 이벤트를 내면 큰 배에서 너무 많아진다. */
    private static boolean mayBreak(Ship ship, ServerLevel level, BlockPos pos, BlockState state, ServerPlayer helmsman) {
        if (helmsman == null) return false;
        Map<Long, Permission> known = PERMISSIONS.computeIfAbsent(ship, s -> new HashMap<>());
        // 조타수가 바뀌면 다시 물어봐야 하므로 사람도 열쇠에 넣는다
        long key = ChunkPos.asLong(pos) * 31 + helmsman.getUUID().hashCode();
        long now = level.getGameTime();
        Permission permission = known.get(key);
        if (permission == null || permission.until < now) {
            if (known.size() > 256) known.clear();
            BlockPos at = pos.immutable();
            boolean allowed = level.mayInteract(helmsman, at)
                    && !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, at, state, helmsman)).isCanceled();
            permission = new Permission(allowed, now + PERMISSION_TICKS);
            known.put(key, permission);
        }
        return permission.allowed;
    }

    /** 배는 충돌 상자 엔티티를 클릭하게 되므로 아이템보다 먼저 이벤트에서 받는다. */
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        Entity target = event.getTarget();
        if (!(stack.getItem() instanceof IcebreakerBowItem bow)) return;
        InteractionResult result = bow.useOn(target, player, stack);
        if (result == null) return;
        event.setCancellationResult(result);
        event.setCanceled(true);
    }

    private IceBreaking() {
    }
}
