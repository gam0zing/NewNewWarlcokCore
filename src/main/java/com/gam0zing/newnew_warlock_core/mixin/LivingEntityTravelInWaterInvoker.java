package com.gam0zing.newnew_warlock_core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 暴露 {@link LivingEntity#travelInWater}，供自定义流体的 {@code FluidType.move} 复用原版水体运动。
 */
@Mixin(LivingEntity.class)
public interface LivingEntityTravelInWaterInvoker {

    @Invoker("travelInWater")
    void newnew$travelInWater(Vec3 input, double baseGravity, boolean falling, double oldY);
}
