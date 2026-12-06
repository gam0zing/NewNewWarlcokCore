package com.gam0zing.newnew_warlock_core.arena.net;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;

/**
 * 竞技场操作（客户端 → 服务端）。
 * <p>{@link Action#SPAWN} 与 {@link Action#CLEAR} 使用 {@code team}、{@code count}、{@code entityId}；
 * {@link Action#SPAWN} 另用 {@code rebuild} 决定生成时是否套用生物重建数值；
 * {@link Action#ENTER} 与 {@link Action#EXIT} 只使用动作本身。</p>
 */
public record ArenaActionPayload(
    Action action, int team, int count, @Nullable Identifier entityId, boolean rebuild)
    implements CustomPacketPayload {

    public enum Action {
        SPAWN,
        CLEAR,
        ENTER,
        EXIT,
        /** 把竞技场所有已生成区块还原成初始地形 */
        RESET_CHUNKS,
        /** 切换该维度的掉落物开关 */
        TOGGLE_DROPS,
        /** 请求服务端下发当前开关状态 */
        QUERY_STATE
    }

    public static final CustomPacketPayload.Type<ArenaActionPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(
            NewNewWarlockCore.MOD_ID, "arena_action"));

    public static final StreamCodec<FriendlyByteBuf, ArenaActionPayload> STREAM_CODEC =
        StreamCodec.of(ArenaActionPayload::encode, ArenaActionPayload::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buffer, ArenaActionPayload payload) {
        buffer.writeByte(payload.action().ordinal());
        buffer.writeVarInt(payload.team());
        buffer.writeVarInt(payload.count());
        buffer.writeUtf(payload.entityId() == null ? "" : payload.entityId().toString());
        buffer.writeBoolean(payload.rebuild());
    }

    private static ArenaActionPayload decode(FriendlyByteBuf buffer) {
        Action action = Action.values()[buffer.readUnsignedByte()];
        int team = buffer.readVarInt();
        int count = buffer.readVarInt();
        // 来自客户端的数据不可信，非法注册名按“未指定”处理，避免解码抛异常导致断连
        Identifier entityId = Identifier.tryParse(buffer.readUtf());
        boolean rebuild = buffer.readBoolean();
        return new ArenaActionPayload(action, team, count, entityId, rebuild);
    }
}
