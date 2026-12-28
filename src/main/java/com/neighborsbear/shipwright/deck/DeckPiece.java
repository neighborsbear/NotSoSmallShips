package com.neighborsbear.shipwright.deck;

import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** 갑판에 놓인 것 하나와 그 안에 든 것. 진짜 블록이 아니므로 화로와 양조기는 여기서 직접 돌린다. */
public class DeckPiece {
    /** 화면을 연 채로 이보다 멀어지면 닫는다 */
    private static final double MENU_REACH = 8;

    final float v, h;
    float y;
    /** 배를 기준으로 돌린 각도 */
    final float turn;
    final ItemStack item;
    final SimpleContainer slots;
    /** 끈을 묶은 배가 다시 찾아올 수 있게 엔티티의 UUID도 저장한다 */
    final UUID uuid;
    private BlockState state;
    @Nullable DeckBlock entity;

    /** 화로: 남은 불, 불 전체, 구운 시간, 구울 시간 / 양조기: 남은 시간, 연료 */
    private final int[] work = new int[4];
    private float xp;
    private int note;
    private long songEnd;
    private ItemStack brewing = ItemStack.EMPTY;
    private final Map<ServerPlayer, AbstractContainerMenu> open = new HashMap<>();
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return work[index];
        }

        @Override
        public void set(int index, int value) {
            work[index] = value;
        }

        @Override
        public int getCount() {
            return kind() == DeckKind.BREWING ? 2 : 4;
        }
    };

    DeckPiece(BlockState state, ItemStack item, float v, float y, float h, float turn, UUID uuid) {
        this.state = state;
        this.item = item;
        this.v = v;
        this.y = y;
        this.h = h;
        this.turn = turn;
        this.uuid = uuid;
        slots = new SimpleContainer(kind().slots);
    }

    public DeckKind kind() {
        DeckKind kind = DeckKind.of(state);
        return kind == null ? DeckKind.DECORATION : kind;
    }

    public BlockState state() {
        return state;
    }

    public SimpleContainer slots() {
        return slots;
    }

    @Nullable
    public DeckBlock entity() {
        return entity;
    }

    private void setState(BlockState next) {
        if (state == next) return;
        state = next;
        if (entity != null) entity.show(next);
    }

    /* ---------- 쓰기 ---------- */

    void use(ServerPlayer player, Ship ship, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        switch (kind()) {
            case STORAGE -> {
                open(player, (id, inv, p) -> ChestMenu.threeRows(id, inv, slots));
                level.playSound(null, entity, state.is(Blocks.BARREL) ? SoundEvents.BARREL_OPEN : state.getBlock() instanceof ShulkerBoxBlock ? SoundEvents.SHULKER_BOX_OPEN : SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, 1);
            }
            case ENDER_CHEST -> {
                open(player, (id, inv, p) -> ChestMenu.threeRows(id, inv, player.getEnderChestInventory()));
                level.playSound(null, entity, SoundEvents.ENDER_CHEST_OPEN, SoundSource.BLOCKS, 0.5F, 1);
            }
            case FURNACE -> {
                if (xp >= 1) {
                    ExperienceOrb.award(level, player.position(), (int) xp);
                    xp -= (int) xp;
                }
                open(player, (id, inv, p) -> state.is(Blocks.BLAST_FURNACE) ? new BlastFurnaceMenu(id, inv, slots, data)
                        : state.is(Blocks.SMOKER) ? new SmokerMenu(id, inv, slots, data) : new FurnaceMenu(id, inv, slots, data));
            }
            case BREWING -> open(player, (id, inv, p) -> new BrewingStandMenu(id, inv, slots, data));
            case WORKSTATION -> open(player, (id, inv, p) -> workstation(id, inv));
            case JUKEBOX -> disc(player, level, hand);
            case NOTE_BLOCK -> {
                note = (note + 1) % 25;
                play(level);
            }
            case WINDLASS -> Anchor.use(player, ship, this);
            case DECORATION -> {
                if (!state.hasProperty(BlockStateProperties.LIT) || !state.is(net.minecraft.tags.BlockTags.CANDLES)) return;
                boolean lit = state.getValue(BlockStateProperties.LIT);
                ItemStack held = player.getItemInHand(hand);
                if (!lit && !held.is(Items.FLINT_AND_STEEL)) return;
                if (!lit) held.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                setState(state.setValue(BlockStateProperties.LIT, !lit));
                level.playSound(null, entity, lit ? SoundEvents.CANDLE_EXTINGUISH : SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, 1);
            }
        }
    }

    private void open(ServerPlayer player, MenuConstructor menu) {
        Component title = item.has(DataComponents.CUSTOM_NAME) ? item.getHoverName() : state.getBlock().getName();
        MenuProvider provider = new SimpleMenuProvider(menu, title);
        if (player.openMenu(provider).isPresent()) open.put(player, player.containerMenu);
    }

    private AbstractContainerMenu workstation(int id, Inventory inv) {
        // 작업대 화면은 그 자리에 블록이 있는지 묻는다. 배 위에는 블록이 없으므로 그 물음에는 답하지 않고, 거리는 tick에서 본다.
        ContainerLevelAccess access = new ContainerLevelAccess() {
            @Override
            public <T> Optional<T> evaluate(BiFunction<Level, BlockPos, T> job) {
                return Optional.empty();
            }

            @Override
            public void execute(BiConsumer<Level, BlockPos> job) {
                Player player = inv.player;
                job.accept(player.level(), entity == null ? player.blockPosition() : entity.blockPosition());
            }
        };
        if (state.is(Blocks.STONECUTTER)) return new StonecutterMenu(id, inv, access);
        if (state.is(Blocks.CARTOGRAPHY_TABLE)) return new CartographyTableMenu(id, inv, access);
        if (state.is(Blocks.SMITHING_TABLE)) return new SmithingMenu(id, inv, access);
        if (state.is(Blocks.GRINDSTONE)) return new GrindstoneMenu(id, inv, access);
        if (state.is(Blocks.LOOM)) return new LoomMenu(id, inv, access);
        if (state.getBlock() instanceof AnvilBlock) return new AnvilMenu(id, inv, access);
        return new CraftingMenu(id, inv, access);
    }

    /* ---------- 음악 ---------- */

    private void disc(ServerPlayer player, ServerLevel level, InteractionHand hand) {
        ItemStack inside = slots.getItem(0);
        if (!inside.isEmpty()) {
            stopMusic(level);
            slots.setItem(0, ItemStack.EMPTY);
            player.getInventory().placeItemBackInInventory(inside);
            return;
        }
        ItemStack held = player.getItemInHand(hand);
        JukeboxSong song = JukeboxSong.fromStack(level.registryAccess(), held).map(net.minecraft.core.Holder::value).orElse(null);
        if (song == null) return;
        slots.setItem(0, held.consumeAndReturn(1, player));
        songEnd = level.getGameTime() + song.lengthInTicks();
        setState(state.setValue(BlockStateProperties.HAS_RECORD, true));
        level.playSound(null, entity, song.soundEvent().value(), SoundSource.RECORDS, 4, 1);
        player.displayClientMessage(Component.translatable("record.nowPlaying", song.description()), true);
        player.awardStat(Stats.PLAY_RECORD);
    }

    private void stopMusic(ServerLevel level) {
        JukeboxSong.fromStack(level.registryAccess(), slots.getItem(0)).ifPresent(song -> {
            if (entity == null || level.getGameTime() >= songEnd) return;
            var packet = new ClientboundStopSoundPacket(song.value().soundEvent().value().getLocation(), SoundSource.RECORDS);
            for (ServerPlayer near : level.players()) if (near.distanceToSqr(entity) < 100 * 100) near.connection.send(packet);
        });
        songEnd = 0;
        if (state.hasProperty(BlockStateProperties.HAS_RECORD)) setState(state.setValue(BlockStateProperties.HAS_RECORD, false));
    }

    void play(ServerLevel level) {
        if (entity == null) return;
        level.playSound(null, entity, SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.RECORDS, 3, (float) Math.pow(2, (note - 12) / 12.0));
        level.sendParticles(ParticleTypes.NOTE, entity.getX(), entity.getY() + 1.2, entity.getZ(), 0, note / 24.0, 0, 0, 1);
    }

    /* ---------- 굽기와 양조 ---------- */

    void tick(ServerLevel level, Ship ship) {
        if (!open.isEmpty()) {
            for (Iterator<Map.Entry<ServerPlayer, AbstractContainerMenu>> it = open.entrySet().iterator(); it.hasNext(); ) {
                var one = it.next();
                if (one.getKey().containerMenu != one.getValue() || one.getKey().hasDisconnected()) it.remove();
                else if (entity != null && one.getKey().distanceToSqr(entity) > MENU_REACH * MENU_REACH) {
                    it.remove();
                    one.getKey().closeContainer();
                }
            }
        }
        if (ship.isSunken()) return;
        switch (kind()) {
            case FURNACE -> smelt(level);
            case BREWING -> brew(level);
            case JUKEBOX -> {
                if (songEnd > level.getGameTime() && level.getGameTime() % 20 == 0 && entity != null) {
                    level.sendParticles(ParticleTypes.NOTE, entity.getX(), entity.getY() + 1.2, entity.getZ(), 0, level.random.nextInt(4) / 24.0, 0, 0, 1);
                }
            }
            default -> {
            }
        }
    }

    private void smelt(ServerLevel level) {
        ItemStack in = slots.getItem(0), fuel = slots.getItem(1), out = slots.getItem(2);
        if (work[0] > 0) work[0]--;
        RecipeType<? extends AbstractCookingRecipe> type = state.is(Blocks.BLAST_FURNACE) ? RecipeType.BLASTING : state.is(Blocks.SMOKER) ? RecipeType.SMOKING : RecipeType.SMELTING;
        RecipeHolder<? extends AbstractCookingRecipe> recipe = in.isEmpty() || work[0] == 0 && fuel.isEmpty() ? null
                : level.getRecipeManager().getRecipeFor(type, new SingleRecipeInput(in), level).orElse(null);
        ItemStack result = recipe == null ? ItemStack.EMPTY : recipe.value().assemble(new SingleRecipeInput(in), level.registryAccess());
        boolean fits = !result.isEmpty() && (out.isEmpty() || ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize());
        if (fits && work[0] == 0) {
            int burn = fuel.getBurnTime(type);
            if (burn > 0) {
                work[0] = work[1] = burn;
                ItemStack rest = fuel.getCraftingRemainingItem();
                fuel.shrink(1);
                if (fuel.isEmpty()) slots.setItem(1, rest);
            }
        }
        if (fits && work[0] > 0) {
            work[3] = recipe.value().getCookingTime();
            if (++work[2] >= work[3]) {
                work[2] = 0;
                if (out.isEmpty()) slots.setItem(2, result.copy());
                else out.grow(result.getCount());
                if (in.is(Items.WET_SPONGE) && fuel.is(Items.BUCKET)) slots.setItem(1, new ItemStack(Items.WATER_BUCKET));
                in.shrink(1);
                xp += recipe.value().getExperience();
            }
        } else if (work[2] > 0) work[2] = fits ? Math.max(0, work[2] - 2) : 0;
        setState(state.setValue(BlockStateProperties.LIT, work[0] > 0));
        if (work[0] > 0 && entity != null && level.getGameTime() % 15 == 0) level.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY() + 1.05, entity.getZ(), 1, 0.15, 0, 0.15, 0);
    }

    private void brew(ServerLevel level) {
        ItemStack fuel = slots.getItem(4), ingredient = slots.getItem(3);
        if (work[1] <= 0 && fuel.is(Items.BLAZE_POWDER)) {
            work[1] = 20;
            fuel.shrink(1);
        }
        boolean can = false;
        if (!ingredient.isEmpty()) for (int i = 0; i < 3; i++) can |= !slots.getItem(i).isEmpty() && level.potionBrewing().hasMix(slots.getItem(i), ingredient);
        if (work[0] > 0) {
            work[0]--;
            if (!can || !ingredient.is(brewing.getItem())) work[0] = 0;
            else if (work[0] == 0) {
                for (int i = 0; i < 3; i++) if (!slots.getItem(i).isEmpty()) slots.setItem(i, level.potionBrewing().mix(ingredient, slots.getItem(i)));
                ItemStack rest = ingredient.getCraftingRemainingItem();
                ingredient.shrink(1);
                if (ingredient.isEmpty()) slots.setItem(3, rest);
                if (entity != null) level.playSound(null, entity, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, 1);
            }
        } else if (can && work[1] > 0) {
            work[1]--;
            work[0] = 400;
            brewing = ingredient.copy();
        }
    }

    /* ---------- 치우기 ---------- */

    void close(Ship ship) {
        for (var one : open.entrySet()) if (one.getKey().containerMenu == one.getValue()) one.getKey().closeContainer();
        open.clear();
        if (kind() == DeckKind.JUKEBOX && ship.level() instanceof ServerLevel level) stopMusic(level);
        if (entity != null) entity.discard();
        entity = null;
    }

    void drop(Ship ship) {
        Vec3 at = Deck.toWorld(ship, v, y + 0.3, h);
        ItemStack out = item.copyWithCount(1);
        if (state.getBlock() instanceof ShulkerBoxBlock) out.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots.getItems()));
        else for (ItemStack stack : slots.removeAllItems()) Containers.dropItemStack(ship.level(), at.x, at.y, at.z, stack);
        Containers.dropItemStack(ship.level(), at.x, at.y, at.z, out);
    }

    /* ---------- 저장 ---------- */

    /** 셜커 상자처럼 안에 든 것이 있는 아이템을 놓으면 그대로 옮겨 담는다 */
    static DeckPiece place(BlockState state, ItemStack from, float v, float y, float h, float turn) {
        ItemStack one = from.copyWithCount(1);
        DeckPiece piece = new DeckPiece(state, one, v, y, h, turn, UUID.randomUUID());
        ItemContainerContents contents = one.get(DataComponents.CONTAINER);
        if (contents != null && piece.kind() == DeckKind.STORAGE) {
            contents.copyInto(piece.slots.getItems());
            one.remove(DataComponents.CONTAINER);
        }
        return piece;
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("State", NbtUtils.writeBlockState(state));
        tag.put("Item", item.saveOptional(registries));
        tag.putFloat("V", v);
        tag.putFloat("Y", y);
        tag.putFloat("H", h);
        tag.putFloat("Turn", turn);
        tag.putUUID("UUID", uuid);
        tag.putIntArray("Work", work);
        tag.putFloat("Xp", xp);
        tag.putInt("Note", note);
        tag.put("Brewing", brewing.saveOptional(registries));
        net.minecraft.world.ContainerHelper.saveAllItems(tag, slots.getItems(), registries);
        return tag;
    }

    @Nullable
    static DeckPiece load(CompoundTag tag, HolderLookup.Provider registries) {
        BlockState state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("State"));
        // 그 블록의 모드가 빠졌으면 놓을 것이 없다
        if (state.isAir()) return null;
        DeckPiece piece = new DeckPiece(state, ItemStack.parseOptional(registries, tag.getCompound("Item")), tag.getFloat("V"), tag.getFloat("Y"), tag.getFloat("H"), tag.getFloat("Turn"), tag.getUUID("UUID"));
        int[] work = tag.getIntArray("Work");
        System.arraycopy(work, 0, piece.work, 0, Math.min(work.length, piece.work.length));
        piece.xp = tag.getFloat("Xp");
        piece.note = tag.getInt("Note");
        piece.brewing = ItemStack.parseOptional(registries, tag.getCompound("Brewing"));
        NonNullList<ItemStack> items = piece.slots.getItems();
        net.minecraft.world.ContainerHelper.loadAllItems(tag, items, registries);
        return piece;
    }
}
