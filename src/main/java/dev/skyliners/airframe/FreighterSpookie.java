package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.spookie.SpookieHammockBlock;
import dev.skyliners.spookie.SpookieHammockBlockEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class FreighterSpookie {
    private static final double[][] HAMMOCK_SPOTS = {{240, 13}, {240, 12}, {235, 14}, {245, 12}, {240, 15}, {230, 13}};
    private static final int QUARTERS = 240;
    private static final int[] ROOMS = {300, 0, 120, 180};
    private static final double[] RING_RADII = {4.5, 5, 4};
    private static final int RING_STEP = 15;
    private static final double INTO_ROOM = FreighterLayout.CORRIDOR + 2.5;
    private static final int REST_HOME = 600;
    private static final int REST_ROOM = 160;
    private static final double SAMPLE = 0.25;
    private static final double REACH = 0.45;
    private static final double[][] CORNERS = {{-REACH, -REACH}, {-REACH, REACH}, {REACH, -REACH}, {REACH, REACH}};

    private final HullLayout layout;
    private final int deck;

    private FreighterSpookie(HullLayout layout, int deck) {
        this.layout = layout;
        this.deck = deck;
    }

    static void build(HullLayout layout, int deck) {
        if (SkylinersConfig.FREIGHTER_SPOOKIE.get()) {
            new FreighterSpookie(layout, deck).lay();
        }
    }

    private void lay() {
        BlockPos hammock = hammockSpot();
        if (hammock == null) {
            return;
        }
        List<BlockPos> stops = new ArrayList<>();
        List<Integer> rests = new ArrayList<>();
        BlockPos home = hammock.north();
        stops.add(home);
        rests.add(REST_HOME);
        if (!roundTheRing(home, stops, rests)) {
            return;
        }
        SpookieHammockBlock block = SkylinersRegistry.SPOOKIE_HAMMOCK.get();
        BlockState sling = block.defaultBlockState().setValue(SpookieHammockBlock.FACING, Direction.NORTH);
        layout.set(hammock.getX(), hammock.getY(), hammock.getZ(), sling);
        for (boolean clockwise : new boolean[]{true, false}) {
            BlockPos post = SpookieHammockBlock.postAt(hammock, Direction.NORTH, clockwise);
            layout.set(post.getX(), post.getY(), post.getZ(), SpookieHammockBlock.post(block, Direction.NORTH, clockwise));
        }
        List<BlockPos> offsets = stops.stream().map(stop -> stop.subtract(hammock)).toList();
        layout.fit(hammock, (blockEntity, rotation) -> keeper(blockEntity, rotation, offsets, rests));
    }

    private static void keeper(BlockEntity blockEntity, Rotation rotation, List<BlockPos> offsets, List<Integer> rests) {
        if (blockEntity instanceof SpookieHammockBlockEntity keeper) {
            keeper.configure(offsets, rests, rotation);
        }
    }

    @Nullable
    private BlockPos hammockSpot() {
        for (double[] spot : HAMMOCK_SPOTS) {
            BlockPos at = out(spot[0], spot[1]);
            boolean hangs = clear(at.west(), 2) && clear(at, 2) && clear(at.east(), 2);
            if (hangs && clear(at.north(), 3)) {
                return at;
            }
        }
        return null;
    }

    private record RingStop(int bearing, BlockPos at) {
    }

    private boolean roundTheRing(BlockPos home, List<BlockPos> stops, List<Integer> rests) {
        BlockPos door = out(QUARTERS, INTO_ROOM);
        for (double radius : RING_RADII) {
            List<RingStop> ring = ring(radius);
            if (ring != null && walkable(home, door) && walkable(door, ring.get(0).at())) {
                addRing(ring, door, stops, rests);
                return true;
            }
        }
        return false;
    }

    private void addRing(List<RingStop> ring, BlockPos door, List<BlockPos> stops, List<Integer> rests) {
        stops.add(door);
        rests.add(0);
        for (RingStop stop : ring) {
            stops.add(stop.at());
            rests.add(0);
            lookIn(stop, stops, rests);
        }
        stops.add(ring.get(0).at());
        rests.add(0);
        stops.add(door);
        rests.add(0);
    }

    private void lookIn(RingStop stop, List<BlockPos> stops, List<Integer> rests) {
        boolean room = Arrays.stream(ROOMS).anyMatch(bearing -> bearing == Math.floorMod(stop.bearing(), 360));
        BlockPos inside = out(stop.bearing(), INTO_ROOM);
        if (room && walkable(stop.at(), inside)) {
            stops.add(inside);
            rests.add(REST_ROOM);
            stops.add(stop.at());
            rests.add(0);
        }
    }

    @Nullable
    private List<RingStop> ring(double radius) {
        List<RingStop> ring = new ArrayList<>();
        for (int turned = 0; turned < 360; turned += RING_STEP) {
            RingStop stop = new RingStop(QUARTERS + turned, out(QUARTERS + turned, radius));
            if (ring.isEmpty() || !ring.get(ring.size() - 1).at().equals(stop.at())) {
                ring.add(stop);
            }
        }
        for (int stop = 0; stop < ring.size(); stop++) {
            if (!walkable(ring.get(stop).at(), ring.get((stop + 1) % ring.size()).at())) {
                return null;
            }
        }
        return ring;
    }

    private BlockPos out(double bearing, double distance) {
        double turn = Math.toRadians(bearing);
        return new BlockPos((int) Math.round(Math.sin(turn) * distance), deck + 1, (int) Math.round(-Math.cos(turn) * distance));
    }

    private boolean walkable(BlockPos from, BlockPos to) {
        Vec3 start = Vec3.atBottomCenterOf(from);
        Vec3 end = Vec3.atBottomCenterOf(to);
        int steps = Math.max(1, (int) Math.ceil(start.distanceTo(end) / SAMPLE));
        for (int step = 0; step <= steps; step++) {
            if (!standsAt(start.lerp(end, step / (double) steps))) {
                return false;
            }
        }
        return true;
    }

    private boolean standsAt(Vec3 at) {
        for (double[] corner : CORNERS) {
            if (!clear(BlockPos.containing(at.x + corner[0], deck + 1, at.z + corner[1]), 3)) {
                return false;
            }
        }
        return true;
    }

    private boolean clear(BlockPos at, int rows) {
        if (layout.isOpen(at.getX(), deck, at.getZ())) {
            return false;
        }
        for (int row = 1; row <= rows; row++) {
            if (!layout.isOpen(at.getX(), deck + row, at.getZ())) {
                return false;
            }
        }
        return true;
    }
}
