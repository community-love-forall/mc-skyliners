package dev.skyliners.client;

import com.mojang.logging.LogUtils;
import dev.skyliners.radar.LandTile;
import dev.skyliners.radar.RadarLand;
import dev.skyliners.radar.RadarSurvey;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.slf4j.Logger;

public final class TerrainMap {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int REACH = 10;
    private static final int LOOK_PER_TICK = 48;
    private static final int TAKE_PER_TICK = 4;
    static final int DEEPEST = LandTile.DEEPEST;
    private static final long SAVE_EVERY = 5 * 60 * 1000;
    private static final int VERSION = 1;
    static final int UNKNOWN = -1;
    private static final List<ChunkPos> ROUND = round();

    @Nullable
    private static TerrainMap current;

    private final String world;
    private final String dimension;
    private final Map<Long, Tile> tiles = new HashMap<>();
    private final Set<Long> villages = new HashSet<>();
    private int next;
    private long lookingRound = Long.MIN_VALUE;
    private boolean dirty;
    private long savedAt = Util.getMillis();

    private record Tile(int[] colours, short[] heights) {
    }

    private TerrainMap(String world, String dimension) {
        this.world = world;
        this.dimension = dimension;
    }

    @Nullable
    static TerrainMap of(Level level) {
        String world = worldKey(Minecraft.getInstance());
        if (world == null) {
            return null;
        }
        String dimension = level.dimension().location().toString();
        if (current == null || !current.world.equals(world) || !current.dimension.equals(dimension)) {
            if (current != null) {
                current.save(false);
            }
            current = new TerrainMap(world, dimension);
            current.load();
        }
        return current;
    }

    public static void villages(List<BlockPos> found) {
        Level level = Minecraft.getInstance().level;
        TerrainMap map = level != null ? of(level) : null;
        if (map != null) {
            for (BlockPos village : found) {
                map.dirty |= map.villages.add(BlockPos.asLong(village.getX(), 0, village.getZ()));
            }
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (current != null) {
            current.save(false);
            current = null;
        }
    }

    void see(Level level, double x, double z) {
        long round = ChunkPos.asLong(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        if (round != lookingRound) {
            lookingRound = round;
            next = 0;
        }
        int chunkX = ChunkPos.getX(round);
        int chunkZ = ChunkPos.getZ(round);
        int taken = 0;
        for (int looked = 0; looked < LOOK_PER_TICK && taken < TAKE_PER_TICK; looked++) {
            ChunkPos offset = ROUND.get(next);
            next = (next + 1) % ROUND.size();
            long at = ChunkPos.asLong(chunkX + offset.x, chunkZ + offset.z);
            if (!tiles.containsKey(at) && takeIn(level, chunkX + offset.x, chunkZ + offset.z)) {
                taken++;
            }
        }
        if (dirty && Util.getMillis() - savedAt > SAVE_EVERY) {
            save(true);
        }
    }

    private boolean takeIn(Level level, int chunkX, int chunkZ) {
        LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, false);
        if (chunk == null || chunk.isEmpty()) {
            return false;
        }
        put(ChunkPos.asLong(chunkX, chunkZ), LandTile.sample(level, chunk));
        return true;
    }

    private void put(long at, LandTile land) {
        Tile tile = new Tile(new int[LandTile.COLUMNS], land.heights().clone());
        for (int i = 0; i < LandTile.COLUMNS; i++) {
            tile.colours()[i] = land.rgb(i);
        }
        tiles.put(at, tile);
        dirty = true;
    }

    public static void surveyed(RadarLand payload) {
        Level level = Minecraft.getInstance().level;
        TerrainMap map = level != null ? of(level) : null;
        if (map == null) {
            return;
        }
        for (RadarLand.Chunk chunk : payload.chunks()) {
            map.put(chunk.at(), chunk.land());
        }
    }

    int colour(int x, int z) {
        Tile tile = tiles.get(ChunkPos.asLong(x >> 4, z >> 4));
        return tile == null ? UNKNOWN : tile.colours()[(z & 15) << 4 | x & 15];
    }

    int height(int x, int z) {
        Tile tile = tiles.get(ChunkPos.asLong(x >> 4, z >> 4));
        return tile == null ? Integer.MIN_VALUE : tile.heights()[(z & 15) << 4 | x & 15];
    }

    List<BlockPos> villages() {
        return villages.stream().map(BlockPos::of).toList();
    }

    private Path file() {
        String name = dimension.replace(':', '_').replace('/', '_') + ".dat";
        return Minecraft.getInstance().gameDirectory.toPath().resolve("skyliners").resolve("route_maps").resolve(world).resolve(name);
    }

    private void load() {
        Path file = file();
        if (!Files.exists(file)) {
            return;
        }
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(file)))) {
            if (in.readInt() != VERSION) {
                return;
            }
            for (int count = in.readInt(); count > 0; count--) {
                long at = in.readLong();
                tiles.put(at, readTile(in));
            }
            for (int count = in.readInt(); count > 0; count--) {
                villages.add(in.readLong());
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("The route map in {} could not be read; it starts afresh", file, e);
            tiles.clear();
            villages.clear();
        }
    }

    private void save(boolean background) {
        if (!dirty) {
            return;
        }
        dirty = false;
        savedAt = Util.getMillis();
        Path file = file();
        List<Map.Entry<Long, Tile>> tiles = new ArrayList<>(this.tiles.entrySet());
        List<Long> villages = new ArrayList<>(this.villages);
        Runnable write = () -> write(file, tiles, villages);
        if (background) {
            Util.ioPool().execute(write);
        } else {
            write.run();
        }
    }

    private static void write(Path file, List<Map.Entry<Long, Tile>> tiles, List<Long> villages) {
        try {
            Files.createDirectories(file.getParent());
            Path written = file.resolveSibling(file.getFileName() + ".tmp");
            try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(written)))) {
                write(out, tiles, villages);
            }
            Files.move(written, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            LOGGER.warn("The route map could not be saved to {}", file, e);
        }
    }

    private static void write(DataOutputStream out, List<Map.Entry<Long, Tile>> tiles, List<Long> villages) throws IOException {
        out.writeInt(VERSION);
        out.writeInt(tiles.size());
        for (Map.Entry<Long, Tile> tile : tiles) {
            out.writeLong(tile.getKey());
            writeTile(out, tile.getValue());
        }
        out.writeInt(villages.size());
        for (long village : villages) {
            out.writeLong(village);
        }
    }

    private static Tile readTile(DataInputStream in) throws IOException {
        Tile tile = new Tile(new int[256], new short[256]);
        for (int i = 0; i < 256; i++) {
            tile.colours()[i] = in.readInt();
        }
        for (int i = 0; i < 256; i++) {
            tile.heights()[i] = in.readShort();
        }
        return tile;
    }

    private static void writeTile(DataOutputStream out, Tile tile) throws IOException {
        for (int colour : tile.colours()) {
            out.writeInt(colour);
        }
        for (short height : tile.heights()) {
            out.writeShort(height);
        }
    }

    @Nullable
    private static String worldKey(Minecraft minecraft) {
        IntegratedServer server = minecraft.getSingleplayerServer();
        String key;
        if (server != null) {
            key = "local_" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        } else {
            ServerData data = minecraft.getCurrentServer();
            if (data == null) {
                return null;
            }
            key = "server_" + data.ip;
        }
        return key.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static List<ChunkPos> round() {
        List<ChunkPos> round = new ArrayList<>();
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                round.add(new ChunkPos(x, z));
            }
        }
        round.sort(Comparator.comparingInt(offset -> offset.x * offset.x + offset.z * offset.z));
        return round;
    }
}
