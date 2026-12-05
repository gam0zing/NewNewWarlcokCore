package com.gam0zing.newnew_warlock_core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import com.gam0zing.newnew_warlock_core.arena.ArenaFightManager;

/**
 * 竞技场队伍保护（伤害管线）：同队生物之间的伤害在入口处直接拒绝。
 * <p>挂在 {@code LivingEntity#hurtServer} 的 HEAD，早于击杀归因、无敌帧与全部伤害事件，
 * 因此同队攻击既不扣血，也不会触发击退、药水、荆棘等后续效果。</p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityArenaTeamDamageMixin {

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void newnew$blockTeammateDamage(ServerLevel level, DamageSource source, float amount,
        CallbackInfoReturnable<Boolean> callback) {
        Entity attacker = source.getEntity();
        if (!(attacker instanceof LivingEntity living)) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        if (ArenaFightManager.sameTeam(self, living)) {
            callback.setReturnValue(false);
        }
    }
}
