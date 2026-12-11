package com.gam0zing.newnew_warlock_core.share;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;

/**
 * 装备耐久的自有结算。
 * <p>原版把耐久附魔写在 {@code ItemStack#hurtAndBreak} 里：每级 50% 概率完全免伤。护甲每次受击只掉
 * 1 点耐久，这种「要么全免要么全扣」的判定在小额损耗上几乎等价于随机减半，方差极大。</p>
 * <p>这里改成按期望缩放的公式：</p>
 * <pre>
 * 浮点结果 = 原耐久损失 / (1 + 0.5 × 耐久附魔等级)
 * 最终结果 = 整数部分 + 小数部分按概率取 1
 * </pre>
 * <p>落账时跳过 {@code hurtAndBreak}（它会再套一次原版耐久附魔），但复刻它的其余流转：
 * 进度统计触发、写入损耗值、耐久归零时的物品损坏与 {@code onEquippedItemBroken} 回调。</p>
 */
public final class ArmorDurability {

    /** 原版护甲槽位顺序（与 {@code Player#hurtArmor} 一致）。 */
    private static final EquipmentSlot[] ARMOR_SLOTS = {
        EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    /**
     * 耐久附魔修饰后的实际扣减值。
     *
     * @param rawLoss          本该消耗的耐久值
     * @param unbreakingLevel  耐久附魔等级
     * @param random           随机源，用于小数部分概率取整
     */
    public static int modifiedLoss(double rawLoss, int unbreakingLevel, RandomSource random) {
        if (!(rawLoss > 0.0D)) {
            return 0;
        }
        double scaled = rawLoss / (1.0D + 0.5D * Math.max(0, unbreakingLevel));
        int whole = (int) scaled;
        double fraction = scaled - whole;
        if (fraction > 0.0D && random.nextDouble() < fraction) {
            whole++;
        }
        return whole;
    }

    /** {@return 物品上的耐久附魔等级} */
    public static int unbreakingLevel(ItemStack stack, ServerLevel level) {
        Registry<Enchantment> registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> holder = registry.getOrThrow(Enchantments.UNBREAKING);
        return EnchantmentHelper.getItemEnchantmentLevel(holder, stack);
    }

    /**
     * 把耐久损耗落到物品上。
     * <p>跳过 {@code ItemStack#hurtAndBreak}（它会在 {@code processDurabilityChange} 里再套一次原版
     * 耐久附魔），但保留它的其余流转：{@code Item#damageItem} 钩子、进度统计、写入损耗值，
     * 以及耐久归零时的损坏副本与 {@code onEquippedItemBroken} 回调。</p>
     * <p>不可破坏装备、无耐久装备与创造模式直接忽略；小数部分按概率取整后为 0 时同样不扣。</p>
     *
     * @param rawLoss 未经耐久附魔修饰的耐久损耗
     */
    public static void apply(ItemStack stack, LivingEntity owner, EquipmentSlot slot, double rawLoss) {
        if (!(rawLoss > 0.0D) || stack.isEmpty() || !stack.isDamageableItem()) {
            return;
        }
        if (owner.hasInfiniteMaterials() || !(owner.level() instanceof ServerLevel level)) {
            return;
        }
        int points = modifiedLoss(rawLoss, unbreakingLevel(stack, level), owner.getRandom());
        if (points <= 0) {
            return;
        }
        points = stack.getItem().damageItem(stack, points, owner, broken -> owner.onEquippedItemBroken(broken, slot));
        if (points <= 0) {
            return;
        }
        int damage = stack.getDamageValue() + points;
        if (owner instanceof ServerPlayer player) {
            CriteriaTriggers.ITEM_DURABILITY_CHANGED.trigger(player, stack, damage);
        }
        stack.setDamageValue(damage);
        if (stack.isBroken()) {
            ItemStack broken = stack.copy();
            stack.shrink(1);
            owner.onEquippedItemBroken(broken, slot);
        }
    }

    /**
     * 玩家护甲受击的耐久结算。
     * <p>复刻原版 {@code LivingEntity#hurtArmor} → {@code CommonHooks#onArmorHurt} 的骨架：
     * 每 4 点伤害扣 1 点耐久（至少 1），先按 {@code Equippable#damageOnHurt} 与伤害类型过滤，
     * 再重发 {@link ArmorHurtEvent}（可取消、可改数值），最后用 {@link #apply} 落账。</p>
     *
     * @param damage 本次护甲减免前的伤害
     */
    public static void hurtArmor(DamageSource source, Player player, float damage) {
        if (damage <= 0.0F) {
            return;
        }
        float rawLoss = Math.max(1.0F, damage / 4.0F);
        EnumMap<EquipmentSlot, ArmorHurtEvent.ArmorEntry> entries = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
            boolean hurtable = equippable != null && equippable.damageOnHurt()
                && stack.isDamageableItem() && stack.canBeHurtBy(source);
            entries.put(slot, new ArmorHurtEvent.ArmorEntry(stack, hurtable ? rawLoss : 0.0F));
        }

        ArmorHurtEvent event = NeoForge.EVENT_BUS.post(new ArmorHurtEvent(entries, player, source));
        if (event.isCanceled()) {
            return;
        }
        for (Map.Entry<EquipmentSlot, ArmorHurtEvent.ArmorEntry> entry : event.getArmorMap().entrySet()) {
            ArmorHurtEvent.ArmorEntry value = entry.getValue();
            apply(value.armorItemStack, player, entry.getKey(), value.newDamage);
        }
    }

    private ArmorDurability() {}
}
