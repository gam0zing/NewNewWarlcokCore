package com.gam0zing.newnew_warlock_core.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;

/**
 * 暴露状态效果自带的属性修饰模板。
 * <p>原版把「效果 → 属性修饰」存在 private 的 {@code attributeModifiers} 里，施加与移除效果时逐条
 * 写入实体属性。要从源头摘掉某条原版修饰（如挖掘疲劳的减攻速），只能先拿到这张表。</p>
 */
@Mixin(MobEffect.class)
public interface MobEffectAttributeAccess {

    @Accessor("attributeModifiers")
    Map<Holder<Attribute>, MobEffect.AttributeTemplate> newnew$attributeModifiers();
}
