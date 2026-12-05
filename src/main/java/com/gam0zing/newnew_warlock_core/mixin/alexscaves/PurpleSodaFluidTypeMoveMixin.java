package com.gam0zing.newnew_warlock_core.mixin.alexscaves;

import org.spongepowered.asm.mixin.Mixin;

import com.gam0zing.newnew_warlock_core.mixin.LivingEntityTravelInWaterInvoker;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 修复 Alex's Caves 26.3 移植版紫色苏打水里实体无法移动的问题。
 * <p>{@code PurpleSodaFluidType} 完全没有覆盖 {@code FluidType.move(LivingEntity, Vec3, double)}，
 * 默认实现返回 {@code false}；{@code LivingEntity.travelInFluid} 随后退化到
 * {@code isInWater()}/{@code isInLava()} 分支，苏打水两者都不满足，位移与重力都不被施加。</p>
 * <p>这里补上覆盖，直接复用原版水体运动逻辑。</p>
 */
@Mixin(targets = "com.github.alexmodguy.alexscaves.neoforge.fluid.PurpleSodaFluidType", remap = false)
public abstract class PurpleSodaFluidTypeMoveMixin {

    public boolean move(LivingEntity entity, Vec3 input, double gravity) {
        boolean falling = entity.getDeltaMovement().y <= 0.0;
        ((LivingEntityTravelInWaterInvoker) entity).newnew$travelInWater(input, gravity, falling, entity.getY());
        return true;
    }
}
