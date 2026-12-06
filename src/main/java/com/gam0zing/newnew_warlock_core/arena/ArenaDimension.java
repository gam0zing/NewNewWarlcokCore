package com.gam0zing.newnew_warlock_core.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;

/**
 * 竞技场维度的固定常量。
 * <p>维度本身由数据包定义（{@code data/newnew_warlock_core/dimension/arena.json}）：
 * 超平坦、基岩打底 + 127 层平滑石头（合计 128 格厚），顶面为 {@link #FLOOR_Y}，无自然刷怪。</p>
 */
public final class ArenaDimension {

    /** 竞技场维度键 */
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(
        Registries.DIMENSION,
        Identifier.fromNamespaceAndPath(NewNewWarlockCore.MOD_ID, "arena"));

    /** 生物站立的平面高度（基岩 y=0，平滑石头 y=1..127，顶面为 y=128） */
    public static final int FLOOR_Y = 128;

    /** 队伍 1 投放锚点 */
    public static final BlockPos TEAM1_ANCHOR = new BlockPos(-10, FLOOR_Y, 0);

    /** 队伍 2 投放锚点，与队伍 1 相距 20 格 */
    public static final BlockPos TEAM2_ANCHOR = new BlockPos(10, FLOOR_Y, 0);

    /** 玩家进入竞技场后的观察位置 */
    public static final BlockPos SPECTATOR = new BlockPos(0, FLOOR_Y, 24);

    /** 队伍 1 实体的标记 */
    public static final String TEAM1_TAG = "newnew_arena_team_1";

    /** 队伍 2 实体的标记 */
    public static final String TEAM2_TAG = "newnew_arena_team_2";

    /** 单队生成数量上限 */
    public static final int MAX_PER_TEAM = 64;

    /** 索敌检查周期（tick） */
    public static final int RETARGET_INTERVAL = 5;

    private ArenaDimension() {}
}
