package com.gam0zing.newnew_warlock_core.mixin.alexscaves;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * 修复 Alex's Caves 26.3 移植版酸液里实体完全无法移动的问题。
 * <p>移植版仍使用旧签名 {@code move(FluidState, LivingEntity, Vec3, double)}，而 26.3 的 NeoForge
 * 只调用 {@code FluidType.move(LivingEntity, Vec3, double)}（默认实现返回 {@code false}）。
 * 调用链 {@code LivingEntity.travelInFluid} 里自定义流体处理返回 false 后，会退化到
 * {@code isInWater()}/{@code isInLava()} 分支，而酸液两者都不是，于是位移与重力都不被施加，
 * 生物和玩家在酸液里就像被冻住。</p>
 * <p>这里补上正确签名的方法并转调它原有的四参实现。</p>
 */
@Mixin(targets = "com.github.alexmodguy.alexscaves.neoforge.fluid.AcidFluidType", remap = false)
public abstract class AcidFluidTypeMoveMixin {

    @Shadow
    public abstract boolean move(FluidState fluidState, LivingEntity entity, Vec3 input, double gravity);

    public boolean move(LivingEntity entity, Vec3 input, double gravity) {
        return this.move(entity.level().getFluidState(entity.blockPosition()), entity, input, gravity);
    }
}
