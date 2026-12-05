package com.gam0zing.newnew_warlock_core.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import com.gam0zing.newnew_warlock_core.arena.ArenaFightManager;

/**
 * 竞技场队伍保护（目标设置阶段）：同队生物不会把对方设为攻击目标。
 * <p>拦截 {@code Mob#setTarget} 的入口，因此无论目标来自原版 AI 目标选择还是外部代码，
 * 只要双方同队就会被直接丢弃。</p>
 */
@Mixin(Mob.class)
public abstract class MobArenaTeamTargetMixin {

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void newnew$skipTeammateTarget(@Nullable LivingEntity target, CallbackInfo callback) {
        if (target == null) {
            return;
        }
        Mob self = (Mob) (Object) this;
        if (ArenaFightManager.sameTeam(self, target)) {
            callback.cancel();
        }
    }
}
