package com.gam0zing.newnew_warlock_core.mob.skill.impl;

import java.util.List;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;
import com.gam0zing.newnew_warlock_core.arena.ArenaFightManager;
import com.gam0zing.newnew_warlock_core.mob.skill.CooldownMobSkill;
import com.gam0zing.newnew_warlock_core.share.EffectSources;
import com.gam0zing.newnew_warlock_core.share.ModMobEffects;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 衰竭：价值 40，冷却 10 秒。
 * <p>冷却完毕且锁定敌人（{@code Mob#getTarget()} 存活）时才释放：对自身周围 3.5×3.5 格内的生物
 * 随机施加【大出血】或【致命伤】，两者概率相等，效果等级等于技能等级。
 * 命中范围只包含已编入竞技场队伍的 Mob；无队伍的 Mob 仅在这一只正好是拥有者锁定的目标时才会中招，
 * 其余野生 Mob 与全部傀儡（雪 / 铁 / 铜）免疫，与自身同类的生物也跳过。
 * 释放瞬间在范围内铺一层红色药水云粒子作为视觉反馈。
 * 新增效果时直接往 {@link #EFFECTS} 里加一项即可。</p>
 */
public final class DecaySkill extends CooldownMobSkill {

    private static final int INTERVAL_TICKS = 200;
    private static final double AREA_RADIUS = 1.75D;
    private static final int FATAL_WOUND_DURATION_TICKS = 400;
    /** 药水云粒子的颜色：纯红。 */
    private static final int CLOUD_COLOR = 0xFF0000;
    private static final int CLOUD_PARTICLES = 48;

    /** 可随机施加的效果列表，按索引等概率抽取 */
    private static final List<EffectChoice> EFFECTS = List.of(
        new EffectChoice(ModMobEffects.HEMORRHAGE, 1),
        new EffectChoice(ModMobEffects.FATAL_WOUND, FATAL_WOUND_DURATION_TICKS));

    private record EffectChoice(DeferredHolder<MobEffect, MobEffect> effect, int duration) {}

    public DecaySkill() {
        super(Identifier.fromNamespaceAndPath(NewNewWarlockCore.MOD_ID, "decay"), 40.0F, INTERVAL_TICKS);
    }

    @Override
    public boolean getTrigger(LivingEntity self, int level) {
        if (!(self instanceof Mob mob)) {
            return false;
        }
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public void invoke(LivingEntity self, int level) {
        if (!(self.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        AABB area = self.getBoundingBox().inflate(AREA_RADIUS);
        spawnCloudParticles(serverLevel, area);
        for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target == self || !target.isAlive() || target.getType() == self.getType()) {
                continue;
            }
            // 只对已编入竞技场队伍的 Mob 生效；无队伍的 Mob 仅在被本技能拥有者锁定时才生效
            if (target instanceof Mob mob && ArenaFightManager.teamOf(mob) == 0 && !isLockedTarget(self, mob)) {
                continue;
            }
            // 傀儡（雪傀儡、铁傀儡、铜傀儡等）免疫
            if (target instanceof AbstractGolem) {
                continue;
            }
            EffectChoice choice = EFFECTS.get(self.getRandom().nextInt(EFFECTS.size()));
            EffectSources.apply(
                target,
                new MobEffectInstance(choice.effect(), choice.duration(), Math.max(0, level - 1)),
                self);
        }
    }

    /** {@return 该无队伍 Mob 是否正是衰竭拥有者当前锁定的目标} */
    private static boolean isLockedTarget(LivingEntity self, Mob target) {
        return self instanceof Mob owner && owner.getTarget() == target;
    }

    /** 在范围内撒一层红色药水云粒子。 */
    private static void spawnCloudParticles(ServerLevel level, AABB area) {
        level.sendParticles(
            ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, CLOUD_COLOR),
            area.getCenter().x, area.getCenter().y, area.getCenter().z,
            CLOUD_PARTICLES, area.getXsize() / 2.0D, area.getYsize() / 2.0D, area.getZsize() / 2.0D,
            0.0D);
    }

    @Override
    public void onCooldown(LivingEntity self, int level) {
        // 冷却期间不需要额外逻辑
    }
}
