package com.gam0zing.newnew_warlock_core.effect;

import com.gam0zing.newnew_warlock_core.core.ModModule;
import com.gam0zing.newnew_warlock_core.mixin.MobEffectAttributeAccess;
import com.gam0zing.newnew_warlock_core.share.ModMobEffects;
import com.gam0zing.newnew_warlock_core.share.MobEffectStackRegistry;
import com.gam0zing.newnew_warlock_core.share.UnstoppableMobEffect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 效果模块：状态效果的叠加与合并策略。
 */
public final class EffectModule implements ModModule {

    @Override
    public String id() {
        return "effect";
    }

    @Override
    public int priority() {
        return 20;
    }

    @Override
    public void init(IEventBus modEventBus, ModContainer modContainer) {
        removeMiningFatigueAttackSpeed();
        // 出血按“多来源、多等级、多时长”方式合并，因此注册为容器管理效果
        MobEffectStackRegistry.register(ModMobEffects.BLEEDING, BleedingEffectStack::new);
        // 致命伤同样按多份施加累加等级
        MobEffectStackRegistry.register(ModMobEffects.FATAL_WOUND, FatalWoundEffectStack::new);
        // 不可阻挡的击退抗性修饰符需要随效果结束/移除一起清理
        NeoForge.EVENT_BUS.addListener(UnstoppableMobEffect::onExpired);
        NeoForge.EVENT_BUS.addListener(UnstoppableMobEffect::onRemove);
    }

    /**
     * 移除挖掘疲劳的减攻速效果。
     * <p>原版注册 {@code MobEffects.MINING_FATIGUE} 时一并挂了
     * {@code ATTACK_SPEED × (-0.1, ADD_MULTIPLIED_TOTAL)}。这里在启动阶段把这条修饰从效果的属性模板里
     * 摘掉，之后无论谁获得挖掘疲劳，都只降低挖掘速度，不再影响攻速；
     * 急速等其它效果的正向攻速修饰不受影响。</p>
     */
    private static void removeMiningFatigueAttackSpeed() {
        MobEffect miningFatigue = MobEffects.MINING_FATIGUE.value();
        ((MobEffectAttributeAccess) miningFatigue).newnew$attributeModifiers().remove(Attributes.ATTACK_SPEED);
    }
}
