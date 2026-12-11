package com.gam0zing.newnew_warlock_core.mob.skill.impl;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;
import com.gam0zing.newnew_warlock_core.mob.skill.CooldownMobSkill;
import com.gam0zing.newnew_warlock_core.share.EffectSources;
import com.gam0zing.newnew_warlock_core.share.ModMobEffects;

import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * 急速再生：价值 10，普通技能。
 * <p>每 10 秒给自己施加持续 5 秒的【持久治疗】（等级 = 技能等级 × 2）和【抗性提升 II】。</p>
 */
public final class RapidRegenerationSkill extends CooldownMobSkill {

    private static final int INTERVAL_TICKS = 200;
    private static final int EFFECT_DURATION_TICKS = 100;
    private static final int RESISTANCE_AMPLIFIER = 1;

    public RapidRegenerationSkill() {
        super(Identifier.fromNamespaceAndPath(NewNewWarlockCore.MOD_ID, "rapid_regeneration"), 10.0F,
            INTERVAL_TICKS);
    }

    @Override
    public boolean getTrigger(LivingEntity self, int level) {
        return true;
    }

    @Override
    public void invoke(LivingEntity self, int level) {
        // 以自身为来源施加：治疗结算时才会按来源走 healByLiving（治疗强度等规则）
        EffectSources.apply(self, new MobEffectInstance(
            ModMobEffects.PERSISTENT_HEALING, EFFECT_DURATION_TICKS, Math.max(0, level * 2 - 1)), self);
        self.addEffect(new MobEffectInstance(
            MobEffects.RESISTANCE, EFFECT_DURATION_TICKS, RESISTANCE_AMPLIFIER));
    }

    @Override
    public void onCooldown(LivingEntity self, int level) {
        // 冷却期间不需要额外逻辑
    }
}
