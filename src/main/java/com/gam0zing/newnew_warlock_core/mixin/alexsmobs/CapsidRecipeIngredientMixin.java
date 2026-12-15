package com.gam0zing.newnew_warlock_core.mixin.alexsmobs;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * 修复 Alex's Mobs 26.3 移植版衣壳体（Capsid）转化配方全部错乱的问题。
 * <p>移植版把旧版的 {@code Ingredient.fromJson(...)} 换成了
 * {@code Ingredient.CODEC.parse(JsonOps.INSTANCE, json).result()}。26.3 的 {@code Ingredient.CODEC} 基于
 * {@code HolderSet}，必须配合 {@code RegistryOps} 才能解析 {@code "item"} / {@code "tag"}，直接喂
 * {@code JsonOps} 只会得到 error，而 {@code DataResult.result()} 把错误静默丢弃，于是每条胶囊配方的
 * ingredients 都变成空列表。</p>
 * <p>而 {@code CapsidRecipe.matches(...)} 的实现是 {@code matched.size() >= ingredients.size()}，
 * 空列表对任何物品都返回 true，结果 {@code CapsidRecipeManager.getRecipeFor(...)} 永远返回列表里的第一条
 * （{@code mysterious_worm}），所有物品都会被转化成 Boss 召唤物，绯红孑孓也永远匹配不到自己的配方。</p>
 * <p>这里在解析处直接按 JSON 结构手工构造 {@link Ingredient}，绕开需要 registry 访问的 codec。</p>
 */
@Mixin(targets = "com.github.alexthe668.alexsmobs.misc.CapsidRecipe", remap = false)
public abstract class CapsidRecipeIngredientMixin {

    @Shadow
    public abstract NonNullList<Ingredient> getIngredients();

    @Redirect(
            method = "readIngredients",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/serialization/Codec;parse(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;"))
    private static DataResult<Ingredient> warlock$parseIngredient(Codec<?> codec, DynamicOps<?> ops, Object input) {
        if (input instanceof JsonElement element && element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("item")) {
                Identifier id = Identifier.tryParse(object.get("item").getAsString());
                if (id != null) {
                    return BuiltInRegistries.ITEM.getOptional(id)
                            .<DataResult<Ingredient>>map(item -> DataResult.success(Ingredient.of(item)))
                            .orElseGet(() -> DataResult.error(() -> "Unknown capsid ingredient item: " + id));
                }
            } else if (object.has("tag")) {
                Identifier id = Identifier.tryParse(object.get("tag").getAsString());
                if (id != null) {
                    TagKey<Item> tagKey = TagKey.create(Registries.ITEM, id);
                    // 标签数据在静态注册表上会延后绑定，这里优先拿注册表里的 Named 集（后续由标签加载填充），
                    // 拿不到时再退化为当前已解析出的物品列表。
                    Optional<HolderSet.Named<Item>> named = BuiltInRegistries.ITEM.getTags()
                            .filter(set -> set.key().equals(tagKey))
                            .findFirst();
                    if (named.isPresent()) {
                        return DataResult.success(Ingredient.of(named.get()));
                    }
                    List<Item> items = new ArrayList<>();
                    for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tagKey)) {
                        items.add(holder.value());
                    }
                    if (!items.isEmpty()) {
                        return DataResult.success(Ingredient.of(items.toArray(new Item[0])));
                    }
                }
            }
        }
        return DataResult.error(() -> "Unsupported capsid ingredient: " + input);
    }

    /**
     * 兜底：26.3 里静态注册表的标签会延后绑定，万一某条配方的标签在此刻还解析不出来，
     * 它的 ingredients 会是空列表。而原版 {@code matches} 用 {@code matched.size() >= ingredients.size()}
     * 判定，空列表会对任何物品返回 true，从而抢在正确配方前面。这里让空配方永不匹配。
     */
    @Inject(method = "matches", at = @At("HEAD"), cancellable = true)
    private void warlock$rejectEmptyRecipe(ItemStack[] stacks, CallbackInfoReturnable<Boolean> cir) {
        if (this.getIngredients().isEmpty()) {
            cir.setReturnValue(false);
        }
    }
}
