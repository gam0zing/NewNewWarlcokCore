package com.gam0zing.newnew_warlock_core.arena;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import com.gam0zing.newnew_warlock_core.arena.net.ArenaActionPayload;
import com.gam0zing.newnew_warlock_core.core.ModModule;

/**
 * 竞技场模块：注册操作包与服务端 tick 索敌。
 * <p>维度本身是数据包内容，不需要运行时注册。</p>
 */
public final class ArenaModule implements ModModule {

    public ArenaModule() {}

    @Override
    public String id() {
        return "arena";
    }

    @Override
    public int priority() {
        return 150;
    }

    @Override
    public void init(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(ArenaModule::registerPayloads);
        NeoForge.EVENT_BUS.addListener(ArenaFightManager::onServerTick);
        if (!FMLEnvironment.isProduction()) {
            // 开发期工具：每 tick 轮询工作目录下的请求文件，跑完会直接关闭服务器，正式包不注册
            NeoForge.EVENT_BUS.addListener(ArenaBenchmark::onServerTick);
            NeoForge.EVENT_BUS.addListener(SpawnWeightExport::onServerTick);
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(
            ArenaActionPayload.TYPE, ArenaActionPayload.STREAM_CODEC, ArenaFightManager::handle);
    }
}
