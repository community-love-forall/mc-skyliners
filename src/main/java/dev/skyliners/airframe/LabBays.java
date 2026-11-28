package dev.skyliners.airframe;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

final class LabBays {
    private static final int BAY_IN = RocketLayout.SHAFT + 2;
    private static final int[] PLACES = {-2, -1, 1, 2};
    private static final int[] WET_PLACES = {2, 1, -1, -2};
    private static final int PARTITION_AT = 3;
    static final int PARTITION_ROWS = 3;
    private static final int PARTITION_NARROWEST = 2;
    private static final int SINK_AT = 1;
    private static final float GAP_CHANCE = 0.15F;
    private static final float CABINET_CHANCE = 0.1F;
    private static final float ALGAE_CHANCE = 0.1F;
    private static final float BIOREACTOR_CHANCE = 0.1F;
    private static final float JARS_CHANCE = 0.5F;
    private static final float BARE_CHANCE = 0.25F;
    private static final float STOOL_CHANCE = 0.35F;
    private static final LabPlan.Part[] ON_BENCHES = {LabPlan.Part.SPECIMENS, LabPlan.Part.SAMPLES, LabPlan.Part.SCAN, LabPlan.Part.MICROSCOPE,
        LabPlan.Part.CENTRIFUGE};
    private static final float[] BENCH_WEIGHTS = {0.35F, 0.25F, 0.15F, 0.1F, 0.15F};
    private static final int CENTRIFUGES = 2;
    private static final int PIPE_FROM = 3;

    private enum Row {
        WALL, AISLE, OUTWARD, INWARD
    }

    private final LabPlan plan;
    private final LabPlan.Room room;
    private final int floor;
    private final int top;
    private final RandomSource scatter;
    private int centrifuges;

    private LabBays(LabPlan plan, LabPlan.Room room, int floor, int top, RandomSource scatter) {
        this.plan = plan;
        this.room = room;
        this.floor = floor;
        this.top = top;
        this.scatter = scatter;
    }

    static void lay(LabPlan plan, LabPlan.Room room, int floor, int top, RandomSource scatter) {
        LabBays bays = new LabBays(plan, room, floor, top, scatter);
        bays.foodLab();
        bays.wetBench();
    }

    private void foodLab() {
        int outer = outermost(-1);
        if (outer < BAY_IN) {
            return;
        }
        partition(-PARTITION_AT);
        partition(PARTITION_AT);
        boolean algaeInFront = scatter.nextBoolean();
        List<BlockPos> piped = new ArrayList<>();
        for (int out = outer; out >= BAY_IN; out--) {
            foodRow(-out, row(outer - out), algaeInFront, piped);
        }
        pipes(piped);
    }

    private void foodRow(int x, Row row, boolean algaeInFront, List<BlockPos> piped) {
        if (row == Row.AISLE) {
            return;
        }
        for (int z : PLACES) {
            foodPlace(new BlockPos(x, floor + 1, z), row, algaeInFront, piped);
        }
    }

    private void foodPlace(BlockPos at, Row row, boolean algaeInFront, List<BlockPos> piped) {
        Direction facing = facing(-1, row);
        LabPlan.Part part = row == Row.WALL ? onWall(at.getZ(), algaeInFront) : drawn(scatter.nextFloat());
        if (part == LabPlan.Part.CABINET) {
            plan.place(at, part, facing, Set.of());
            return;
        }
        boolean piping = part == LabPlan.Part.BIOREACTOR || part == LabPlan.Part.ALGAE;
        if (part != null && plan.placeTall(at, part, facing) && piping) {
            piped.add(at.above(PIPE_FROM - 1));
        }
    }

    private static LabPlan.Part onWall(int z, boolean algaeInFront) {
        if (Math.abs(z) == 1) {
            return LabPlan.Part.BIOREACTOR;
        }
        return (z < 0) == algaeInFront ? LabPlan.Part.ALGAE : LabPlan.Part.HYDROPONICS;
    }

    @Nullable
    private static LabPlan.Part drawn(float draw) {
        float[] chances = {GAP_CHANCE, CABINET_CHANCE, ALGAE_CHANCE, BIOREACTOR_CHANCE};
        LabPlan.Part[] parts = {null, LabPlan.Part.CABINET, LabPlan.Part.ALGAE, LabPlan.Part.BIOREACTOR};
        float below = 0;
        for (int kind = 0; kind < chances.length; kind++) {
            below += chances[kind];
            if (draw < below) {
                return parts[kind];
            }
        }
        return LabPlan.Part.HYDROPONICS;
    }

    private void partition(int z) {
        int out = BAY_IN;
        while (open(-out, z, PARTITION_ROWS)) {
            out++;
        }
        if (out - BAY_IN < PARTITION_NARROWEST) {
            return;
        }
        for (int across = BAY_IN; across < out; across++) {
            for (int up = 1; up <= PARTITION_ROWS; up++) {
                plan.place(new BlockPos(-across, floor + up, z), LabPlan.Part.PARTITION, Direction.NORTH, Set.of());
            }
        }
    }

    private void wetBench() {
        int outer = outermost(1);
        boolean fed = false;
        for (int out = outer; out >= BAY_IN; out--) {
            fed = wetRow(out, row(outer - out), fed);
        }
    }

    private boolean wetRow(int x, Row row, boolean fed) {
        boolean laid = fed;
        if (row == Row.AISLE) {
            return laid;
        }
        for (int z : WET_PLACES) {
            laid |= wetPlace(new BlockPos(x, floor + 1, z), row, !laid);
        }
        return laid;
    }

    private boolean wetPlace(BlockPos at, Row row, boolean feed) {
        Direction facing = facing(1, row);
        if (row != Row.WALL) {
            bench(at, facing);
            return false;
        }
        plan.keepClear(at.relative(facing));
        if (at.getZ() == SINK_AT) {
            plan.place(at, LabPlan.Part.SINK, facing, Set.of());
            return false;
        }
        boolean laid = plan.place(at, feed ? LabPlan.Part.FEED_CABINET : LabPlan.Part.CABINET, facing, Set.of());
        if (laid && scatter.nextFloat() < JARS_CHANCE) {
            plan.place(at.above(), LabPlan.Part.SPECIMENS, facing, Set.of());
        }
        return laid && feed;
    }

    private void bench(BlockPos at, Direction facing) {
        if (!plan.place(at, LabPlan.Part.BENCH, facing, Set.of())) {
            return;
        }
        if (scatter.nextFloat() >= BARE_CHANCE) {
            plan.place(at.above(), onBench(), facing, Set.of());
        }
        if (scatter.nextFloat() < STOOL_CHANCE) {
            BlockPos before = at.relative(facing);
            BlockPos pushed = before.offset(0, 0, scatter.nextInt(3) - 1);
            plan.place(pushed.getZ() == 0 ? before : pushed, LabPlan.Part.STOOL, Direction.NORTH, Set.of());
        }
    }

    private LabPlan.Part onBench() {
        float draw = scatter.nextFloat();
        int kind = 0;
        while (kind < ON_BENCHES.length - 1 && draw >= BENCH_WEIGHTS[kind]) {
            draw -= BENCH_WEIGHTS[kind];
            kind++;
        }
        if (ON_BENCHES[kind] != LabPlan.Part.CENTRIFUGE) {
            return ON_BENCHES[kind];
        }
        centrifuges++;
        return centrifuges > CENTRIFUGES ? LabPlan.Part.SPECIMENS : LabPlan.Part.CENTRIFUGE;
    }

    private void pipes(List<BlockPos> hubs) {
        Set<BlockPos> run = new LinkedHashSet<>();
        for (BlockPos hub : hubs) {
            List<BlockPos> rise = new ArrayList<>();
            for (int y = hub.getY(); y <= top; y++) {
                rise.add(hub.atY(y));
            }
            if (rise.stream().allMatch(plan::placeable)) {
                run.addAll(rise);
            }
        }
        List<BlockPos> risen = run.stream().filter(at -> at.getY() == top).toList();
        for (BlockPos column : risen) {
            along(run, column.getX(), Math.min(0, column.getZ()), Math.max(0, column.getZ()));
        }
        int outer = risen.stream().mapToInt(at -> -at.getX()).max().orElse(0);
        for (int out = outer; out >= BAY_IN; out--) {
            along(run, -out, 0, 0);
        }
        for (BlockPos at : run) {
            plan.place(at, LabPlan.Part.PIPE, Direction.NORTH, ways(at, run, hubs));
        }
    }

    private void along(Set<BlockPos> run, int x, int fromZ, int toZ) {
        for (int z = fromZ; z <= toZ; z++) {
            BlockPos at = new BlockPos(x, top, z);
            if (plan.placeable(at)) {
                run.add(at);
            }
        }
    }

    private Set<Direction> ways(BlockPos at, Set<BlockPos> run, List<BlockPos> hubs) {
        Set<Direction> ways = EnumSet.noneOf(Direction.class);
        for (Direction way : Direction.values()) {
            if (run.contains(at.relative(way))) {
                ways.add(way);
            }
        }
        if (hubs.contains(at)) {
            ways.add(Direction.DOWN);
        }
        long beside = ways.stream().filter(way -> way.getAxis().isHorizontal()).count();
        if (at.getY() == top && beside < 2) {
            ways.add(Direction.UP);
        }
        return ways;
    }

    private int outermost(int side) {
        int out = BAY_IN - 1;
        while (standing(side * (out + 1))) {
            out++;
        }
        return out;
    }

    private boolean standing(int x) {
        for (int z = PLACES[0]; z <= PLACES[PLACES.length - 1]; z++) {
            if (!room.free(x, floor + 1, z) || !room.free(x, floor + 2, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean open(int x, int z, int rows) {
        for (int up = 1; up <= rows; up++) {
            if (!plan.placeable(new BlockPos(x, floor + up, z))) {
                return false;
            }
        }
        return true;
    }

    private static Row row(int fromWall) {
        if (fromWall == 0) {
            return Row.WALL;
        }
        return switch ((fromWall - 1) % 3) {
            case 0 -> Row.AISLE;
            case 1 -> Row.OUTWARD;
            default -> Row.INWARD;
        };
    }

    private static Direction facing(int side, Row row) {
        Direction in = side < 0 ? Direction.EAST : Direction.WEST;
        return row == Row.OUTWARD ? in.getOpposite() : in;
    }
}
