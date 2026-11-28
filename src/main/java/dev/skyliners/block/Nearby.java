package dev.skyliners.block;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

public final class Nearby {
    private Nearby() {
    }

    public static List<BlockPos> blocks(Level level, BlockPos centre, int across, int upDown, Predicate<BlockState> candidate) {
        int minX = centre.getX() - across;
        int maxX = centre.getX() + across;
        int minZ = centre.getZ() - across;
        int maxZ = centre.getZ() + across;
        List<BlockPos> found = new ArrayList<>();
        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
            for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, false);
                if (chunk != null) {
                    inChunk(chunk, new BlockPos(Math.max(minX, chunkX << 4), centre.getY() - upDown, Math.max(minZ, chunkZ << 4)),
                        new BlockPos(Math.min(maxX, (chunkX << 4) + 15), centre.getY() + upDown, Math.min(maxZ, (chunkZ << 4) + 15)), candidate, found);
                }
            }
        }
        return found;
    }

    private static void inChunk(LevelChunk chunk, BlockPos from, BlockPos to, Predicate<BlockState> candidate, List<BlockPos> found) {
        for (int sectionY = from.getY() >> 4; sectionY <= to.getY() >> 4; sectionY++) {
            int index = chunk.getSectionIndexFromSectionY(sectionY);
            if (index < 0 || index >= chunk.getSectionsCount()) {
                continue;
            }
            LevelChunkSection section = chunk.getSection(index);
            if (!section.hasOnlyAir() && section.maybeHas(candidate)) {
                inSection(section, from.atY(Math.max(from.getY(), sectionY << 4)), to.atY(Math.min(to.getY(), (sectionY << 4) + 15)), candidate, found);
            }
        }
    }

    private static void inSection(LevelChunkSection section, BlockPos from, BlockPos to, Predicate<BlockState> candidate, List<BlockPos> found) {
        for (int x = from.getX(); x <= to.getX(); x++) {
            for (int y = from.getY(); y <= to.getY(); y++) {
                inRow(section, x, y, from.getZ(), to.getZ(), candidate, found);
            }
        }
    }

    private static void inRow(LevelChunkSection section, int x, int y, int fromZ, int toZ, Predicate<BlockState> candidate, List<BlockPos> found) {
        for (int z = fromZ; z <= toZ; z++) {
            if (candidate.test(section.getBlockState(x & 15, y & 15, z & 15))) {
                found.add(new BlockPos(x, y, z));
            }
        }
    }
}
