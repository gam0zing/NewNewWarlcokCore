package com.gam0zing.newnew_warlock_core.share;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 持久治疗：持续效果，每 {@link #INTERVAL_TICKS} 游戏刻（1 秒）回复一次生命。
 * <p>与 {@code minecraft:regeneration} 的区别：不按生命值上限决定频率，固定每秒结算一次，
 * 且每次回复量随等级线性增长，为 {@code 0.5 × 等级} 点生命。</p>
 * <p>治疗统一走 {@link LivingEntity#heal(float)} 入口：效果结算期间当前实例已被压入
 * {@link EffectSources}，{@code LivingEntityHealingMixin} 会据此把治疗按效果来源路由到
 * {@code healByLiving}，从而应用治疗强度、受到治疗倍率等来源相关规则。</p>
 */
public class PersistentHealingMobEffect extends MobEffect {

    /** 结算间隔：每 20 游戏刻（1 秒）一次 */
    public static final int INTERVAL_TICKS = 20;
    /** 每级每次的治疗量 */
    public static final float HEAL_PER_LEVEL = 0.5F;

    public PersistentHealingMobEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % INTERVAL_TICKS == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        entity.heal(HEAL_PER_LEVEL * (amplifier + 1));
        return true;
    }
}
