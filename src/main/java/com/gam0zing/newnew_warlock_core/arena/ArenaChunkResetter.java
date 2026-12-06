package com.gam0zing.newnew_warlock_core.arena;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.storage.LevelResource;

import com.gam0zing.newnew_warlock_core.NewNewWarlockCore;

/**
 * 竞技场区块还原：把维度内所有已生成区块重写回初始地形。
 * <p>初始地形由数据包定义：y=0 基岩，y=1..{@link ArenaDimension#FLOOR_Y}-1 平滑石头，
 * 其余为空气。区块坐标来自维度目录下的区域文件头，因此未加载的区块也能覆盖到；
 * 已加载的区块直接改方块，避免删档重生成导致实体/玩家位置异常。</p>
 */
public final class ArenaChunkResetter {

    private static final int HEADER_BYTES = 4096;
    private static final int SECTORS_PER_REGION = 32;

    private ArenaChunkResetter() {}

    /**
     * 还原竞技场维度的所有已生成区块。
     *
     * @return 被修正的方块数量
     */
    public static int reset(ServerLevel level) {
        int changed = 0;
        for (ChunkPos pos : collect(level)) {
            changed += resetChunk(level, level.getChunk(pos.x(), pos.z()));
        }        return changed;
    }

    /** 扫描维度区域文件头，列出所有写入过磁盘的区块坐标 */
    private static List<ChunkPos> collect(ServerLevel level) {
        List<ChunkPos> positions = new ArrayList<>();
        Identifier id = ArenaDimension.LEVEL.identifier();
        Path directory = level.getServer().getWorldPath(LevelResource.ROOT)
            .resolve("dimensions").resolve(id.getNamespace()).resolve(id.getPath()).resolve("region");
        if (!Files.isDirectory(directory)) {
            return positions;
        }
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString();
                if (!name.startsWith("r.") || !name.endsWith(".mca")) {
                    continue;
                }
                readHeader(file, positions);
            }
        } catch (IOException exception) {
            NewNewWarlockCore.LOGGER.warn("[arena] 读取竞技场区域文件失败", exception);
        }
        return positions;
    }

    private static void readHeader(Path file, List<ChunkPos> out) {
        String name = file.getFileName().toString();
        String[] parts = name.substring(2, name.length() - 4).split("\\.");
        if (parts.length != 2) {
            return;
        }
        int baseX;
        int baseZ;
        try {
            baseX = Integer.parseInt(parts[0]) * SECTORS_PER_REGION;
            baseZ = Integer.parseInt(parts[1]) * SECTORS_PER_REGION;
        } catch (NumberFormatException exception) {
            return;
        }
        byte[] header = new byte[HEADER_BYTES];
        try (InputStream input = Files.newInputStream(file)) {
            if (input.readNBytes(header, 0, HEADER_BYTES) < HEADER_BYTES) {
                return;
            }
        } catch (IOException exception) {
            return;
        }
        for (int index = 0; index < 1024; index++) {
            int offset = (header[index * 4] & 0xFF) << 16
                | (header[index * 4 + 1] & 0xFF) << 8
                | (header[index * 4 + 2] & 0xFF);
            if (offset == 0) {
                continue;
            }
            out.add(new ChunkPos(baseX + index % SECTORS_PER_REGION, baseZ + index / SECTORS_PER_REGION));
        }
    }

    private static int resetChunk(ServerLevel level, LevelChunk chunk) {
        BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
        BlockState stone = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int minY = chunk.getMinY();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int changed = 0;
        for (int index = 0; index < chunk.getSectionsCount(); index++) {
            LevelChunkSection section = chunk.getSection(index);
            int baseY = minY + index * 16;
            if (baseY >= ArenaDimension.FLOOR_Y) {
                if (section.hasOnlyAir()) {
                    continue;
                }
            } else if (!section.maybeHas(state -> !state.is(Blocks.SMOOTH_STONE) && !state.is(Blocks.BEDROCK))) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                int worldY = baseY + y;
                BlockState expected = worldY < 0 ? air
                    : worldY == 0 ? bedrock
                    : worldY < ArenaDimension.FLOOR_Y ? stone : air;
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (section.getBlockState(x, y, z) == expected) {
                            continue;
                        }
                        level.setBlock(new BlockPos(minX + x, worldY, minZ + z), expected, 3);
                        changed++;
                    }
                }
            }
        }
        return changed;
    }
}
