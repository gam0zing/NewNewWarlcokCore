package com.gam0zing.newnew_warlock_core.arena;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 强度基准测试：阶梯式晋级赛。
 * <p>每只被测生物的流程：僵尸（决定是不是能打）→ 持白板金剑的僵尸猪灵 → 末影人 →
 * 两只猪灵蛮兵车轮 → 监守者 1v1 打掉 200 血。每一级最多打 3 次，取最好成绩，
 * 通过就进入下一级，连续失败即止步。</p>
 * <p>只有工作目录下存在 {@code arena_benchmark_request.json} 时才启动，读完立即删除；
 * 结果写到 {@code arena_benchmark_result.json}，全部结束关闭服务器。</p>
 */
public final class ArenaBenchmark {

    private static final Path REQUEST_FILE = Path.of("arena_benchmark_request.json");
    private static final Path RESULT_FILE = Path.of("arena_benchmark_result.json");

    private static final int LANES = 16;
    private static final int LANE_SPACING = 40;
    private static final int SUBJECT_Z = 0;
    private static final int ENEMY_Z = 6;
    private static final int SETTLE_TICKS = 20;
    private static final int APPROACH_TICKS = 60;
    private static final double LEASH_SQR = 144.0D;
    private static final int MAX_ATTEMPTS = 3;
    private static final int WARDEN_DAMAGE_TARGET = 200;

    private static final float TICK_RATE = 200.0F;
    private static final int GLOBAL_TICK_LIMIT = 1_500_000;

    private static boolean started;
    private static boolean finished;
    private static ServerLevel arena;
    private static int startTick;

    private static final List<JsonObject> subjects = new ArrayList<>();
    private static final List<JsonObject> results = new ArrayList<>();
    private static final List<Lane> lanes = new ArrayList<>();
    private static int nextSubject;

    private ArenaBenchmark() {}

    private enum Phase {
        ZOMBIE, PIGLIN, PIGLIN_TRIO, BRUTE, WARDEN;

        @Nullable
        Phase next() {
            Phase[] values = values();
            int index = ordinal() + 1;
            return index < values.length ? values[index] : null;
        }

        int timeoutTicks() {
            return switch (this) {
                case ZOMBIE -> 900;
                case PIGLIN, PIGLIN_TRIO, BRUTE -> 1200;
                case WARDEN -> 800;
            };
        }

        /** 本阶段要连续解决的敌人数量 */
        int requiredEnemies() {
            return switch (this) {
                case PIGLIN_TRIO -> 3;
                case BRUTE -> 3;
                default -> 1;
            };
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (finished) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (!started) {
            if (Files.exists(REQUEST_FILE)) {
                start(server);
            }
            return;
        }
        if (arena == null) {
            return;
        }
        if (server.getTickCount() - startTick > GLOBAL_TICK_LIMIT) {
            for (Lane lane : lanes) {
                if (!lane.done) {
                    complete(lane, "global_timeout");
                }
            }
            finish(server);
            return;
        }
        for (Lane lane : lanes) {
            if (lane.done && nextSubject < subjects.size()) {
                prepare(lane);
            }
            tickLane(server, lane);
        }
        if (lanes.stream().allMatch(lane -> lane.done || lane.entry == null)
            && nextSubject >= subjects.size()) {
            finish(server);
        }
    }

    // ---- 启停 ----

    private static void start(MinecraftServer server) {
        JsonArray request;
        try {
            request = JsonParser.parseString(Files.readString(REQUEST_FILE, StandardCharsets.UTF_8))
                .getAsJsonArray();
        } catch (IOException | RuntimeException exception) {
            NewNewWarlockCore.LOGGER.error("[benchmark] 读取请求失败", exception);
            finished = true;
            return;
        }
        for (var element : request) {
            if (element.isJsonObject()) {
                subjects.add(element.getAsJsonObject());
            }
        }
        try {
            Files.deleteIfExists(REQUEST_FILE);
        } catch (IOException exception) {
            NewNewWarlockCore.LOGGER.warn("[benchmark] 无法删除请求文件", exception);
        }
        ServerLevel level = server.getLevel(ArenaDimension.LEVEL);
        if (level == null) {
            NewNewWarlockCore.LOGGER.error("[benchmark] 竞技场维度不存在");
            finished = true;
            return;
        }
        arena = level;
        server.setDifficulty(Difficulty.NORMAL, true);
        server.tickRateManager().setTickRate(TICK_RATE);
        startTick = server.getTickCount();
        int maxChunkX = ((LANES - 1) * LANE_SPACING) >> 4;
        for (int chunkX = -2; chunkX <= maxChunkX + 2; chunkX++) {
            for (int chunkZ = -2; chunkZ <= 2; chunkZ++) {
                arena.setChunkForced(chunkX, chunkZ, true);
            }
        }
        for (int index = 0; index < LANES; index++) {
            Lane lane = new Lane(index * LANE_SPACING);
            lanes.add(lane);
            prepare(lane);
        }
        started = true;
        NewNewWarlockCore.LOGGER.info("[benchmark] 开始测试 {} 只生物，{} 条擂台", subjects.size(), LANES);
    }

    private static void finish(MinecraftServer server) {
        finished = true;
        writeResults();
        int maxChunkX = ((LANES - 1) * LANE_SPACING) >> 4;
        for (int chunkX = -2; chunkX <= maxChunkX + 2; chunkX++) {
            for (int chunkZ = -2; chunkZ <= 2; chunkZ++) {
                arena.setChunkForced(chunkX, chunkZ, false);
            }
        }
        NewNewWarlockCore.LOGGER.info("[benchmark] 测试结束，结果写入 {}", RESULT_FILE.toAbsolutePath());
        server.halt(false);
    }

    private static void writeResults() {
        JsonArray array = new JsonArray();
        results.forEach(array::add);
        try {
            Files.writeString(RESULT_FILE, new GsonBuilder().setPrettyPrinting().create().toJson(array),
                StandardCharsets.UTF_8);
        } catch (IOException exception) {
            NewNewWarlockCore.LOGGER.error("[benchmark] 写入结果失败", exception);
        }
    }

    // ---- 擂台 ----

    private static void prepare(Lane lane) {
        if (nextSubject >= subjects.size()) {
            return;
        }
        discardAll(lane);
        lane.entry = subjects.get(nextSubject++);
        lane.phase = Phase.ZOMBIE;
        lane.attempts = 1;
        lane.zombieKills = 0;
        lane.zombieDamaged = false;
        lane.bossBar = false;
        lane.passedPiglin = false;
        lane.passedPiglinTrio = false;
        lane.passedBrutes = false;
        lane.passedWarden = false;
        lane.wardenDamage = 0.0F;
        lane.wardenTicks = 0;
        lane.wardenMinHp = Float.MAX_VALUE;
        lane.maxHealth = 0.0F;
        lane.enemyIndex = 0;
        lane.error = null;
        lane.done = false;
        lane.subject = null;
        lane.enemies.clear();
    }

    private static void tickLane(MinecraftServer server, Lane lane) {
        if (lane.done || lane.entry == null) {
            return;
        }
        if (lane.subject == null) {
            startAttempt(server, lane);
            return;
        }
        int now = server.getTickCount();
        Mob subject = lane.subject;
        if (!subject.isAlive()) {
            failAttempt(server, lane);
            return;
        }
        Mob enemy = firstAlive(lane.enemies);
        if (enemy != null) {
            enemy.setTarget(subject);
            if (now - lane.phaseStart > APPROACH_TICKS
                && subject.getY() >= ArenaDimension.FLOOR_Y - 0.5D
                && enemy.distanceToSqr(subject) > LEASH_SQR) {
                // 允许风筝，但不允许靠飞走/传送彻底躲开
                var position = subject.position();
                enemy.snapTo(position.x + 1.5D, position.y, position.z + 1.5D, enemy.getYRot(), 0.0F);
                enemy.setDeltaMovement(0.0D, 0.0D, 0.0D);
                enemy.resetFallDistance();
            }
            if (enemy.getHealth() < enemy.getMaxHealth() && lane.phase == Phase.ZOMBIE) {
                lane.zombieDamaged = true;
            }
        }
        subject.setTarget(enemy);
        if (enemy != null && lane.phase == Phase.WARDEN) {
            lane.wardenDamage = Math.max(lane.wardenDamage, enemy.getMaxHealth() - enemy.getHealth());
            lane.wardenTicks++;
            lane.wardenMinHp = Math.min(lane.wardenMinHp, enemy.getHealth());
        }
        if (now - lane.phaseStart < SETTLE_TICKS) {
            return;
        }
        if (lane.phase == Phase.WARDEN) {
            if (lane.wardenDamage >= WARDEN_DAMAGE_TARGET) {
                passPhase(server, lane);
                return;
            }
            if (enemy == null) {
                failAttempt(server, lane);
                return;
            }
        } else if (enemy == null) {
            onEnemyCleared(server, lane);
            return;
        }
        if (now - lane.phaseStart > lane.phase.timeoutTicks()) {
            failAttempt(server, lane);
        }
    }

    /** 场上敌人全死了：按阶段决定是晋级、补下一只，还是失败 */
    private static void onEnemyCleared(MinecraftServer server, Lane lane) {
        if (!lane.enemySpawned) {
            failAttempt(server, lane);
            return;
        }
        switch (lane.phase) {
            case ZOMBIE -> {
                lane.zombieKills++;
                passPhase(server, lane);
            }
            case PIGLIN, PIGLIN_TRIO, BRUTE -> {
                lane.enemyIndex++;
                if (lane.enemyIndex >= lane.phase.requiredEnemies()) {
                    passPhase(server, lane);
                    return;
                }
                lane.enemies.clear();
                spawnPhaseEnemy(lane);
            }
            default -> passPhase(server, lane);
        }
    }

    private static void passPhase(MinecraftServer server, Lane lane) {
        switch (lane.phase) {
            case PIGLIN -> lane.passedPiglin = true;
            case PIGLIN_TRIO -> lane.passedPiglinTrio = true;
            case BRUTE -> lane.passedBrutes = true;
            case WARDEN -> lane.passedWarden = true;
            default -> {
            }
        }
        Phase next = lane.phase.next();
        if (next == null) {
            complete(lane, null);
            return;
        }
        lane.phase = next;
        lane.attempts = 1;
        lane.enemyIndex = 0;
        discardAll(lane);
        startAttempt(server, lane);
    }

    private static void failAttempt(MinecraftServer server, Lane lane) {
        lane.attempts++;
        discardAll(lane);
        if (lane.attempts > MAX_ATTEMPTS) {
            complete(lane, null);
            return;
        }
        startAttempt(server, lane);
    }

    private static void startAttempt(MinecraftServer server, Lane lane) {
        discardAll(lane);
        Mob subject = spawnSubject(lane);
        if (subject == null) {
            complete(lane, lane.error == null ? "spawn_failed" : lane.error);
            return;
        }
        lane.subject = subject;
        if (lane.maxHealth <= 0.0F) {
            lane.maxHealth = subject.getMaxHealth();
        }
        // 自带 BOSS 血条的生物直接判定为 BOSS，不再打
        lane.bossBar = hasBossBar(subject);
        if (lane.bossBar) {
            complete(lane, null);
            return;
        }
        lane.phaseStart = server.getTickCount();
        lane.enemySpawned = false;
        lane.enemyIndex = 0;
        spawnPhaseEnemy(lane);
        if (!lane.enemySpawned) {
            complete(lane, lane.error == null ? "enemy_spawn_failed" : lane.error);
        }
    }

    private static void spawnPhaseEnemy(Lane lane) {
        switch (lane.phase) {
            case ZOMBIE -> spawnEnemy(lane, "zombie", false);
            case PIGLIN, PIGLIN_TRIO -> spawnEnemy(lane, "zombified_piglin", true);
            case BRUTE -> spawnEnemy(lane, "piglin_brute", false);
            case WARDEN -> spawnEnemy(lane, "warden", false);
        }
    }

    @Nullable
    private static Mob spawnSubject(Lane lane) {
        Identifier id = parseId(lane.entry);
        EntityType<?> type = id == null ? null : getType(id);
        if (type == null) {
            lane.error = "unknown_id";
            return null;
        }
        Entity entity;
        try {
            entity = type.create(arena, EntitySpawnReason.COMMAND);
        } catch (RuntimeException exception) {
            lane.error = "create_failed";
            return null;
        }
        if (entity == null) {
            lane.error = "create_null";
            return null;
        }
        if (!(entity instanceof Mob mob)) {
            entity.discard();
            lane.error = "not_mob";
            return null;
        }
        mob.snapTo(lane.x + 0.5D, ArenaDimension.FLOOR_Y, SUBJECT_Z + 0.5D, 0.0F, 0.0F);
        try {
            mob.finalizeSpawn(arena, arena.getCurrentDifficultyAt(mob.blockPosition()),
                EntitySpawnReason.COMMAND, null);
        } catch (RuntimeException exception) {
            NewNewWarlockCore.LOGGER.warn("[benchmark] {} finalizeSpawn 失败", id, exception);
        }
        // 持久化避免 unbound 的漂游生物自毁；自定义名避免被当作"驻守"单位离岗消失
        mob.setPersistenceRequired();
        mob.setCustomName(Component.literal("bench_" + mob.getType().toString()));
        // 双方都用原始数值对抗，跳过 rebuild
        ArenaFightManager.skipRebuild(mob);
        if (!arena.addFreshEntity(mob)) {
            mob.discard();
            lane.error = "add_failed";
            return null;
        }
        return mob;
    }

    private static void spawnEnemy(Lane lane, String path, boolean goldenSword) {
        Identifier id = Identifier.withDefaultNamespace(path);
        EntityType<?> type = getType(id);
        if (type == null) {
            lane.error = "no_" + path;
            return;
        }
        Entity entity = type.create(arena, EntitySpawnReason.COMMAND);
        if (!(entity instanceof Mob mob)) {
            if (entity != null) {
                entity.discard();
            }
            lane.error = "no_" + path;
            return;
        }
        mob.snapTo(lane.x + 0.5D, ArenaDimension.FLOOR_Y, ENEMY_Z + 0.5D, 180.0F, 0.0F);
        if (goldenSword) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        }
        mob.setPersistenceRequired();
        ArenaFightManager.skipRebuild(mob);
        if (!arena.addFreshEntity(mob)) {
            mob.discard();
            lane.error = "add_failed";
            return;
        }
        lane.enemies.add(mob);
        lane.enemySpawned = true;
        if (lane.subject != null) {
            mob.setTarget(lane.subject);
        }
    }

    private static void complete(Lane lane, @Nullable String error) {
        if (lane.done) {
            return;
        }
        lane.done = true;
        JsonObject entry = lane.entry;
        lane.entry = null;
        if (error != null) {
            lane.error = error;
        }
        JsonObject record = new JsonObject();
        record.addProperty("row", entry.has("row") ? entry.get("row").getAsInt() : -1);
        record.addProperty("id", entry.has("id") ? entry.get("id").getAsString() : "");
        record.addProperty("name", entry.has("name") ? entry.get("name").getAsString() : "");
        record.addProperty("ok", lane.error == null);
        record.addProperty("error", lane.error == null ? "" : lane.error);
        record.addProperty("zombieKills", lane.zombieKills);
        record.addProperty("zombieDamaged", lane.zombieDamaged);
        record.addProperty("bossBar", lane.bossBar);
        record.addProperty("maxHealth", lane.maxHealth);
        record.addProperty("passedPiglin", lane.passedPiglin);
        record.addProperty("passedPiglinTrio", lane.passedPiglinTrio);
        record.addProperty("passedBrutes", lane.passedBrutes);
        record.addProperty("passedWarden", lane.passedWarden);
        record.addProperty("wardenDamage", lane.wardenDamage);
        record.addProperty("wardenTicks", lane.wardenTicks);
        record.addProperty("wardenMinHp", lane.wardenMinHp == Float.MAX_VALUE ? -1.0F : lane.wardenMinHp);
        record.addProperty("stoppedAt", lane.phase.name());
        results.add(record);
        discardAll(lane);
        writeResults();
        NewNewWarlockCore.LOGGER.info("[benchmark] {}/{} {} 止步 {}（僵尸{}杀，猪灵={} 三猪灵={} 蛮兵={} 监守者伤害={}）",
            results.size(), subjects.size(), record.get("name").getAsString(), lane.phase.name(),
            lane.zombieKills, lane.passedPiglin, lane.passedPiglinTrio, lane.passedBrutes,
            Math.round(lane.wardenDamage));
    }

    private static void discardAll(Lane lane) {
        discard(lane.subject);
        lane.subject = null;
        for (Mob mob : lane.enemies) {
            discard(mob);
        }
        lane.enemies.clear();
    }

    private static void discard(@Nullable Entity entity) {
        if (entity != null) {
            entity.discard();
        }
    }

    @Nullable
    private static Mob firstAlive(List<Mob> mobs) {
        for (Mob mob : mobs) {
            if (mob.isAlive()) {
                return mob;
            }
        }
        return null;
    }

    @Nullable
    private static Identifier parseId(JsonObject entry) {
        if (!entry.has("id") || entry.get("id").isJsonNull()) {
            return null;
        }
        return Identifier.tryParse(entry.get("id").getAsString());
    }

    /** {@return 实体是否自带 BOSS 血条（含原版凋灵/末影龙与各模组的 BOSS）} */
    private static boolean hasBossBar(Entity entity) {
        for (Class<?> type = entity.getClass(); type != null && type != Object.class;
             type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                if (!ServerBossEvent.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    return field.get(entity) != null;
                } catch (ReflectiveOperationException | RuntimeException exception) {
                    // 读不到就按"有血条字段"处理
                    return true;
                }
            }
        }
        return false;
    }

    @Nullable
    private static EntityType<?> getType(Identifier id) {
        try {
            return BuiltInRegistries.ENTITY_TYPE.getValue(id);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static final class Lane {

        final int x;

        @Nullable
        JsonObject entry;
        @Nullable
        Mob subject;
        final List<Mob> enemies = new ArrayList<>();

        Phase phase = Phase.ZOMBIE;
        int attempts = 1;
        int phaseStart;
        int enemyIndex;
        int zombieKills;
        float maxHealth;
        float wardenDamage;
        int wardenTicks;
        float wardenMinHp = Float.MAX_VALUE;

        boolean zombieDamaged;
        boolean bossBar;
        boolean passedPiglin;
        boolean passedPiglinTrio;
        boolean passedBrutes;
        boolean passedWarden;
        boolean enemySpawned;
        boolean done;
        @Nullable
        String error;

        Lane(int x) {
            this.x = x;
        }
    }
}
