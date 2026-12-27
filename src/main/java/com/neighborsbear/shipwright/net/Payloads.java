package com.neighborsbear.shipwright.net;

import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.BerthBlockEntity;
import com.neighborsbear.shipwright.build.StagePlan;
import com.neighborsbear.shipwright.build.Woods;
import com.talhanation.smallships.api.ShipRegistry;
import com.talhanation.smallships.api.ShipType;
import com.talhanation.smallships.world.dockyard.DockyardRecipeManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

public final class Payloads {
    /** 클라이언트에서만 채워진다. 전용 서버가 화면 클래스를 불러오지 않게 하려는 것이다. */
    public static Consumer<OpenBerth> openScreen = payload -> {};

    public record Entry(ResourceLocation ship, StagePlan plan) {
        public static final StreamCodec<ByteBuf, Entry> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Entry::ship, StagePlan.CODEC, Entry::plan, Entry::new);
    }

    /** 서버 -> 클라이언트: 건조대 화면 열기. 재료표는 서버의 것을 보낸다. */
    public record OpenBerth(BlockPos pos, List<Entry> ships) implements CustomPacketPayload {
        public static final Type<OpenBerth> TYPE = new Type<>(Shipwright.id("open_berth"));
        public static final StreamCodec<ByteBuf, OpenBerth> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OpenBerth::pos, Entry.CODEC.apply(ByteBufCodecs.list()), OpenBerth::ships, OpenBerth::new);

        public static OpenBerth create(BlockPos pos) {
            List<ShipType> types = new ArrayList<>(ShipRegistry.getAll());
            types.sort(Comparator.comparingInt(type -> DockyardRecipeManager.get(type).getBuildCost()));
            return new OpenBerth(pos, types.stream().map(type -> new Entry(type.getId(), StagePlan.of(type))).toList());
        }

        @Override
        public Type<OpenBerth> type() {
            return TYPE;
        }
    }

    /** 클라이언트 -> 서버: 건조 시작(ship이 있음) 또는 취소(ship이 빈 문자열) */
    public record BerthAction(BlockPos pos, String ship, String wood) implements CustomPacketPayload {
        public static final Type<BerthAction> TYPE = new Type<>(Shipwright.id("berth_action"));
        public static final StreamCodec<ByteBuf, BerthAction> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, BerthAction::pos, ByteBufCodecs.stringUtf8(256), BerthAction::ship, ByteBufCodecs.stringUtf8(256), BerthAction::wood, BerthAction::new);

        @Override
        public Type<BerthAction> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(OpenBerth.TYPE, OpenBerth.CODEC, (payload, context) -> openScreen.accept(payload));
        registrar.playToServer(BerthAction.TYPE, BerthAction.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player) || !player.level().isLoaded(payload.pos())) return;
            if (!(player.level().getBlockEntity(payload.pos()) instanceof BerthBlockEntity berth)) return;
            if (payload.ship().isEmpty()) berth.cancel(player);
            else {
                ResourceLocation id = ResourceLocation.tryParse(payload.ship());
                if (id != null) berth.start(player, id, Woods.byId(payload.wood()));
            }
        });
    }

    private Payloads() {
    }
}
