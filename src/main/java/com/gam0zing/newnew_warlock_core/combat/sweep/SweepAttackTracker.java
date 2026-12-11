package com.gam0zing.newnew_warlock_core.combat.sweep;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Better Combat 出手的横扫记录。
 * <p>Better Combat 自己选择目标并逐个调用 {@code Player#attack}。本模组在 {@code hurtOrSimulate}
 * 调用点把每个目标的伤害改写成统一分摊公式（{@link #beginHit}），并在这里累计已消耗的能量。</p>
 * <p>出手结束后（下一个服务端 tick 收尾）把剩余能量交给飞行波。本类不引用任何 Better Combat 类型：
 * 只有 compat mixin 会写入，未安装 Better Combat 时表恒为空。</p>
 */
public final class SweepAttackTracker {

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    /** Better Combat 即将执行一次出手（空挥也会到达这里）。 */
    public static void begin(ServerPlayer player, int targetCount) {
        PENDING.put(player.getUUID(), new Pending(targetCount, SweepDamage.capture(player)));
    }

    /** 当前是否处于一次 Better Combat 出手的结算范围内。 */
    public static boolean isRecording(Player player) {
        return PENDING.containsKey(player.getUUID());
    }

    /**
     * 本次单体攻击应施加的分摊伤害。
     * <p>真实单体伤害按目标单独求解，目标数与横扫之刃等级取自本次出手。
     * 首次命中时会重拍一次伤害快照：此时攻击力已包含 Better Combat 的连击 / 双持倍率。</p>
     *
     * @return 分摊伤害；不在记录中时返回 0
     */
    public static float beginHit(ServerLevel level, Player player, LivingEntity target, DamageSource source) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null) {
            return 0.0F;
        }
        if (pending.hits == 0) {
            pending.snapshot = SweepDamage.capture(player);
        }
        float single = pending.snapshot.damage(level, target, source);
        pending.lastSingleDamage = single;
        int sweepingLevel = SweepDispatcher.sweepingLevel(level, pending.snapshot.weapon());
        return SweepDispatcher.share(pending.targetCount, single, sweepingLevel);
    }

    /** 记录一次成功的单体伤害：按 {@code share / D} 累计已消耗的能量。 */
    public static void endHit(Player player, LivingEntity target, float share) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null) {
            return;
        }
        pending.hits++;
        pending.energy += SweepDispatcher.energyCost(share, pending.lastSingleDamage);
        pending.damaged.add(target.getUUID());
    }

    /** 一次出手已经结算完毕：按剩余能量生成波。 */
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (UUID id : new ArrayList<>(PENDING.keySet())) {
            Pending pending = PENDING.remove(id);
            if (pending == null) {
                continue;
            }
            if (!(server.getPlayerList().getPlayer(id) instanceof ServerPlayer player)) {
                continue;
            }
            if (!(player.level() instanceof ServerLevel level)) {
                continue;
            }
            SweepDispatcher.spawnWaveAfterAttack(level, player, pending.snapshot, pending.energy, pending.damaged);
        }
    }

    private static final class Pending {

        /** 本次出手的目标数（含准心目标）。 */
        private final int targetCount;
        /** 出手开始时的伤害快照：完全空挥时用它生成波。 */
        private SweepDamage snapshot;
        /** 本次命中目标的真实单体伤害：{@link #beginHit} 与 {@link #endHit} 在同一调用栈内成对调用。 */
        private float lastSingleDamage;
        /** 已消耗的能量，单位为「一次完整单体伤害」。 */
        private double energy;
        /** 已成功命中的次数。 */
        private int hits;
        private final Set<UUID> damaged = new HashSet<>();

        private Pending(int targetCount, SweepDamage snapshot) {
            this.targetCount = targetCount;
            this.snapshot = snapshot;
        }
    }

    private SweepAttackTracker() {}
}
