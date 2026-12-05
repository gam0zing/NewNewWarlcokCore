package com.gam0zing.newnew_warlock_core.arena;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;

/**
 * 开发期工具：把所有生态里注册的刷怪权重汇总成一份表。
 * <p>只在工作目录下存在 {@code spawn_weight_export.json} 时执行，写完
 * {@code spawn_weights.json} 后关闭服务器。按生物汇总最小/最大权重与出现的生态数量，
 * 用于给稀有度列区分"常规刷新 / 稀有刷新"。</p>
 */
public final class SpawnWeightExport {

    private static final Path REQUEST_FILE = Path.of("spawn_weight_export.json");
    private static final Path OUTPUT_FILE = Path.of("spawn_weights.json");

    private static boolean done;

    private SpawnWeightExport() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (done || !Files.exists(REQUEST_FILE)) {
            return;
        }
        done = true;
        MinecraftServer server = event.getServer();
        try {
            Files.deleteIfExists(REQUEST_FILE);
        } catch (IOException exception) {
            NewNewWarlockCore.LOGGER.warn("[spawn] 无法删除请求文件", exception);
        }
        export(server);
        server.halt(false);
    }

    private static void export(MinecraftServer server) {
        TreeMap<String, int[]> weights = new TreeMap<>();
        TreeMap<String, Set<String>> biomes = new TreeMap<>();
        server.registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(reference -> {
            String biome = reference.key().identifier().toString();
            var attributes = reference.value().modifiableBiomeInfo().get().attributes();
            MobSpawnSettings settings = attributes.applyModifier(
                EnvironmentAttributes.NATURAL_MOB_SPAWNS, EnvironmentAttributes.NATURAL_MOB_SPAWNS.defaultValue());
            if (settings == null) {
                return;
            }
            for (MobCategory category : MobCategory.values()) {
                for (var weighted : settings.getMobsToSpawn(category).unwrap()) {
                    Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(weighted.value().type());
                    if (id == null) {
                        continue;
                    }
                    int weight = weighted.weight();
                    String key = id.toString();
                    int[] range = weights.computeIfAbsent(key, ignored -> new int[] {Integer.MAX_VALUE, 0});
                    range[0] = Math.min(range[0], weight);
                    range[1] = Math.max(range[1], weight);
                    biomes.computeIfAbsent(key, ignored -> new TreeSet<>()).add(biome);
                }
            }
        });
        JsonObject output = new JsonObject();
        for (var entry : weights.entrySet()) {
            JsonObject record = new JsonObject();
            record.addProperty("minWeight", entry.getValue()[0]);
            record.addProperty("maxWeight", entry.getValue()[1]);
            record.addProperty("biomes", biomes.getOrDefault(entry.getKey(), Set.of()).size());
            output.add(entry.getKey(), record);
        }
        try {
            Files.writeString(OUTPUT_FILE,
                new GsonBuilder().setPrettyPrinting().create().toJson(output), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            NewNewWarlockCore.LOGGER.error("[spawn] 写入权重失败", exception);
        }
        NewNewWarlockCore.LOGGER.info("[spawn] 导出 {} 种生物的生成权重到 {}",
            weights.size(), OUTPUT_FILE.toAbsolutePath());
    }
}
