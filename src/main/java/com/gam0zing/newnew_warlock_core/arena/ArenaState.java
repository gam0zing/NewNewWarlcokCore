package com.gam0zing.newnew_warlock_core.arena;

/**
 * 竞技场的运行期开关状态。
 * <p>服务端持有权威值；客户端收到 {@code ArenaStatePayload} 后写入同一字段，仅用于界面显示。</p>
 */
public final class ArenaState {

    /** 是否禁止竞技场维度内的所有掉落物实体（方块掉落与生物掉落都算） */
    public static volatile boolean dropsBlocked;

    private ArenaState() {}
}
