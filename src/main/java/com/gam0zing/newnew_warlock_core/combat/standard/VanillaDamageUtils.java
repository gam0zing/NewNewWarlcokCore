package com.gam0zing.newnew_warlock_core.combat.standard;

import com.gam0zing.newnew_warlock_core.combat.spine.DamageContext;
import com.gam0zing.newnew_warlock_core.combat.spine.WarlockDamageHost;
import com.gam0zing.newnew_warlock_core.share.ArmorDurability;

import it.unimi.dsi.fastutil.doubles.DoubleDoubleImmutablePair;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.extensions.ILivingEntityExtension;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

/**
 * 原版伤害机制。
 * <p>这里放的是原版 {@code LivingEntity#hurtServer} / {@code actuallyHurt} / {@code knockback} 里
 * 与具体伤害类型无关的部分：护甲与附魔减伤、无敌帧、伤害吸收与扣血、击退位移。</p>
 * <p>处理器需要原版行为时显式调用这里的静态方法；需要按伤害类型区分时，在处理器的对应阶段里
 * 调用不同的工具方法或自行实现，而不是在工具类里加分支。</p>
 */
public final class VanillaDamageUtils {

    /** 受击无敌帧长度（刻）：命中后这段时间内只接受更高伤害 */
    public static final int IFRAME_TICKS = 10;

    /** 击退强度上限：防止极端伤害体积换算后产生超大位移 */
    public static final double MAX_KNOCKBACK_STRENGTH = 1024.0D;

    /** 伤害换算击退的强度系数：在原公式基础上降低 75% */
    public static final double DAMAGE_KNOCKBACK_SCALE = 0.25D;

    /** 挑飞击退的固定强度：最终位移向量的模长（再乘击退抗性修正） */
    public static final double LIFT_STRENGTH = 0.8D;

    /** 挑飞击退的上抬角（45°）对应的水平/垂直分量系数 */
    private static final double LIFT_HORIZONTAL = Math.cos(Math.toRadians(45.0D));
    private static final double LIFT_VERTICAL = Math.sin(Math.toRadians(45.0D));

    /** 标记：当前这次 {@code knockback} 调用来自挑飞结算，而不是其它来源 */
    private static final ThreadLocal<Boolean> LIFT_REQUEST = ThreadLocal.withInitial(() -> false);

    /** 插槽 A：原版没有与伤害类型无关的预处理。 */
    public static void prepare(DamageContext ctx) {
    }

    /**
     * 插槽 B：原版盾牌格挡（复刻 {@code LivingEntity#applyItemBlocking}）。
     * <p>判定顺序：举盾与 {@code BlocksAttacks} 组件 → 穿透箭 → 来源朝向 → {@code bypassed_by} 标签 →
     * 减伤结算 → {@code LivingShieldBlockEvent}。结果写回 {@link DamageContainer} 与上下文。</p>
     * <p>近战格挡后还会走原版 {@code blockUsingItem}（玩家进入盾牌禁用冷却、攻击者被击退）。</p>
     */
    public static void onShieldBlock(DamageContext ctx) {
        DamageContainer container = ctx.getContainer();
        float damage = container.getNewDamage();
        if (damage <= 0.0F) {
            return;
        }
        LivingEntity self = ctx.getTarget();
        ItemStack blockingWith = self.getItemBlockingWith();
        if (blockingWith == null) {
            return;
        }
        BlocksAttacks blocksAttacks = blockingWith.get(DataComponents.BLOCKS_ATTACKS);
        if (blocksAttacks == null) {
            return;
        }
        DamageSource source = ctx.getSource();
        // 穿透箭无视盾牌
        if (source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0) {
            return;
        }

        // 朝向：只挡水平 ±90°；无来源位置（如环境伤害）按原版视为正后方，不挡
        Vec3 sourcePosition = source.getSourcePosition();
        double angle;
        if (sourcePosition != null) {
            Vec3 view = self.calculateViewVector(0.0F, self.getYHeadRot());
            Vec3 toSource = sourcePosition.subtract(self.position());
            toSource = new Vec3(toSource.x, 0.0D, toSource.z).normalize();
            angle = Math.acos(toSource.dot(view));
        } else {
            angle = Math.PI;
        }

        float damageBlocked = blocksAttacks.resolveBlockedDamage(source, damage, angle);
        boolean originalBlocked = !blocksAttacks.bypassedBy()
                .map(tag -> tag.contains(source.typeHolder()))
                .orElse(false);
        LivingShieldBlockEvent shieldEvent =
                CommonHooks.onDamageBlock(self, container, damageBlocked, originalBlocked);
        if (!shieldEvent.getBlocked()) {
            return;
        }

        // 事件结果必须在写回容器之前读取：getBlockedDamage 依赖容器当前未扣除的伤害
        float blocked = shieldEvent.getBlockedDamage();
        float shieldDamage = shieldEvent.shieldDamage();
        container.setBlockedDamage(shieldEvent);
        ctx.setBlockedDamage(blocked);
        ctx.setShieldDamage(shieldDamage);
        ctx.setShieldBlocked(true);
        ctx.setShieldFullyBlocked(container.getNewDamage() <= 0.0F);
        // 原版在 hurtServer 开头就捕获了 useItem，表现阶段即便已停止举盾也仍用它播格挡音
        ctx.setShieldItem(blockingWith);

        // 原版近战格挡表现：非弹射物且直接攻击者是生物
        if (blocked > 0.0F && !source.is(DamageTypeTags.IS_PROJECTILE)
                && source.getDirectEntity() instanceof LivingEntity attacker) {
            ((WarlockDamageHost) self).newnew$blockUsingItem(attacker, source, damage, blocked >= damage);
        }
    }

    /** 插槽 B2：原版盾牌耐久（按 {@code BlocksAttacks} 的阈值规则扣除）。 */
    public static void onShieldDurability(DamageContext ctx) {
        if (!ctx.isShieldBlocked() || ctx.getBlockedDamage() <= 0.0F) {
            return;
        }
        ((WarlockDamageHost) ctx.getTarget()).newnew$hurtShield(ctx.getBlockedDamage());
    }

    /**
     * 插槽 C：原版减伤链路——护甲 + 韧性 → 保护附魔 / 抗性提升。
     * <p>护甲耐久由插槽 E 单独结算，所以这里只取原版减伤公式 {@code CombatRules#getDamageAfterAbsorb}，
     * 不再走会把耐久一起扣掉的 {@code getDamageAfterArmorAbsorb}。</p>
     */
    public static float calculate(DamageContext ctx, float damage) {
        LivingEntity target = ctx.getTarget();
        DamageSource source = ctx.getSource();
        float afterArmor = damage;
        if (!source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            afterArmor = CombatRules.getDamageAfterAbsorb(target, damage, source,
                (float) target.getArmorValue(), (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        }
        return host(ctx).newnew$getDamageAfterMagicAbsorb(source, afterArmor);
    }

    /**
     * 插槽 D：原版无敌帧。
     * <p>命中后 {@link #IFRAME_TICKS} 刻内只接受更高伤害：更高的伤害会被 {@code INVULNERABILITY} 减免一部分，
     * 更低或相等的伤害直接丢弃。状态存放在受击实体上（骨架宿主接口），因此同一生物的所有伤害共享同一窗口。</p>
     *
     * @return {@code true} 继续落地；{@code false} 丢弃本次伤害
     */
    public static boolean onGate(DamageContext ctx) {
        LivingEntity target = ctx.getTarget();
        DamageSource source = ctx.getSource();
        WarlockDamageHost host = host(ctx);

        float amount = Math.max(0.0F, ctx.getDamageAfterMain());
        long elapsed = target.level().getGameTime() - host.newnew$getLastHitGameTime();
        ctx.setTicksSinceLastHit(elapsed);

        if (elapsed < IFRAME_TICKS && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            float previous = host.newnew$getLastHurt();
            if (amount <= previous) {
                ctx.setApplied(false);
                return false;
            }
            ctx.getContainer().setReduction(DamageContainer.Reduction.INVULNERABILITY, previous);
            host.newnew$setLastHurt(amount);
            ctx.setApplied(false);
            return true;
        }

        host.newnew$setLastHurt(amount);
        host.newnew$setLastHitGameTime(target.level().getGameTime());
        ctx.setApplied(true);
        return true;
    }

    /**
     * 插槽 E：原版护甲耐久。
     * <p>原版只给玩家扣护甲耐久（{@code LivingEntity#hurtArmor} 在生物本体上是空实现），因此这里同样只处理
     * 玩家，减伤前伤害取 {@link DamageContext#getDamageBeforeMain()}。耐久附魔的修饰改为自有公式，
     * 见 {@link ArmorDurability}。</p>
     */
    public static void onArmorDurability(DamageContext ctx) {
        if (ctx.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
            return;
        }
        if (!(ctx.getTarget() instanceof Player player)) {
            return;
        }
        ArmorDurability.hurtArmor(ctx.getSource(), player, ctx.getDamageBeforeMain());
    }

    /**
     * 插槽 F：原版落地——伤害吸收、扣血、战斗记录与受击回调。
     * <p>击退、受击效果等与伤害类型相关的后续行为由处理器在调用本方法之后自行处理。</p>
     *
     * @return 实际从生命值中扣除的伤害（不含伤害吸收承担的部分）
     */
    public static float apply(DamageContext ctx, float damage) {
        LivingEntity target = ctx.getTarget();
        DamageContainer container = ctx.getContainer();

        float remaining = Math.max(0.0F, damage);

        // 伤害吸收
        float absorbed = 0.0F;
        if (remaining > 0.0F && target.getAbsorptionAmount() > 0.0F) {
            absorbed = Math.min(remaining, target.getAbsorptionAmount());
            container.setReduction(DamageContainer.Reduction.ABSORPTION, absorbed);
            target.setAbsorptionAmount(target.getAbsorptionAmount() - absorbed);
            remaining -= absorbed;
        }
        ctx.setAbsorbedDamage(absorbed);

        if (remaining <= 0.0F) {
            return 0.0F;
        }

        // 扣血与战斗记录
        float healthBefore = target.getHealth();
        target.getCombatTracker().recordDamage(ctx.getSource(), remaining);
        target.setHealth(healthBefore - remaining);
        target.gameEvent(GameEvent.ENTITY_DAMAGE);
        ((ILivingEntityExtension) target).onDamageTaken(container);
        return remaining;
    }

    /**
     * 插槽 F（位移部分）：按 26.3 原版 {@code LivingEntity#knockback} 的位移规则推动目标。
     * <p>调用方已经重发过 {@code LivingKnockBackEvent} 并判断了取消，这里拿到的是最终强度。</p>
     * <p>击退强度按目标的 AABB 体积缩放：体积越大的生物越难被击退。
     * （后续 Body 侧的重量数值成熟后，体积将替换为身体重量。）</p>
     * <p>最终强度受 {@link #MAX_KNOCKBACK_STRENGTH} 限制，避免极端伤害造成超大位移。</p>
     */
    public static void handleKnockback(LivingEntity target, LivingKnockBackEvent event) {
        double strength = event.getStrength() * (1.0D - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (strength <= 0.0D) {
            return;
        }
        strength /= boundingBoxVolume(target);
        // 强度限制在 [0, MAX]：负值（例如抗性超过 1 的模组配置）不写入位移
        strength = Math.max(0.0D, Math.min(strength, MAX_KNOCKBACK_STRENGTH));
        if (strength <= 0.0D) {
            return;
        }
        double x = event.getRatioX();
        double z = event.getRatioZ();
        while (x * x + z * z < 1.0E-5F) {
            x = (target.getRandom().nextDouble() - target.getRandom().nextDouble()) * 0.01D;
            z = (target.getRandom().nextDouble() - target.getRandom().nextDouble()) * 0.01D;
        }
        target.needsSync = true;
        Vec3 movement = target.getDeltaMovement();
        Vec3 push = new Vec3(x, 0.0D, z).normalize().scale(strength);
        target.setDeltaMovement(
            movement.x / 2.0D - push.x,
            target.onGround() ? Math.min(0.4D, movement.y / 2.0D + strength) : movement.y,
            movement.z / 2.0D - push.z);
    }

    /** {@return 目标 AABB 的体积；作为击退重量的临时近似，防 0 兜底} */
    public static double boundingBoxVolume(LivingEntity entity) {
        var box = entity.getBoundingBox();
        return Math.max(1.0E-6D, box.getXsize() * box.getYsize() * box.getZsize());
    }

    /**
     * 插槽 F2（物理基础击退）：以 26.3 {@code LivingEntity#dealDefaultKnockback} 为骨架，
     * 强度改为随伤害递增的 {@code sqrt(伤害 / 10)}。
     * <p>原版这段逻辑挂在 {@code hurtServer} 的收尾处，伤害被管线接管后不会执行，
     * 所以普通攻击没有任何击退；疾跑攻击的额外 0.5 是 {@code Player#attack} 在 {@code hurtServer}
     * 之外单独加的，因此仍然生效。</p>
     * <p>方向：弹射物用它自己的水平受击击退方向，其余伤害用来源位置；
     * 强度为 {@code sqrt(伤害 / 10) × DAMAGE_KNOCKBACK_SCALE}，伤害越高击退越强，0 伤害时无击退。
     * 是否击退由 {@code NO_KNOCKBACK} 标签与是否被完全格挡决定，与原版一致。
     * 伤害类型层面的限制（例如“仅物理伤害产生击退”）由调用方在 {@code applyKnockback} 里判断。</p>
     */
    public static void dealDefaultKnockback(DamageContext ctx, float dealtDamage) {
        DamageSource source = ctx.getSource();
        if (source.is(DamageTypeTags.NO_KNOCKBACK) || ctx.isShieldFullyBlocked()) {
            return;
        }

        LivingEntity target = ctx.getTarget();
        double xd = 0.0D;
        double zd = 0.0D;
        if (source.getDirectEntity() instanceof Projectile projectile) {
            DoubleDoubleImmutablePair direction =
                projectile.calculateHorizontalHurtKnockbackDirection(target, source);
            xd = -direction.leftDouble();
            zd = -direction.rightDouble();
        } else if (source.getSourcePosition() != null) {
            xd = source.getSourcePosition().x() - target.getX();
            zd = source.getSourcePosition().z() - target.getZ();
        }
        float strength = (float) (Math.sqrt(Math.max(0.0F, dealtDamage) / 10.0D) * DAMAGE_KNOCKBACK_SCALE);
        target.knockback(strength, xd, zd, source, dealtDamage);
    }

    /** {@return 当前 {@code knockback} 调用是否来自 {@link #dealLiftKnockback}} */
    public static boolean isLiftRequest() {
        return LIFT_REQUEST.get();
    }

    /**
     * 插槽 F2（挑飞）：使用固定强度 {@link #LIFT_STRENGTH}，委托给 {@link #handleLiftKnockback}
     * 施加斜上 45° 的位移，与伤害高低无关。
     * <p>同时在目标位置播放武器 {@code KINETIC_WEAPON} 组件自带的命中音效（原版矛冲锋命中音）。</p>
     */
    public static void dealLiftKnockback(DamageContext ctx, float dealtDamage) {
        DamageSource source = ctx.getSource();
        if (source.is(DamageTypeTags.NO_KNOCKBACK) || ctx.isShieldFullyBlocked()) {
            return;
        }

        LivingEntity target = ctx.getTarget();
        double xd = 0.0D;
        double zd = 0.0D;
        if (source.getDirectEntity() instanceof Projectile projectile) {
            DoubleDoubleImmutablePair direction =
                projectile.calculateHorizontalHurtKnockbackDirection(target, source);
            xd = -direction.leftDouble();
            zd = -direction.rightDouble();
        } else if (source.getSourcePosition() != null) {
            xd = source.getSourcePosition().x() - target.getX();
            zd = source.getSourcePosition().z() - target.getZ();
        } else if (ctx.getAttacker() != null) {
            xd = ctx.getAttacker().getX() - target.getX();
            zd = ctx.getAttacker().getZ() - target.getZ();
        }

        LIFT_REQUEST.set(true);
        try {
            target.knockback((float) LIFT_STRENGTH, xd, zd, source, dealtDamage);
        } finally {
            LIFT_REQUEST.set(false);
        }

        if (dealtDamage > 0.0F) {
            playLiftHitSound(ctx, target);
        }
    }

    /** 在目标位置播放攻击武器 {@code KINETIC_WEAPON} 组件自带的命中音效。 */
    private static void playLiftHitSound(DamageContext ctx, LivingEntity target) {
        LivingEntity attacker = ctx.getAttacker();
        if (attacker == null) {
            return;
        }
        ItemStack weapon = attacker.getWeaponItem();
        KineticWeapon kinetic = weapon.get(DataComponents.KINETIC_WEAPON);
        if (kinetic == null) {
            return;
        }
        kinetic.hitSound().ifPresent(holder -> target.level().playSound(
            null, target.getX(), target.getY(), target.getZ(), holder.value(), SoundSource.PLAYERS, 1.0F, 1.0F));
    }

    /**
     * 挑飞位移：强度就是事件强度（固定 {@link #LIFT_STRENGTH}）再乘击退抗性，按 45° 拆成水平与垂直分量。
     * <p>垂直分量直接叠加到当前垂直速度，不套原版 0.4 上限。</p>
     */
    public static void handleLiftKnockback(LivingEntity target, LivingKnockBackEvent event) {
        double strength = event.getStrength()
            * (1.0D - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (strength <= 0.0D) {
            return;
        }
        strength = Math.max(0.0D, Math.min(strength, MAX_KNOCKBACK_STRENGTH));
        if (strength <= 0.0D) {
            return;
        }

        double x = event.getRatioX();
        double z = event.getRatioZ();
        while (x * x + z * z < 1.0E-5F) {
            x = (target.getRandom().nextDouble() - target.getRandom().nextDouble()) * 0.01D;
            z = (target.getRandom().nextDouble() - target.getRandom().nextDouble()) * 0.01D;
        }

        double horizontal = strength * LIFT_HORIZONTAL;
        double vertical = strength * LIFT_VERTICAL;
        target.needsSync = true;
        Vec3 movement = target.getDeltaMovement();
        Vec3 push = new Vec3(x, 0.0D, z).normalize().scale(horizontal);
        target.setDeltaMovement(
            movement.x / 2.0D - push.x,
            movement.y / 2.0D + vertical,
            movement.z / 2.0D - push.z);
    }

    /**
     * 插槽 G（表现）：原版受击方向指示（{@code LivingEntity#indicateDamage}）。
     * <p>玩家会收到 {@code ClientboundHurtAnimationPacket}，客户端据此播放受击动画并显示方向箭头；
     * 其他生物的原版实现为空。</p>
     * <p>触发条件与原版 {@code dealDefaultKnockback} 内的调用一致：伤害带 {@code NO_KNOCKBACK}、
     * 被完全格挡、或发生了格挡（{@code blocked}）时都不发。</p>
     */
    public static void indicateDamage(DamageContext ctx) {
        DamageSource source = ctx.getSource();
        if (source.is(DamageTypeTags.NO_KNOCKBACK) || ctx.isShieldFullyBlocked()) {
            return;
        }
        if (ctx.isShieldBlocked() && ctx.getBlockedDamage() > 0.0F) {
            return;
        }

        LivingEntity target = ctx.getTarget();
        double xd = 0.0D;
        double zd = 0.0D;
        if (source.getDirectEntity() instanceof Projectile projectile) {
            DoubleDoubleImmutablePair direction =
                projectile.calculateHorizontalHurtKnockbackDirection(target, source);
            xd = -direction.leftDouble();
            zd = -direction.rightDouble();
        } else if (source.getSourcePosition() != null) {
            xd = source.getSourcePosition().x() - target.getX();
            zd = source.getSourcePosition().z() - target.getZ();
        }
        target.indicateDamage(xd, zd);
    }

    private static WarlockDamageHost host(DamageContext ctx) {
        return (WarlockDamageHost) ctx.getTarget();
    }

    private VanillaDamageUtils() {}
}
