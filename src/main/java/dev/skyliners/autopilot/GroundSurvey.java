package dev.skyliners.autopilot;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class GroundSurvey {
    static final int RADIUS = RunwaySearch.REACH + 700;
    private static final int SIGHT = 16;
    private static final int SQUARE = 2 * SIGHT + 1;
    private static final int LOOKED_AT = 64;
    private static final int READ = 8;

    private int next;
    private long pinChunk = Long.MIN_VALUE;
    private final Long2ObjectOpenHashMap<Patch> patches = new Long2ObjectOpenHashMap<>();
    private long lastKey = Long.MIN_VALUE;
    @Nullable
    private Patch last;

    static final class Patch {
        private final short[] top = new short[256];
        private final short[] ground = new short[256];
        private final long[] wet = new long[4];

        int top(int x, int z) {
            return top[index(x, z)];
        }

        int ground(int x, int z) {
            return ground[index(x, z)];
        }

        boolean wet(int x, int z) {
            int index = index(x, z);
            return (wet[index >> 6] & 1L << (index & 63)) != 0;
        }

        private static int index(int x, int z) {
            return (z & 15) << 4 | x & 15;
        }
    }

    void forget() {
        pinChunk = Long.MIN_VALUE;
        patches.clear();
        last = null;
        lastKey = Long.MIN_VALUE;
    }

    void aim(int x, int z) {
        long chunk = ChunkPos.asLong(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        if (chunk == pinChunk) {
            return;
        }
        pinChunk = chunk;
        patches.clear();
        last = null;
        lastKey = Long.MIN_VALUE;
    }

    void tick(ServerLevel level, Vec3 airliner) {
        int middleX = SectionPos.blockToSectionCoord(airliner.x);
        int middleZ = SectionPos.blockToSectionCoord(airliner.z);
        int read = 0;
        for (int looked = 0; looked < LOOKED_AT && read < READ; looked++) {
            long chunk = ChunkPos.asLong(middleX + next % SQUARE - SIGHT, middleZ + next / SQUARE - SIGHT);
            next = (next + 1) % (SQUARE * SQUARE);
            if (wanted(chunk) && read(level, chunk)) {
                read++;
            }
        }
    }

    int read() {
        return patches.size();
    }

    private boolean wanted(long chunk) {
        long dx = ChunkPos.getX(chunk) - ChunkPos.getX(pinChunk);
        long dz = ChunkPos.getZ(chunk) - ChunkPos.getZ(pinChunk);
        return (dx * dx + dz * dz) * 256 <= (long) RADIUS * RADIUS && !patches.containsKey(chunk);
    }

    private boolean read(ServerLevel level, long key) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
        if (chunk == null) {
            return false;
        }
        Patch patch = new Patch();
        for (int index = 0; index < 256; index++) {
            readColumn(chunk, patch, index);
        }
        patches.put(key, patch);
        return true;
    }

    private static void readColumn(LevelChunk chunk, Patch patch, int index) {
        int x = index & 15;
        int z = index >> 4;
        int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1;
        patch.top[index] = (short) top;
        patch.ground[index] = (short) (chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1);
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        if (!chunk.getFluidState(baseX + x, top - 1, baseZ + z).isEmpty()) {
            patch.wet[index >> 6] |= 1L << (index & 63);
        }
    }

    @Nullable
    Patch at(int x, int z) {
        long key = ChunkPos.asLong(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        if (key != lastKey || last == null) {
            lastKey = key;
            last = patches.get(key);
        }
        return last;
    }
}
