package dev.skyliners.spaceweather;

import dev.skyliners.block.SpaceRockBlock;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class SpaceRocks {
    public static final double GRACE = 1.5;
    private static final double BLAST_FROM = 4;
    private static final double BLAST_PER_BLOCK = 0.15;
    private static final double BLAST_MOST = 6;
    private static final int SWEEP_EVERY = 200;
    private static final int BREAK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final List<SpaceWeather> BLOWING = new ArrayList<>();
    public static IntSupplier clientBurstsSeen = () -> 0;
    public static DoubleSupplier clientRealFarthest = () -> 0;
    public static IntSupplier clientRocksFlying = () -> 0;

    private SpaceRocks() {
    }

    public record Hit(SpaceWeather weather, int rock, Vec3 at, double distance) {
        public Target target() {
            return new Target(weather, rock);
        }
    }

    public record Target(SpaceWeather weather, int rock) {
        @Nullable
        public Vec3 centre(ServerLevel level) {
            return BLOWING.contains(weather) ? weather.rockCentre(level, rock) : null;
        }

        public double reach() {
            return weather.rockSize(rock) / 2 + GRACE;
        }
    }

    static void blowing(SpaceWeather weather) {
        if (!BLOWING.contains(weather)) {
            BLOWING.add(weather);
        }
    }

    static void over(SpaceWeather weather) {
        BLOWING.remove(weather);
    }

    public static void forget() {
        BLOWING.clear();
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % SWEEP_EVERY == 0) {
            BLOWING.removeIf(SpaceWeather::stale);
            sweep(server, flown());
        }
    }

    public static void stopping(MinecraftServer server) {
        sweep(server, Set.of());
    }

    private static void sweep(MinecraftServer server, Set<UUID> flown) {
        for (ServerLevel level : server.getAllLevels()) {
            SableFlight.sweepRocks(level, flown);
        }
    }

    private static Set<UUID> flown() {
        Set<UUID> all = new HashSet<>();
        for (SpaceWeather weather : BLOWING) {
            all.addAll(weather.bodies());
        }
        return all;
    }

    public static boolean flying(ServerLevel level) {
        for (SpaceWeather weather : BLOWING) {
            if (weather.hasBodies(level)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public static Hit along(ServerLevel level, Vec3 from, Vec3 way, double reach) {
        if (BLOWING.isEmpty()) {
            return null;
        }
        BLOWING.removeIf(SpaceWeather::stale);
        Vec3 unit = way.normalize();
        Hit nearest = null;
        for (SpaceWeather weather : BLOWING) {
            Hit hit = weather.along(level, from, unit, nearest == null ? reach : nearest.distance());
            nearest = hit != null ? hit : nearest;
        }
        return nearest;
    }

    public static boolean breakBlock(ServerLevel level, BlockPos block, Vec3 at, Vec3 way) {
        BlockState stone = level.getBlockState(block);
        if (!(stone.getBlock() instanceof SpaceRockBlock)) {
            return false;
        }
        UUID rock = SableFlight.bodyAt(level, block);
        level.setBlock(block, Blocks.AIR.defaultBlockState(), BREAK_FLAGS);
        SpaceWeather.chips(level, SableFlight.toWorld(level, at), way.normalize(), stone);
        tellShot(rock, way.normalize());
        return true;
    }

    public static boolean blast(ServerLevel level, BlockPos block, Vec3 at, Vec3 way) {
        BlockState stone = level.getBlockState(block);
        if (!(stone.getBlock() instanceof SpaceRockBlock)) {
            return false;
        }
        UUID rock = SableFlight.bodyAt(level, block);
        Vec3 inWorld = SableFlight.toWorld(level, at);
        crater(level, rock, inWorld, blastRadius(rock));
        SpaceWeather.chips(level, inWorld, way.normalize(), stone);
        tellShot(rock, way.normalize());
        crack(level, rock, inWorld, way);
        return true;
    }

    public static void blast(ServerLevel level, Hit hit, Vec3 way) {
        Vec3 middle = hit.weather().rockCentre(level, hit.rock());
        UUID rock = hit.weather().rockBody(hit.rock());
        if (middle == null || rock == null) {
            return;
        }
        Vec3 inward = middle.subtract(hit.at());
        Vec3 unit = inward.lengthSqr() < 1e-6 ? way.normalize() : inward.normalize();
        Vec3 met = firstBlockAlong(level, rock, hit.at(), unit, hit.weather().rockSize(hit.rock()));
        crater(level, rock, met, blastRadius(rock));
        tellShot(rock, way.normalize());
        crack(level, rock, met, way);
    }

    private static Vec3 firstBlockAlong(ServerLevel level, UUID rock, Vec3 from, Vec3 unit, double far) {
        for (double along = 0; along < far; along += 0.5) {
            Vec3 point = from.add(unit.scale(along));
            if (level.getBlockState(BlockPos.containing(SableFlight.toRock(level, rock, point))).getBlock() instanceof SpaceRockBlock) {
                return point;
            }
        }
        return from;
    }

    private static double blastRadius(@Nullable UUID rock) {
        return Math.min(BLAST_MOST, BLAST_FROM + BLAST_PER_BLOCK * sizeOf(rock));
    }

    private static double sizeOf(@Nullable UUID rock) {
        for (SpaceWeather weather : BLOWING) {
            double size = weather.sizeOf(rock);
            if (size > 0) {
                return size;
            }
        }
        return 0;
    }

    private static void crack(ServerLevel level, @Nullable UUID rock, Vec3 at, Vec3 way) {
        if (rock != null) {
            BLOWING.forEach(weather -> weather.crack(level, rock, at, way));
        }
    }

    private static void tellShot(@Nullable UUID rock, Vec3 way) {
        if (rock != null) {
            BLOWING.forEach(weather -> weather.shotAt(rock, way));
        }
    }

    static void crater(ServerLevel level, @Nullable UUID rock, Vec3 at, double radius) {
        if (rock == null) {
            return;
        }
        Vec3 inRock = SableFlight.toRock(level, rock, at);
        BlockPos middle = BlockPos.containing(inRock);
        int reach = Mth.ceil(radius);
        for (BlockPos block : BlockPos.betweenClosed(middle.offset(-reach, -reach, -reach), middle.offset(reach, reach, reach))) {
            if (block.getCenter().distanceToSqr(inRock) <= radius * radius && level.getBlockState(block).getBlock() instanceof SpaceRockBlock) {
                level.setBlock(block, Blocks.AIR.defaultBlockState(), BREAK_FLAGS);
            }
        }
    }

    public static double meets(Vec3 from, Vec3 unit, Vec3 middle, double radius, double reach) {
        Vec3 to = middle.subtract(from);
        double along = to.dot(unit);
        double off = to.lengthSqr() - along * along;
        double radiusSqr = radius * radius;
        if (off > radiusSqr) {
            return -1;
        }
        double entered = along - Math.sqrt(radiusSqr - off);
        double met = entered < 0 ? Math.max(0, along) : entered;
        return along < -radius || met > reach ? -1 : met;
    }
}
