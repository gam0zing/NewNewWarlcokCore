package com.gam0zing.newnew_warlock_core.combat.sweep;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * 一次出手的伤害快照。
 * <p>横扫之波不再预存「伤害值」，而是预存发射时的攻击状态，命中时才对每个目标单独求解伤害。
 * 这样剑的杀手附魔这类按目标类型加成的附魔不会在发射时就固化：</p>
 * <pre>
 * raw    = 攻击力属性
 * magic  = 蓄力比例 × (附魔后伤害 - raw)
 * base   = raw × (0.2 + 蓄力比例² × 0.8) + 物品自带的攻击加成
 * 单体伤害 = base + magic
 * </pre>
 * <p>公式与玩家真的用剑砍到该生物完全一致，只少了暴击（暴击不会触发横扫）。</p>
 *
 * @param weapon      发射时主手武器的副本：玩家随后换手或武器损坏都不影响波
 * @param attackPower 发射时的攻击力属性
 * @param chargeScale 发射时的蓄力比例
 */
public record SweepDamage(ItemStack weapon, float attackPower, float chargeScale) {

    /** 以玩家当前的主手与属性建立快照。 */
    public static SweepDamage capture(Player player) {
        return new SweepDamage(
            player.getWeaponItem().copy(),
            (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE),
            player.getAttackStrengthScale(0.5F));
    }

    /**
     * 对指定目标的单体伤害。
     * <p>附魔与物品加成都以实际目标结算，因此亡灵杀手这类按目标类型生效的附魔在命中时才生效。</p>
     */
    public float damage(ServerLevel level, Entity target, DamageSource source) {
        float raw = this.attackPower;
        float enchanted = EnchantmentHelper.modifyDamage(level, this.weapon, target, source, raw);
        float magicBoost = this.chargeScale * (enchanted - raw);
        float base = raw * (0.2F + this.chargeScale * this.chargeScale * 0.8F);
        base += this.weapon.getItem().getAttackDamageBonus(target, base, source);
        return base + magicBoost;
    }
}
