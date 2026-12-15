package com.gam0zing.newnew_warlock_core.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;
import com.gam0zing.newnew_warlock_core.arena.net.ArenaActionPayload;
import com.gam0zing.newnew_warlock_core.arena.net.ArenaStatePayload;
import com.gam0zing.newnew_warlock_core.share.ModAttributes;

/**
 * 竞技场战斗管理：生成、清除、进出传送与周期索敌。
 * <p>队伍归属不是独立数据结构，而是写在实体自身的 {@code Tags} 上
 * （{@link ArenaDimension#TEAM1_TAG} / {@link ArenaDimension#TEAM2_TAG}），
 * 因此区块卸载、存档重载后依然有效，也不需要额外的世界存档文件。</p>
 * <p>索敌每 {@link ArenaDimension#RETARGET_INTERVAL} tick 执行一次：当前目标不是存活敌方时，
 * 从敌方队伍里选最近的存活生物设为目标；同队不会互相锁定（见两个队伍保护 mixin）。</p>
 */
public final class ArenaFightManager {

    private ArenaFightManager() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % ArenaDimension.RETARGET_INTERVAL != 0) {
            return;
        }
        ServerLevel arena = event.getServer().getLevel(ArenaDimension.LEVEL);
        if (arena == null) {
            return;
        }
        List<Mob> first = new ArrayList<>();
        List<Mob> second = new ArrayList<>();
        for (Entity entity : arena.getAllEntities()) {
            if (!(entity instanceof Mob mob) || !mob.isAlive()) {
                continue;
            }
            int team = teamOf(mob);
            if (team == 1) {
                first.add(mob);
            } else if (team == 2) {
                second.add(mob);
            }
        }
        retarget(first, second);
        retarget(second, first);
    }

    /** {@return 实体所属队伍（1/2），不属于任何队伍时为 0} */
    public static int teamOf(Entity entity) {
        if (entity.entityTags().contains(ArenaDimension.TEAM1_TAG)) {
            return 1;
        }
        if (entity.entityTags().contains(ArenaDimension.TEAM2_TAG)) {
            return 2;
        }
        return 0;
    }

    /** {@return 两个实体是否属于同一支竞技场队伍} */
    public static boolean sameTeam(Entity first, Entity second) {
        int team = teamOf(first);
        return team != 0 && team == teamOf(second);
    }

    /**
     * 竞技场队伍保护（效果施加阶段）：同队来源不施加负面效果。
     * <p>只拦有害类别（{@link MobEffectCategory#HARMFUL}）的效果，增益与中性效果照常生效；
     * 无来源（自己喝药、环境效果等）时一律放行。</p>
     *
     * @param target   即将获得效果的生物
     * @param instance 效果实例
     * @param source   效果来源生物，可为 null
     * @return 是否应当拒绝这次施加
     */
    public static boolean blocksTeammateDebuff(LivingEntity target, MobEffectInstance instance,
        @Nullable LivingEntity source) {
        if (source == null || source == target) {
            return false;
        }
        if (instance.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) {
            return false;
        }
        return sameTeam(target, source);
    }

    private static void retarget(List<Mob> mobs, List<Mob> enemies) {
        if (enemies.isEmpty()) {
            return;
        }
        for (Mob mob : mobs) {
            if (!mob.isAlive()) {
                continue;
            }
            LivingEntity current = mob.getTarget();
            if (current != null && current.isAlive() && enemies.contains(current)) {
                continue;
            }
            Mob nearest = null;
            double nearestDistance = Double.MAX_VALUE;
            for (Mob enemy : enemies) {
                if (!enemy.isAlive()) {
                    continue;
                }
                double distance = mob.distanceToSqr(enemy);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = enemy;
                }
            }
            mob.setTarget(nearest);
        }
    }

    // ---- 网络入口 ----

    public static void handle(ArenaActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                player.sendSystemMessage(Component.translatable(
                    "message.newnew_warlock_core.arena.no_permission"));
                return;
            }
            switch (payload.action()) {
                case SPAWN -> spawn(player, payload.team(), payload.entityId(), payload.count(), payload.rebuild());
                case CLEAR -> clear(player, payload.team());
                case ENTER -> enter(player);
                case EXIT -> exit(player);
                case RESET_CHUNKS -> resetChunks(player);
                case TOGGLE_DROPS -> toggleDrops(player);
                case QUERY_STATE -> sendState(player);
            }
        });
    }

    // ---- 生成与清除 ----

    private static void spawn(ServerPlayer player, int team, @Nullable Identifier entityId, int count, boolean rebuild) {
        if (entityId == null || (team != 1 && team != 2)) {
            return;
        }
        ServerLevel arena = arenaLevel(player);
        if (arena == null) {
            return;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(entityId);
        if (type == null || !type.canSummon()) {
            NewNewWarlockCore.LOGGER.warn("[arena] {} 无法生成：注册名不存在或不可召唤", entityId);
            return;
        }
        int total = Math.max(1, Math.min(count, ArenaDimension.MAX_PER_TEAM));
        BlockPos anchor = team == 1 ? ArenaDimension.TEAM1_ANCHOR : ArenaDimension.TEAM2_ANCHOR;
        float yRot = team == 1 ? 90.0F : -90.0F;
        int spawned = 0;
        for (int index = 0; index < total; index++) {
            Entity entity = type.create(arena, EntitySpawnReason.COMMAND);
            if (!(entity instanceof Mob mob)) {
                if (entity != null) {
                    entity.discard();
                }
                continue;
            }
            place(mob, anchor, index, total, yRot);
            mob.finalizeSpawn(arena, arena.getCurrentDifficultyAt(mob.blockPosition()),
                EntitySpawnReason.COMMAND, null);
            mob.addTag(team == 1 ? ArenaDimension.TEAM1_TAG : ArenaDimension.TEAM2_TAG);
            mob.setPersistenceRequired();
            if (!rebuild) {
                skipRebuild(mob);
            }
            if (arena.addFreshEntity(mob)) {
                spawned++;
            }
        }
        player.sendSystemMessage(Component.translatable(
            "message.newnew_warlock_core.arena.spawned", spawned));
    }

    /**
     * 跳过生物重建：重建标记直接置 1，实体加入世界时就不会再被
     * {@code NewNewRebuildEvt} 套用重建后的四维与技能，保持原始数值。
     */
    public static void skipRebuild(LivingEntity entity) {
        AttributeInstance attribute = entity.getAttribute(ModAttributes.NEWNEW_MOB_REBUILD);
        if (attribute != null) {
            attribute.setBaseValue(1.0D);
        }
    }

    /** 在锚点周围按网格摆开，避免同一位置重叠 */
    private static void place(Mob mob, BlockPos anchor, int index, int total, float yRot) {
        int columns = Math.max(1, (int) Math.ceil(Math.sqrt(total)));
        int rows = Math.max(1, (int) Math.ceil(total / (double) columns));
        int column = index % columns;
        int row = index / columns;
        double x = anchor.getX() + 0.5D + (column - (columns - 1) / 2.0D) * 2.0D;
        double z = anchor.getZ() + 0.5D + (row - (rows - 1) / 2.0D) * 2.0D;
        mob.snapTo(x, anchor.getY(), z, yRot, 0.0F);
    }

    private static void clear(ServerPlayer player, int team) {
        ServerLevel arena = arenaLevel(player);
        if (arena == null || (team != 1 && team != 2)) {
            return;
        }
        String tag = team == 1 ? ArenaDimension.TEAM1_TAG : ArenaDimension.TEAM2_TAG;
        List<Entity> removed = new ArrayList<>();
        for (Entity entity : arena.getAllEntities()) {
            if (entity.entityTags().contains(tag)) {
                removed.add(entity);
            }
        }
        removed.forEach(Entity::discard);
        player.sendSystemMessage(Component.translatable(
            "message.newnew_warlock_core.arena.cleared", removed.size()));
    }

    // ---- 进出竞技场 ----

    private static void enter(ServerPlayer player) {
        ServerLevel arena = arenaLevel(player);
        if (arena == null || player.level().dimension().equals(ArenaDimension.LEVEL)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        ArenaReturnData data = ArenaReturnData.get(server);
        data.put(player.getUUID(), new ArenaReturnData.ReturnPoint(
            player.level().dimension().identifier().toString(),
            player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        BlockPos destination = ArenaDimension.SPECTATOR;
        player.teleportTo(arena,
            destination.getX() + 0.5D, destination.getY(), destination.getZ() + 0.5D,
            Set.of(), 180.0F, 0.0F, false);
    }

    private static void exit(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        ArenaReturnData data = ArenaReturnData.get(server);
        ArenaReturnData.ReturnPoint point = data.remove(player.getUUID());
        if (point == null) {
            player.sendSystemMessage(Component.translatable(
                "message.newnew_warlock_core.arena.no_return"));
            return;
        }
        Identifier dimensionId = point.dimensionId();
        ServerLevel target = dimensionId == null ? null
            : server.getLevel(ResourceKey.create(Registries.DIMENSION, dimensionId));
        if (target == null) {
            player.sendSystemMessage(Component.translatable(
                "message.newnew_warlock_core.arena.no_return"));
            return;
        }
        player.teleportTo(target, point.x(), point.y(), point.z(), Set.of(), point.yRot(), point.xRot(), false);
    }

    // ---- 区块还原与掉落开关 ----

    private static void resetChunks(ServerPlayer player) {
        ServerLevel arena = arenaLevel(player);
        if (arena == null) {
            return;
        }
        int changed = ArenaChunkResetter.reset(arena);
        player.sendSystemMessage(Component.translatable(
            "message.newnew_warlock_core.arena.reset_done", changed));
    }

    private static void toggleDrops(ServerPlayer player) {
        ArenaState.dropsBlocked = !ArenaState.dropsBlocked;
        if (ArenaState.dropsBlocked) {
            dropBlockedItems(player);
        }
        sendState(player);
        player.sendSystemMessage(Component.translatable(ArenaState.dropsBlocked
            ? "message.newnew_warlock_core.arena.drops_blocked"
            : "message.newnew_warlock_core.arena.drops_allowed"));
    }

    /** 关闭掉落时顺带清掉已有的掉落物，避免开关生效前遗留的物品继续存在 */
    private static void dropBlockedItems(ServerPlayer player) {
        ServerLevel arena = arenaLevel(player);
        if (arena == null) {
            return;
        }
        for (Entity entity : arena.getAllEntities()) {
            if (entity instanceof ItemEntity) {
                entity.discard();
            }
        }
    }

    private static void sendState(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new ArenaStatePayload(ArenaState.dropsBlocked));
    }

    @Nullable
    private static ServerLevel arenaLevel(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        return server == null ? null : server.getLevel(ArenaDimension.LEVEL);
    }
}
