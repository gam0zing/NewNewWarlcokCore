package com.gam0zing.newnew_warlock_core.arena.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;
import com.gam0zing.newnew_warlock_core.arena.ArenaState;

/**
 * 竞技场开关状态（服务端 → 客户端）。
 * <p>界面打开时查询一次，切换开关后服务端再广播一次，保证按钮文字与服务端一致。</p>
 */
public record ArenaStatePayload(boolean dropsBlocked) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ArenaStatePayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(
            NewNewWarlockCore.MOD_ID, "arena_state"));

    public static final StreamCodec<FriendlyByteBuf, ArenaStatePayload> STREAM_CODEC =
        StreamCodec.of(ArenaStatePayload::encode, ArenaStatePayload::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buffer, ArenaStatePayload payload) {
        buffer.writeBoolean(payload.dropsBlocked());
    }

    private static ArenaStatePayload decode(FriendlyByteBuf buffer) {
        return new ArenaStatePayload(buffer.readBoolean());
    }

    public static void handle(ArenaStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ArenaState.dropsBlocked = payload.dropsBlocked());
    }
}
