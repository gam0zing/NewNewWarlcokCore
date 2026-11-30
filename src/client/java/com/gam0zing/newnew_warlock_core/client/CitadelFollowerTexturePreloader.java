package com.gam0zing.newnew_warlock_core.client;

import java.util.List;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 预加载 Citadel 赞助者追随者（{@code citadel} 类型，空间站模型）用到的贴图。
 * <p>Citadel 1.1.0 在 {@code ClientProxy.playerRender(RenderPlayerEvent.Pre)} 里才第一次准备这些
 * RenderType，而该回调处于实体提交阶段、渲染 pass 已经打开。26.3 的新渲染管线不允许在 pass 内写纹理，
 * 首次惰性加载会抛 {@code IllegalStateException: Close the existing render pass before performing
 * additional commands} 并崩溃。开发环境默认用户名 {@code Dev} 恰好命中 Citadel 内置赞助者名单，
 * 因此每次进世界渲染玩家模型都会踩到。</p>
 * <p>这里在客户端 tick（渲染帧之外）提前完成首次上传，之后 {@code endBatch()} 只会命中已加载的纹理。</p>
 */
@EventBusSubscriber(modid = NewNewWarlockCore.MOD_ID, value = Dist.CLIENT)
public final class CitadelFollowerTexturePreloader {

    private static final String CITADEL_MOD_ID = "citadel";

    private static final boolean CITADEL_LOADED = ModList.get().isLoaded(CITADEL_MOD_ID);

    private static final List<Identifier> PATREON_TEXTURES = List.of(
        Identifier.fromNamespaceAndPath(CITADEL_MOD_ID, "textures/patreon/citadel_model.png"),
        Identifier.fromNamespaceAndPath(CITADEL_MOD_ID, "textures/patreon/citadel_model_glow.png"));

    private CitadelFollowerTexturePreloader() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!CITADEL_LOADED) {
            return;
        }
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        for (Identifier texture : PATREON_TEXTURES) {
            // 已注册时只是读一次表；只有未加载过才会真正上传。
            textures.getTexture(texture);
        }
    }
}
