package com.gam0zing.newnew_warlock_core.arena;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;

/**
 * 玩家进入竞技场前的返回点。
 * <p>存于主世界的 {@code data/newnew_warlock_core_arena_return.dat}，
 * 记录维度与坐标、朝向；玩家点“退出竞技场”时按此传回。</p>
 */
public final class ArenaReturnData extends SavedData {

    /** 单个玩家的返回点；维度以注册名保存，避免依赖 Identifier 的 codec 形态 */
    public record ReturnPoint(
        String dimension, double x, double y, double z, float yRot, float xRot) {

        public static final Codec<ReturnPoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("dimension").forGetter(ReturnPoint::dimension),
            Codec.DOUBLE.fieldOf("x").forGetter(ReturnPoint::x),
            Codec.DOUBLE.fieldOf("y").forGetter(ReturnPoint::y),
            Codec.DOUBLE.fieldOf("z").forGetter(ReturnPoint::z),
            Codec.FLOAT.fieldOf("yaw").forGetter(ReturnPoint::yRot),
            Codec.FLOAT.fieldOf("pitch").forGetter(ReturnPoint::xRot)
        ).apply(instance, ReturnPoint::new));

        /** {@return 解析后的维度注册名；存档里的字符串损坏时返回 {@code null}} */
        @Nullable
        public Identifier dimensionId() {
            return Identifier.tryParse(this.dimension);
        }
    }

    private static final Codec<ArenaReturnData> CODEC =
        Codec.unboundedMap(Codec.STRING, ReturnPoint.CODEC)
            .xmap(ArenaReturnData::new, ArenaReturnData::persisted);

    public static final SavedDataType<ArenaReturnData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(NewNewWarlockCore.MOD_ID, "arena_return"),
        ArenaReturnData::new,
        CODEC);

    private final Map<UUID, ReturnPoint> points = new HashMap<>();

    private ArenaReturnData() {}

    private ArenaReturnData(Map<String, ReturnPoint> raw) {
        raw.forEach((key, value) -> {
            try {
                this.points.put(UUID.fromString(key), value);
            } catch (IllegalArgumentException ignored) {
                // 损坏的 UUID 直接丢弃
            }
        });
    }

    public static ArenaReturnData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void put(UUID player, ReturnPoint point) {
        this.points.put(player, point);
        this.setDirty();
    }

    /** {@return 取出并删除返回点；没有记录时返回 null} */
    @Nullable
    public ReturnPoint remove(UUID player) {
        ReturnPoint point = this.points.remove(player);
        if (point != null) {
            this.setDirty();
        }
        return point;
    }

    @Nullable
    public ReturnPoint get(UUID player) {
        return this.points.get(player);
    }

    private Map<String, ReturnPoint> persisted() {
        Map<String, ReturnPoint> result = new HashMap<>();
        this.points.forEach((key, value) -> result.put(key.toString(), value));
        return result;
    }
}
