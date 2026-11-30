package com.gam0zing.newnew_warlock_core.mixin.neoorigins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.cyberday1.neoorigins.api.origin.ComponentCodecHelper;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * 起源与维度层的名称、描述同步到客户端时保留翻译键。
 * <p>{@code ComponentCodecHelper} 的编码侧是 {@code Component::getString}：服务端把可翻译文本
 * 解析成自己的语言（固定 en_us）后再发给客户端，客户端拿到的是纯文本，中文环境因此显示英文。
 * 技能名称走的是 {@code SyncOriginRegistryPayload.writeComponent}，翻译键不会丢失，所以显示正常。</p>
 * <p>这里把编码入口改成"可翻译文本取键、其余照旧"，客户端仍按自己的语言解析。</p>
 */
@Mixin(ComponentCodecHelper.class)
public abstract class NeoOriginsComponentKeyMixin {

    // 目标方法是 xmap 编码侧的合成方法，改名时跳过（require = 0），避免版本差异导致启动崩溃。
    @Inject(method = "lambda$static$0", at = @At("HEAD"), cancellable = true, require = 0)
    private static void newnew$keepTranslationKey(Component component, CallbackInfoReturnable<String> cir) {
        if (component.getSiblings().isEmpty()
            && component.getContents() instanceof TranslatableContents contents
            && contents.getArgs().length == 0) {
            cir.setReturnValue(contents.getKey());
        }
    }
}
