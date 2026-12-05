package com.gam0zing.newnew_warlock_core.arena.client;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * 客户端入口：竞技场界面快捷键。
 */
public final class ArenaClient {

    private static final KeyMapping.Category CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(NewNewWarlockCore.MOD_ID, "arena"));

    public static final KeyMapping OPEN_ARENA = new KeyMapping(
        "key.newnew_warlock_core.arena",
        KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYBOARD,
        InputConstants.KEY_PERIOD,
        CATEGORY);

    private ArenaClient() {}

    @EventBusSubscriber(modid = NewNewWarlockCore.MOD_ID, value = Dist.CLIENT)
    public static final class ModEvents {

        private ModEvents() {}

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(OPEN_ARENA);
        }
    }

    @EventBusSubscriber(modid = NewNewWarlockCore.MOD_ID, value = Dist.CLIENT)
    public static final class GameEvents {

        private GameEvents() {}

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            while (OPEN_ARENA.consumeClick()) {
                Minecraft.getInstance().setScreenAndShow(new ArenaScreen());
            }
        }
    }
}
