package dev.skyliners.airframe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

final class LabPlan {
    private static final int TANK_BEHIND = 2;
    private static final double TANK_SPREAD = 0.6;
    static final double PANE = 1 / 16.0;
    private static final int HATCH_UP = 2;
    private static final int VITALS_UP = 3;
    static final double HALF_LENGTH = 3.0;
    static final double HALF_WIDTH = 1.375;
    static final double TURN_REACH = 3.0;
    private static final double TURN_ASIDE = 1.0;
    private static final double[] FEET_ALONG = {1.0, -0.3, -1.6, -2.5};
    private static final double FEET_ACROSS = 1.1;
    private static final double STEP = 0.25;
    private static final int PEBBLE_BEDS = 3;
    private static final int ROCKS = 3;
    private static final int GROWING = 8;
    private static final int GROWING_SPACING = 2;
    private static final Part[] GROWS = {
        Part.AZALEA, Part.FERN, Part.BOULDER, Part.LARGE_FERN, Part.FLOWERING_AZALEA, Part.FERN, Part.BOULDER};
    private static final float TALL_BOULDER = 0.5F;
    private static final int LICHENS = 6;
    private static final int LICHEN_FROM = 2;
    private static final int SPORE_BLOSSOMS = 2;
    private static final int SPACING = 3;
    private static final int POOL_ACROSS = 3;
    private static final int POOL_DEEP = 1;
    private static final double COUNTER_IN = 2.5;
    private static final double[][] COUNTER_RUNS = {{20, 75}, {285, 340}};
    private static final Part[][] ON_COUNTERS = {
        {Part.SCAN, Part.MICROSCOPE, Part.CENTRIFUGE, Part.SAMPLES},
        {Part.SPECIMENS, Part.SCAN, Part.MICROSCOPE, Part.SAMPLES}};
    private static final float BARE_CHANCE = 0.2F;
    private static final float PUSHED_BACK = 0.3F;
    private static final float PUSHED_ASIDE = 0.3F;
    private static final List<Vec3> OUTLINE = outline(HALF_LENGTH + PANE, HALF_WIDTH + PANE);
    private static final List<Vec3> FEET = feet();
    private static final List<Vec3> TURNING = outline(TURN_REACH + PANE, TURN_REACH + PANE);

    enum Part {
        TANK_GLASS, HATCH, VITALS, MOSS, POOL, PEBBLES, ROCK, BENCH, MICROSCOPE, SAMPLES, SCAN, STOOL,
        CENTRIFUGE, SPECIMENS, BIOREACTOR, HYDROPONICS, ALGAE, TOP, PARTITION, PIPE, CABINET, FEED_CABINET, SINK,
        MOSS_BED, FERN, LARGE_FERN, AZALEA, FLOWERING_AZALEA, BOULDER, LICHEN, SPORE_BLOSSOM
    }

    record Placed(BlockPos at, Part part, Direction facing, Set<Direction> sides) {
    }

    record Track(Vec3 from, Vec3 to, @Nullable Vec3 turn) {
    }

    record Plan(List<Placed> parts, @Nullable Track track, @Nullable BlockPos hatch, @Nullable BlockPos vitals) {
    }

    interface Room {
        boolean open(int x, int y, int z);

        boolean free(int x, int y, int z);

        boolean within(int x, int y, int z);

        boolean inside(int x, int y, int z);

        boolean beforeWindow(int x, int y, int z);
    }

    private final Room room;
    private final int floor;
    private final int top;
    private final double wall;
    private final int reach;
    private final Set<Long> tank = new HashSet<>();
    private final Set<BlockPos> laid = new HashSet<>();
    private final List<Placed> parts = new ArrayList<>();

    private LabPlan(Room room, int floor, int top, double wall) {
        this.room = room;
        this.floor = floor;
        this.top = top;
        this.wall = wall;
        this.reach = (int) Math.ceil(wall);
    }

    static Plan of(Room room, int floor, int top, double wall, RandomSource scatter) {
        LabPlan plan = new LabPlan(room, floor, top, wall);
        plan.findTank();
        Track track = plan.tank.isEmpty() ? null : plan.track();
        BlockPos hatch = track == null ? null : plan.hatch(track);
        if (hatch != null) {
            plan.lay(hatch, track, scatter);
        }
        plan.counters(scatter);
        if (hatch != null) {
            plan.watchers(hatch);
        }
        LabBays.lay(plan, room, floor, top, scatter);
        BlockPos vitals = hatch == null ? null : new BlockPos(hatch.getX(), floor + VITALS_UP, hatch.getZ());
        return new Plan(List.copyOf(plan.parts), hatch == null ? null : track, hatch, vitals);
    }

    private static List<Vec3> outline(double along, double across) {
        List<Vec3> points = new ArrayList<>();
        int steps = (int) Math.ceil(Math.max(along, across) / STEP);
        int side = 2 * steps + 1;
        for (int i = 0; i < side * side; i++) {
            double u = (i % side - steps) * STEP;
            double v = (i / side - steps) * STEP;
            if (u * u / (along * along) + v * v / (across * across) <= 1) {
                points.add(new Vec3(u, 0, v));
            }
        }
        points.addAll(List.of(new Vec3(along, 0, 0), new Vec3(-along, 0, 0), new Vec3(0, 0, across), new Vec3(0, 0, -across)));
        return points;
    }

    private static List<Vec3> feet() {
        List<Vec3> feet = new ArrayList<>();
        for (int i = 0; i < FEET_ALONG.length * 4; i++) {
            double along = FEET_ALONG[i / 4] * ((i & 1) == 0 ? 1 : -1);
            feet.add(new Vec3(along, 0, (i & 2) == 0 ? FEET_ACROSS : -FEET_ACROSS));
        }
        return feet;
    }

    private static long column(int x, int z) {
        return BlockPos.asLong(x, 0, z);
    }

    private static long column(BlockPos at) {
        return column(at.getX(), at.getZ());
    }

    private List<BlockPos> columns(int fromZ, int toZ) {
        List<BlockPos> columns = new ArrayList<>();
        int across = 2 * reach + 1;
        for (int i = 0; i < across * Math.max(0, toZ - fromZ + 1); i++) {
            columns.add(new BlockPos(i % across - reach, 0, fromZ + i / across));
        }
        return columns;
    }

    private void findTank() {
        int from = RocketLayout.SHAFT + TANK_BEHIND;
        int back = from;
        while (back < reach && room.open(0, floor + 1, back + 1)) {
            back++;
        }
        int roomBack = from;
        while (roomBack < reach && room.within(0, floor + 1, roomBack + 1)) {
            roomBack++;
        }
        int right = (int) (roomBack * TANK_SPREAD);
        for (BlockPos at : columns(from, back)) {
            if (at.getX() <= right && RocketRoom.offTheWays(at.getX(), at.getZ(), 0) && openColumn(at.getX(), at.getZ())) {
                tank.add(column(at));
            }
        }
    }

    private boolean openColumn(int x, int z) {
        for (int y = floor + 1; y <= top; y++) {
            if (!room.open(x, y, z) || !room.inside(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean inTank(int x, int z) {
        return tank.contains(column(x, z));
    }

    private Set<Direction> panes(int x, int z) {
        Set<Direction> panes = new HashSet<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int besideX = x + side.getStepX();
            int besideZ = z + side.getStepZ();
            if (!inTank(besideX, besideZ) && room.open(besideX, floor + 1, besideZ)) {
                panes.add(side);
            }
        }
        return panes;
    }

    private Set<Direction> skinBeside(int x, int z) {
        Set<Direction> skin = new HashSet<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!inTank(x + side.getStepX(), z + side.getStepZ()) && !room.open(x + side.getStepX(), floor + 1, z + side.getStepZ())) {
                skin.add(side);
            }
        }
        return skin;
    }

    private boolean inside(List<Vec3> outline, double x, double z) {
        for (Vec3 point : outline) {
            if (!inTank((int) Math.floor(x + point.x), (int) Math.floor(z + point.z))) {
                return false;
            }
        }
        return true;
    }

    private boolean fits(double x, double z) {
        return inside(OUTLINE, x, z) && inside(FEET, x, z);
    }

    @Nullable
    private Track track() {
        Track best = null;
        double bestScore = 0;
        for (double z = RocketLayout.SHAFT + TANK_BEHIND; z <= reach; z += STEP) {
            Track line = hatchable((int) Math.floor(z)) ? stretch(z) : null;
            double score = line == null ? 0 : line.from().distanceTo(line.to()) + (line.turn() != null ? reach : 0);
            if (line != null && (best == null || score > bestScore)) {
                best = line;
                bestScore = score;
            }
        }
        return best;
    }

    @Nullable
    private Track stretch(double z) {
        int steps = (int) Math.round(2 * reach / STEP);
        boolean[] fits = new boolean[steps + 1];
        for (int i = 0; i <= steps; i++) {
            fits[i] = fits(-reach + i * STEP, z);
        }
        int[] run = longestRun(fits);
        if (run == null) {
            return null;
        }
        double from = -reach + run[0] * STEP;
        double to = -reach + run[1] * STEP;
        double y = floor + 1;
        Vec3 turn = turn(from, to, z);
        return new Track(new Vec3(from, y, z), new Vec3(to, y, z), turn == null ? null : new Vec3(turn.x, y, turn.z));
    }

    @Nullable
    private static int[] longestRun(boolean[] values) {
        int[] best = null;
        int start = -1;
        for (int i = 0; i <= values.length; i++) {
            boolean on = i < values.length && values[i];
            if (on && start < 0) {
                start = i;
            }
            if (!on && start >= 0 && (best == null || i - 1 - start > best[1] - best[0])) {
                best = new int[]{start, i - 1};
            }
            start = on ? start : -1;
        }
        return best;
    }

    @Nullable
    private Vec3 turn(double from, double to, double z) {
        Vec3 middle = new Vec3((from + to) / 2, 0, z);
        Vec3 best = null;
        int alongs = (int) Math.round((to - from) / STEP) + 1;
        int asides = (int) Math.round(2 * TURN_ASIDE / STEP) + 1;
        for (int i = 0; i < alongs * asides; i++) {
            Vec3 at = new Vec3(from + i % alongs * STEP, 0, z - TURN_ASIDE + i / alongs * STEP);
            boolean nearer = best == null || at.distanceTo(middle) < best.distanceTo(middle);
            if (nearer && inside(TURNING, at.x, at.z) && reachable(at.x, z, at.z)) {
                best = at;
            }
        }
        return best;
    }

    private boolean reachable(double x, double fromZ, double toZ) {
        double step = Math.signum(toZ - fromZ) * STEP;
        for (double z = fromZ; step != 0 && Math.abs(z - fromZ) <= Math.abs(toZ - fromZ); z += step) {
            if (!fits(x, z)) {
                return false;
            }
        }
        return true;
    }

    private BlockPos hatch(Track track) {
        int z = (int) Math.floor(track.from().z);
        return new BlockPos(edge(z, -1), floor + HATCH_UP, z);
    }

    private boolean hatchable(int z) {
        int x = edge(z, -1);
        return x != Integer.MIN_VALUE && panes(x, z).equals(Set.of(Direction.EAST)) && room.free(x + 1, floor + 1, z);
    }

    private int edge(int z, int step) {
        for (int x = -step * reach; Math.abs(x) <= reach; x += step) {
            if (inTank(x, z)) {
                return x;
            }
        }
        return Integer.MIN_VALUE;
    }

    private void lay(BlockPos hatch, Track track, RandomSource scatter) {
        add(hatch, Part.HATCH, Direction.EAST, Set.of());
        add(new BlockPos(hatch.getX(), floor + VITALS_UP, hatch.getZ()), Part.VITALS, Direction.EAST, Set.of());
        laid.add(new BlockPos(hatch.getX() + 1, floor + 1, hatch.getZ()));
        for (long at : tank) {
            glass(BlockPos.getX(at), BlockPos.getZ(at));
        }
        Set<Long> swept = swept(track);
        List<BlockPos> growing = tankFloor(track, swept);
        grow(growing, scatter);
        lichen(swept, scatter);
        sporeBlossoms(track);
    }

    private void glass(int x, int z) {
        Set<Direction> panes = panes(x, z);
        if (panes.isEmpty()) {
            return;
        }
        for (int y = floor + 1; y <= top; y++) {
            add(new BlockPos(x, y, z), Part.TANK_GLASS, Direction.NORTH, panes);
        }
    }

    private List<BlockPos> tankFloor(Track track, Set<Long> swept) {
        List<BlockPos> inner = columns(-reach, reach).stream().filter(at -> inTank(at.getX(), at.getZ()) && panes(at.getX(), at.getZ()).isEmpty()).toList();
        List<BlockPos> rocks = apart(inner.stream().filter(at -> !swept.contains(column(at))).toList(), ROCKS);
        Set<Long> taken = new HashSet<>();
        rocks.forEach(at -> taken.add(column(at)));
        Set<Long> pool = pool(inner, taken, track);
        taken.addAll(pool);
        List<BlockPos> beds = apart(inner.stream().filter(at -> !taken.contains(column(at))).toList(), PEBBLE_BEDS);
        beds.forEach(at -> taken.add(column(at)));
        List<BlockPos> growing = apart(inner.stream().filter(at -> !swept.contains(column(at)) && !taken.contains(column(at))).toList(), GROWING,
            GROWING_SPACING);
        growing.forEach(at -> taken.add(column(at)));
        for (BlockPos at : inner) {
            if (!growing.contains(at)) {
                add(at.atY(floor + 1), floorPart(at, rocks, pool, beds), Direction.NORTH, Set.of());
            }
        }
        for (BlockPos rock : rocks) {
            add(rock.atY(floor + 2), Part.MOSS, Direction.NORTH, Set.of());
        }
        return growing;
    }

    private void grow(List<BlockPos> spots, RandomSource scatter) {
        for (int i = 0; i < spots.size(); i++) {
            BlockPos at = spots.get(i).atY(floor + 1);
            Part kind = GROWS[i % GROWS.length];
            if (kind == Part.BOULDER) {
                boulder(at, scatter.nextFloat() < TALL_BOULDER);
            } else {
                plant(at, kind);
            }
        }
    }

    private void plant(BlockPos at, Part kind) {
        add(at, Part.MOSS_BED, Direction.NORTH, Set.of());
        add(at.above(), kind, Direction.NORTH, Set.of());
        if (kind == Part.LARGE_FERN) {
            add(at.above(2), Part.TOP, Direction.NORTH, Set.of());
        }
    }

    private void boulder(BlockPos at, boolean tall) {
        int high = tall ? 2 : 1;
        for (int up = 0; up < high; up++) {
            add(at.above(up), Part.BOULDER, Direction.NORTH, Set.of());
        }
        add(at.above(high), Part.MOSS, Direction.NORTH, Set.of());
    }

    private void lichen(Set<Long> swept, RandomSource scatter) {
        List<BlockPos> walls = columns(-reach, reach).stream()
            .filter(at -> inTank(at.getX(), at.getZ()) && !swept.contains(column(at)) && !skinBeside(at.getX(), at.getZ()).isEmpty()).toList();
        for (BlockPos at : apart(walls, LICHENS, GROWING_SPACING)) {
            List<Integer> rows = IntStream.range(floor + LICHEN_FROM, top).filter(y -> !room.beforeWindow(at.getX(), y, at.getZ())).boxed().toList();
            if (!rows.isEmpty()) {
                add(at.atY(rows.get(scatter.nextInt(rows.size()))), Part.LICHEN, Direction.NORTH, skinBeside(at.getX(), at.getZ()));
            }
        }
    }

    private void sporeBlossoms(Track track) {
        for (int i = 1; i <= SPORE_BLOSSOMS; i++) {
            Vec3 over = track.from().lerp(track.to(), i / (SPORE_BLOSSOMS + 1.0));
            add(new BlockPos((int) Math.floor(over.x), top, (int) Math.floor(over.z)), Part.SPORE_BLOSSOM, Direction.NORTH, Set.of());
        }
    }

    private static Part floorPart(BlockPos at, List<BlockPos> rocks, Set<Long> pool, List<BlockPos> beds) {
        if (rocks.contains(at)) {
            return Part.ROCK;
        }
        if (pool.contains(column(at))) {
            return Part.POOL;
        }
        return beds.contains(at) ? Part.PEBBLES : Part.MOSS;
    }

    private Set<Long> swept(Track track) {
        Set<Long> swept = new HashSet<>();
        double z = track.from().z;
        for (double x = track.from().x; x <= track.to().x; x += STEP) {
            sweep(swept, OUTLINE, x, z);
            sweep(swept, FEET, x, z);
        }
        if (track.turn() != null) {
            sweep(swept, TURNING, track.turn().x, track.turn().z);
        }
        return swept;
    }

    private static void sweep(Set<Long> swept, List<Vec3> outline, double x, double z) {
        for (Vec3 point : outline) {
            swept.add(column((int) Math.floor(x + point.x), (int) Math.floor(z + point.z)));
        }
    }

    private static List<BlockPos> apart(List<BlockPos> candidates, int most) {
        return apart(candidates, most, SPACING);
    }

    private static List<BlockPos> apart(List<BlockPos> candidates, int most, int spacing) {
        List<BlockPos> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator.comparingInt((BlockPos at) -> -at.getZ()).thenComparingInt(at -> Math.abs(at.getX())).thenComparingInt(BlockPos::getX));
        List<BlockPos> chosen = new ArrayList<>();
        for (BlockPos candidate : sorted) {
            boolean clear = chosen.stream().allMatch(other -> other.distManhattan(candidate) >= spacing);
            if (chosen.size() < most && clear) {
                chosen.add(candidate);
            }
        }
        return chosen;
    }

    private Set<Long> pool(List<BlockPos> inner, Set<Long> taken, Track track) {
        Set<Long> open = new HashSet<>();
        for (BlockPos at : inner) {
            if (!taken.contains(column(at))) {
                open.add(column(at));
            }
        }
        int middle = (int) Math.floor((track.from().x + track.to().x) / 2);
        for (int z = reach; z >= -reach; z--) {
            Set<Long> pool = poolAt(middle - POOL_ACROSS / 2, z, open);
            if (pool != null) {
                return pool;
            }
        }
        return Set.of();
    }

    @Nullable
    private static Set<Long> poolAt(int fromX, int fromZ, Set<Long> open) {
        Set<Long> pool = new HashSet<>();
        for (int i = 0; i < POOL_ACROSS * POOL_DEEP; i++) {
            long at = column(fromX + i % POOL_ACROSS, fromZ + i / POOL_ACROSS);
            if (!open.contains(at)) {
                return null;
            }
            pool.add(at);
        }
        return pool;
    }

    private void counters(RandomSource scatter) {
        double out = wall - COUNTER_IN;
        List<List<BlockPos>> runs = new ArrayList<>();
        List<BlockPos> fronts = new ArrayList<>();
        for (double[] ends : COUNTER_RUNS) {
            List<BlockPos> run = RocketRoom.run(floor + 1, out, ends[0], ends[1]).stream()
                .filter(at -> room.free(at.getX(), at.getY(), at.getZ())).toList();
            runs.add(run);
            run.forEach(at -> fronts.add(at.relative(counterFacing(at))));
        }
        for (int side = 0; side < runs.size(); side++) {
            List<BlockPos> run = runs.get(side);
            for (int unit = 0; unit < run.size(); unit++) {
                counter(run.get(unit), ON_COUNTERS[side][unit % ON_COUNTERS[side].length], scatter, fronts);
            }
        }
        fronts.forEach(this::keepClear);
    }

    private static Direction counterFacing(BlockPos at) {
        return RocketRoom.inward(RocketRoom.roundOf(at.getX(), at.getZ()));
    }

    private void counter(BlockPos at, Part on, RandomSource scatter, List<BlockPos> fronts) {
        Direction facing = counterFacing(at);
        add(at, Part.BENCH, facing, Set.of());
        boolean kept = on == Part.MICROSCOPE || on == Part.CENTRIFUGE;
        boolean bare = !kept && scatter.nextFloat() < BARE_CHANCE;
        if (!bare && room.free(at.getX(), at.getY() + 1, at.getZ())) {
            add(at.above(), on, facing, Set.of());
        }
        if (on == Part.MICROSCOPE) {
            stool(at.relative(facing), facing, scatter, fronts);
        }
    }

    private void stool(BlockPos before, Direction facing, RandomSource scatter, List<BlockPos> fronts) {
        float pushed = scatter.nextFloat();
        BlockPos left = before;
        if (pushed < PUSHED_BACK) {
            left = before.relative(facing);
        } else if (pushed < PUSHED_BACK + PUSHED_ASIDE) {
            left = before.relative(scatter.nextBoolean() ? facing.getClockWise() : facing.getCounterClockWise());
        }
        if (fronts.contains(left) && !left.equals(before) || !place(left, Part.STOOL, Direction.NORTH, Set.of())) {
            place(before, Part.STOOL, Direction.NORTH, Set.of());
        }
    }

    private void watchers(BlockPos hatch) {
        int x = hatch.getX() + 1;
        for (int side = -1; side <= 1; side += 2) {
            int z = hatch.getZ() + side;
            if (room.free(x, floor + 1, z)) {
                add(new BlockPos(x, floor + 1, z), Part.STOOL, Direction.NORTH, Set.of());
            }
        }
    }

    private void add(BlockPos at, Part part, Direction facing, Set<Direction> sides) {
        if (room.open(at.getX(), at.getY(), at.getZ()) && laid.add(at)) {
            parts.add(new Placed(at, part, facing, Set.copyOf(sides)));
        }
    }

    boolean placeable(BlockPos at) {
        return room.free(at.getX(), at.getY(), at.getZ()) && !laid.contains(at);
    }

    boolean place(BlockPos at, Part part, Direction facing, Set<Direction> ways) {
        if (!placeable(at)) {
            return false;
        }
        add(at, part, facing, ways);
        return true;
    }

    boolean placeTall(BlockPos at, Part part, Direction facing) {
        if (!placeable(at) || !placeable(at.above())) {
            return false;
        }
        add(at, part, facing, Set.of());
        add(at.above(), Part.TOP, facing, Set.of());
        return true;
    }

    void keepClear(BlockPos at) {
        laid.add(at);
    }
}
