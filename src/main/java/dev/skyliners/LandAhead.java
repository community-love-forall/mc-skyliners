package dev.skyliners;

import dev.skyliners.compat.SableFlight;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

public final class LandAhead {
    private static final double FLYING = 8;
    private static final int IN_FLIGHT = 16;
    private static final int ASK_PER_TICK = 4;
    private static final int GIVE_UP = 200;
    private static final int KEPT = 1200;
    private static final TicketType<ChunkPos> TICKET =
        TicketType.create("skyliners_land_ahead", Comparator.comparingLong(ChunkPos::toLong), KEPT);
    private static final double BUSY_MILLIS = 40;
    private static final int LEAST_VIEW = 2;
    private static final Map<ServerLevel, Long2LongOpenHashMap> ASKED = new IdentityHashMap<>();

    private LandAhead() {
    }

    public static void tick(ServerLevel level) {
        if (!SkylinersConfig.LAND_AHEAD.get() || !SableFlight.installed()) {
            return;
        }
        Long2LongOpenHashMap asked = ASKED.computeIfAbsent(level, ignored -> new Long2LongOpenHashMap());
        collect(level, asked);
        if (level.getServer().getAverageTickTimeNanos() / 1_000_000.0 > BUSY_MILLIS) {
            return;
        }
        int budget = ASK_PER_TICK;
        for (ServerPlayer player : level.players()) {
            budget = askAhead(level, asked, player, budget);
        }
    }

    public static void drop(ServerLevel level) {
        ASKED.remove(level);
    }

    private static void collect(ServerLevel level, Long2LongOpenHashMap asked) {
        long now = level.getGameTime();
        for (Long2LongOpenHashMap.Entry entry : new ArrayList<>(asked.long2LongEntrySet())) {
            long at = entry.getLongKey();
            boolean loaded = level.getChunkSource().getChunkNow(ChunkPos.getX(at), ChunkPos.getZ(at)) != null;
            if (loaded || now - entry.getLongValue() > GIVE_UP) {
                asked.remove(at);
            }
        }
    }

    private static int askAhead(ServerLevel level, Long2LongOpenHashMap asked, ServerPlayer player, int budget) {
        Vec3 velocity = SableFlight.ridingVelocity(player);
        double speed = Math.hypot(velocity.x, velocity.z);
        if (speed < FLYING || asked.size() >= IN_FLIGHT) {
            return budget;
        }
        double aheadX = velocity.x / speed;
        double aheadZ = velocity.z / speed;
        int most = level.getServer().getPlayerList().getViewDistance();
        int view = Mth.clamp(player.requestedViewDistance(), LEAST_VIEW, most);
        int deep = SkylinersConfig.LAND_AHEAD_CHUNKS.get();
        double fromX = player.getX() / 16;
        double fromZ = player.getZ() / 16;
        int left = budget;
        for (int row = view; row <= view + deep && left > 0; row++) {
            for (int side = 0; side <= 2 * view && left > 0; side++) {
                int across = side % 2 == 0 ? side / 2 : -(side + 1) / 2;
                int x = Mth.floor(fromX + aheadX * row - aheadZ * across);
                int z = Mth.floor(fromZ + aheadZ * row + aheadX * across);
                left -= ask(level, asked, x, z) ? 1 : 0;
            }
        }
        return left;
    }

    private static boolean ask(ServerLevel level, Long2LongOpenHashMap asked, int x, int z) {
        long at = ChunkPos.asLong(x, z);
        if (asked.size() >= IN_FLIGHT || asked.containsKey(at) || level.getChunkSource().getChunkNow(x, z) != null) {
            return false;
        }
        ChunkPos chunk = new ChunkPos(x, z);
        level.getChunkSource().addRegionTicket(TICKET, chunk, 0, chunk);
        asked.put(at, level.getGameTime());
        return true;
    }
}
