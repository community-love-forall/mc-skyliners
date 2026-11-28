package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.AisleCarpetBlock;
import dev.skyliners.block.BallRackBlock;
import dev.skyliners.block.BarCounterBlock;
import dev.skyliners.block.CabinCarpetBlock;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.CabinWindowBlock;
import dev.skyliners.block.CoffeeMachineBlock;
import dev.skyliners.block.DisplayShelfBlock;
import dev.skyliners.block.GalleyBlock;
import dev.skyliners.block.GlassBackboardBlock;
import dev.skyliners.block.GymBenchBlock;
import dev.skyliners.block.GymFloorBlock;
import dev.skyliners.block.HoopBlock;
import dev.skyliners.block.PassengerScreenBlock;
import dev.skyliners.block.PlanterBlock;
import dev.skyliners.block.PoolCopingBlock;
import dev.skyliners.block.PoolMosaicBlock;
import dev.skyliners.block.RungLadderBlock;
import dev.skyliners.block.ScoreboardBlock;
import dev.skyliners.block.SeatConsoleBlock;
import java.util.HashSet;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

final class CabinFitOut {
    static final double[] BUSINESS = {13.5, 17.5};
    static final double[] POOL = {18.0, 23.0};
    static final double[] GYM = {27.5, 47.5};
    static final double[] LOUNGE = {52.0, 58.5};
    private static final double BUSINESS_PITCH = 1.5;
    private static final int BUSINESS_SEATS = 2;
    static final double BULKHEAD_AHEAD = 0.5;
    private static final int EYES = 2;
    private static final int ROW_SEATS = 2;
    private static final double ROW_REACH = 2.5;
    private static final int WALL_SPACING = 8;
    private static final int BAR_COFFEE = 2;
    private static final int LANE_WIDTH = 3;
    private static final int BOTTLE_SPACING = 4;

    private final AirframeLayout layout;
    private final int floor;
    private final Set<BlockPos> seats = new HashSet<>();

    CabinFitOut(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
    }

    void apply() {
        businessClass(from(BUSINESS), to(BUSINESS));
        pool(from(POOL), to(POOL));
        gym(from(GYM), to(GYM));
        new DutyFreeKiosk(layout).apply(from(LOUNGE), to(LOUNGE));
        lounge(from(LOUNGE), to(LOUNGE));
        new CabinDividers(layout).apply();
        new TailDen(layout).apply(from(LOUNGE), to(LOUNGE));
        new CabinDecor(layout).apply();
        screens();
        layout.joinAll();
    }

    static boolean lockersFit(double metres) {
        return metres < GYM[0] || metres > GYM[1];
    }

    private int from(double[] zone) {
        return (int) Math.ceil(zone[0] * layout.scale());
    }

    private int to(double[] zone) {
        return (int) Math.floor(zone[1] * layout.scale());
    }

    private boolean seat(int x, int z, BlockState seat) {
        if (!layout.seat(x, floor + 1, z, seat)) {
            return false;
        }
        seats.add(new BlockPos(x, floor + 1, z));
        return true;
    }

    private void bench(int x, int z, BlockState bench) {
        if (layout.isOpen(x, floor + 1, z) && !layout.besideWindow(x, floor + 1, z)) {
            layout.set(x, floor + 1, z, bench);
            seats.add(new BlockPos(x, floor + 1, z));
        }
    }

    private int narrowest(int fromZ, int toZ) {
        int width = Integer.MAX_VALUE;
        for (int z = fromZ; z <= toZ; z++) {
            width = Math.min(width, layout.openHalfWidth(floor + 1, z));
        }
        return width;
    }

    private void businessClass(int fromZ, int toZ) {
        int width = narrowest(fromZ, toZ);
        int pitch = Math.max(3, (int) Math.round(BUSINESS_PITCH * layout.scale()));
        if (width < 3 || toZ - fromZ + 1 < pitch) {
            return;
        }
        BlockState seat = CabinSeatBlock.seat(SkylinersRegistry.BUSINESS_SEAT.get(), DyeColor.GRAY, Direction.NORTH);
        BlockState console = SkylinersRegistry.SEAT_CONSOLE.get().defaultBlockState().setValue(SeatConsoleBlock.FACING, Direction.NORTH);
        int aisle = width;
        int bulkhead = (int) Math.floor((BUSINESS[0] - BULKHEAD_AHEAD) * layout.scale()) + CabinDividers.SNAP;
        for (int z = Math.max(fromZ + pitch - 2, bulkhead + pitch); z + 1 <= toZ; z += pitch) {
            for (int side : new int[]{1, -1}) {
                for (int k = 0, x = width - 1; k < BUSINESS_SEATS && x - 1 >= 1; k++, x -= 2) {
                    seat(side * x, z, seat);
                    layout.furnish(side * (x + 1), floor + 1, z, console);
                    layout.furnish(side * (x - 1), floor + 1, z, console);
                    aisle = Math.min(aisle, x - 2);
                }
            }
        }
        carpet(fromZ, toZ, width, aisle, DyeColor.BLUE);
        for (int z = fromZ + 1; z <= toZ; z += 4) {
            hangLight(0, z, 7);
        }
    }

    private void carpet(int fromZ, int toZ, int width, int aisle, DyeColor colour) {
        BlockState carpet = CabinCarpetBlock.carpet(SkylinersRegistry.CABIN_CARPET.get(), colour);
        BlockState runner = CabinCarpetBlock.carpet(SkylinersRegistry.AISLE_CARPET.get(), colour);
        for (int z = fromZ; z <= toZ; z++) {
            for (int x = -width; x <= width; x++) {
                boolean edge = aisle > 0 && aisle < width && Math.abs(x) == aisle;
                layout.furnish(x, floor + 1, z, edge ? runner.setValue(AisleCarpetBlock.FACING, x > 0 ? Direction.EAST : Direction.WEST) : carpet);
            }
        }
    }

    private void pool(int fromZ, int toZ) {
        int width = narrowest(fromZ, toZ);
        int basin = width - 2;
        if (basin < 1 || toZ - fromZ < 6) {
            return;
        }
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState tile = SkylinersRegistry.POOL_MOSAIC.get().defaultBlockState();
        BlockState lane = tile.setValue(PoolMosaicBlock.LINE, true);
        BlockState deck = SkylinersRegistry.POOL_DECK_TILE.get().defaultBlockState();
        BlockState glass = SkylinersRegistry.HULL_GLASS.get().defaultBlockState();
        for (int z = fromZ; z <= toZ; z++) {
            for (int x = -width; x <= width; x++) {
                boolean inBasin = Math.abs(x) <= basin && z >= fromZ + 2 && z <= toZ - 2;
                boolean rim = !inBasin && Math.abs(x) <= basin + 1 && z >= fromZ + 1 && z <= toZ - 1;
                if (inBasin) {
                    fillBasin(x, z, water);
                } else {
                    layout.refloor(x, floor, z, rim ? coping(x, z, basin, fromZ, toZ) : deck);
                }
            }
        }
        BlockState light = SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState();
        for (int z = fromZ + 1; z <= toZ - 1; z++) {
            boolean endWall = z == fromZ + 1 || z == toZ - 1;
            for (int x = -basin - 1; x <= basin + 1; x++) {
                boolean laneMiddle = endWall && Math.abs(x) <= basin && x % LANE_WIDTH == 0;
                poolWall(x, z, laneMiddle ? lane : tile, glass, light);
            }
        }
        for (int z = fromZ + 2; z <= toZ - 2; z++) {
            for (int x = -basin; x <= basin; x++) {
                int y = floor;
                while (isWater(x, y, z) || layout.stateAt(x, y, z).is(glass.getBlock())) {
                    y--;
                }
                for (; layout.isOpen(x, y, z); y--) {
                    layout.set(x, y, z, glass);
                }
                layout.glaze(x, y, z);
            }
        }
        BlockState board = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        layout.furnish(0, floor + 1, fromZ + 1, deck);
        layout.furnish(0, floor + 1, fromZ + 2, board);
        layout.furnish(0, floor + 1, fromZ + 3, board);
        BlockState step = SkylinersRegistry.POOL_STEPS.get().defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH)
            .setValue(StairBlock.WATERLOGGED, true);
        for (int x = -1; x <= 1; x++) {
            if (isWater(x, floor, toZ - 2)) {
                layout.set(x, floor, toZ - 2, step);
            }
        }
        for (int x : new int[]{-width, width}) {
            BlockState planter = PlanterBlock.planted(SkylinersRegistry.PLANTER.get(), PlanterBlock.Plant.GREENERY, x > 0 ? Direction.WEST : Direction.EAST);
            layout.furnish(x, floor + 1, fromZ, planter);
            layout.furnish(x, floor + 1, toZ, planter);
        }
        for (int z = fromZ + 2; z <= toZ - 2; z += 5) {
            hangLight(-basin / 2, z, 6);
            hangLight(basin / 2, z, 6);
        }
    }

    private void fillBasin(int x, int z, BlockState water) {
        layout.refloor(x, floor, z, water);
        for (int y = floor - 1; y >= floor - 3 && layout.isOpen(x, y, z); y--) {
            layout.furnish(x, y, z, water);
        }
    }

    private void poolWall(int x, int z, BlockState wall, BlockState glass, BlockState light) {
        for (int y = floor - 4; y < floor; y++) {
            if (layout.isOpen(x, y, z) && touchesWater(x, y, z)) {
                boolean lit = y == floor - 1 && Math.floorMod(Math.abs(x) + z, 4) == 0;
                layout.furnish(x, y, z, isWater(x, y + 1, z) ? glass : lit ? light : wall);
            }
        }
    }

    private static BlockState coping(int x, int z, int basin, int fromZ, int toZ) {
        BlockState coping = SkylinersRegistry.POOL_COPING.get().defaultBlockState();
        boolean side = Math.abs(x) == basin + 1;
        boolean end = z == fromZ + 1 || z == toZ - 1;
        if (side && end) {
            return coping.setValue(PoolCopingBlock.CORNER, true);
        }
        Direction overWater = side ? (x > 0 ? Direction.WEST : Direction.EAST) : z == fromZ + 1 ? Direction.SOUTH : Direction.NORTH;
        return coping.setValue(PoolCopingBlock.FACING, overWater);
    }

    private boolean isWater(int x, int y, int z) {
        return layout.stateAt(x, y, z).is(Blocks.WATER);
    }

    private boolean touchesWater(int x, int y, int z) {
        return isWater(x + 1, y, z) || isWater(x - 1, y, z) || isWater(x, y + 1, z)
            || isWater(x, y, z + 1) || isWater(x, y, z - 1);
    }

    private void gym(int fromZ, int toZ) {
        int width = narrowest(fromZ, toZ);
        if (width < 3 || toZ - fromZ < 10) {
            return;
        }
        int middle = (fromZ + toZ) / 2;
        BlockState boards = SkylinersRegistry.GYM_FLOOR.get().defaultBlockState();
        BlockState line = boards.setValue(GymFloorBlock.LINE, true);
        double circle = Math.min(3, width - 1);
        for (int z = fromZ; z <= toZ; z++) {
            for (int x = -width; x <= width; x++) {
                boolean boundary = (Math.abs(x) == width - 1 && z >= fromZ + 1 && z <= toZ - 1)
                    || ((z == fromZ + 1 || z == toZ - 1) && Math.abs(x) <= width - 1);
                boolean centre = z == middle || Math.abs(Math.hypot(x, z - middle) - circle) < 0.5;
                layout.refloor(x, floor, z, boundary || centre ? line : boards);
            }
        }

        if (layout.ceiling(0, fromZ) >= floor + 7) {
            hoop(fromZ, Direction.SOUTH, HoopBlock.Team.HOME);
            hoop(toZ, Direction.NORTH, HoopBlock.Team.GUEST);
        }
        BlockState rack = SkylinersRegistry.BALL_RACK.get().defaultBlockState().setValue(BallRackBlock.FACING, Direction.EAST);
        layout.furnish(-width, floor + 1, fromZ + 1, rack);
        layout.furnish(-width, floor + 1, toZ - 1, rack);

        BlockState bars = SkylinersRegistry.WALL_BARS.get().defaultBlockState().setValue(RungLadderBlock.FACING, Direction.EAST);
        BlockState mat = SkylinersRegistry.GYM_MAT.get().defaultBlockState();
        for (int z = middle - 4; z <= middle + 4; z++) {
            for (int y = floor + 1; y <= floor + 5; y++) {
                int x = layout.openHalfWidth(y, z);
                if (x >= 0) {
                    layout.furnish(-x, y, z, bars);
                }
            }
            for (int x = -width + 1; x <= -width + 3; x++) {
                layout.furnish(x, floor + 1, z, mat);
            }
        }

        BlockState rope = SkylinersRegistry.CLIMBING_ROPE.get().defaultBlockState();
        for (int z = middle - 2; z <= middle + 2; z += 2) {
            int x = width - 3;
            for (int y = layout.ceiling(x, z); y >= floor + 2; y--) {
                layout.furnish(x, y, z, rope);
            }
        }

        BlockState wallSeat = CabinSeatBlock.seat(SkylinersRegistry.ECONOMY_SEAT.get(), DyeColor.BLUE, Direction.WEST);
        BlockState bench = SkylinersRegistry.GYM_BENCH.get().defaultBlockState().setValue(GymBenchBlock.FACING, Direction.WEST);
        for (int z = fromZ + 3; z <= toZ - 3; z++) {
            if (Math.abs(z - middle) > 4 && !seat(width, z, wallSeat)) {
                bench(width, z, bench);
            }
        }

        for (int z = fromZ + 3; z <= toZ - 3; z += 6) {
            hangLight(-width / 2, z, 7);
            hangLight(width / 2, z, 7);
        }
    }

    private void hoop(int z, Direction toward, HoopBlock.Team team) {
        for (int y = floor + 1; y <= floor + 4; y++) {
            layout.furnish(0, y, z, Blocks.IRON_BARS.defaultBlockState());
        }
        BlockState board = SkylinersRegistry.GLASS_BACKBOARD.get().defaultBlockState().setValue(GlassBackboardBlock.FACING, toward);
        for (int x = -1; x <= 1; x++) {
            layout.furnish(x, floor + 5, z, board);
            layout.furnish(x, floor + 6, z, board);
        }
        layout.furnish(0, floor + 5, z + toward.getStepZ(),
            SkylinersRegistry.HOOP.get().defaultBlockState().setValue(HoopBlock.FACING, toward.getOpposite()).setValue(HoopBlock.TEAM, team));
        layout.furnish(0, floor + 7, z, SkylinersRegistry.SCOREBOARD.get().defaultBlockState().setValue(ScoreboardBlock.FACING, toward));
    }

    private void lounge(int fromZ, int toZ) {
        if (toZ - fromZ < 4) {
            return;
        }
        int frontWidth = layout.openHalfWidth(floor + 1, fromZ);
        BlockState armchair = CabinSeatBlock.seat(SkylinersRegistry.BUSINESS_SEAT.get(), DyeColor.RED, Direction.EAST);
        BlockState coffee = SkylinersRegistry.COFFEE_MACHINE.get().defaultBlockState().setValue(CoffeeMachineBlock.FACING, Direction.WEST);
        BlockState counter = SkylinersRegistry.BAR_COUNTER.get().defaultBlockState().setValue(BarCounterBlock.FACING, Direction.WEST);
        BlockState backBar = SkylinersRegistry.BACK_BAR.get().defaultBlockState().setValue(DisplayShelfBlock.FACING, Direction.WEST);
        BlockState stool = SkylinersRegistry.BAR_STOOL.get().defaultBlockState();
        for (int z = fromZ; z <= toZ; z++) {
            int width = layout.openHalfWidth(floor + 1, z);
            if (width < 3) {
                continue;
            }
            boolean inner = z > fromZ && z < toZ;
            if (inner) {
                layout.furnish(width, floor + 1, z, backBar);
                layout.furnish(width - 1, floor + 1, z, counter);
                if ((z - fromZ) % 2 == 1) {
                    layout.furnish(width - 2, floor + 1, z, stool);
                }
                if (z - fromZ == BAR_COFFEE) {
                    layout.furnish(width - 1, floor + 2, z, coffee);
                }
                if ((z - fromZ) % BOTTLE_SPACING == 1 && layout.stateAt(width, floor + 1, z).is(backBar.getBlock())
                    && layout.besideWall(1, floor + 2, z) == width && !layout.besideWindow(width, floor + 2, z)) {
                    layout.furnish(width, floor + 2, z, backBar.setValue(DisplayShelfBlock.TIER, DisplayShelfBlock.Tier.SHELVES));
                }
                seat(-width, z, armchair);
                if (Math.floorMod(z - fromZ, 4) == 1 || Math.floorMod(z - fromZ, 4) == 2) {
                    layout.furnish(-width + 2, floor + 1, z, SkylinersRegistry.LOUNGE_TABLE.get().defaultBlockState());
                }
            }
            carpet(z, z, width, 0, DyeColor.RED);
        }
        if (frontWidth >= 3) {
            layout.set(-frontWidth, floor + 1, fromZ, PlanterBlock.planted(SkylinersRegistry.PLANTER.get(), PlanterBlock.Plant.GREENERY, Direction.EAST));
            layout.set(frontWidth, floor + 1, fromZ, SkylinersRegistry.GALLEY.get().defaultBlockState().setValue(GalleyBlock.FACING, Direction.WEST));
        }
        for (int z = fromZ + 1; z <= toZ; z += 4) {
            hangLight(0, z, 5);
        }
    }

    private void screens() {
        NavigableMap<Integer, Set<Integer>> rows = seatRows();
        int reach = (int) Math.ceil(ROW_REACH * layout.scale());
        BlockState screen = SkylinersRegistry.PASSENGER_SCREEN.get().defaultBlockState();
        for (Map.Entry<Integer, Set<Integer>> row : rows.entrySet()) {
            Map.Entry<Integer, Set<Integer>> behind = rows.higherEntry(row.getKey());
            if (behind == null || behind.getKey() - row.getKey() > reach) {
                continue;
            }
            for (int x : row.getValue()) {
                if (behind.getValue().contains(x)) {
                    seatBack(x, row.getKey(), behind.getKey(), screen.setValue(PassengerScreenBlock.FACING, Direction.SOUTH));
                }
            }
        }
        int length = (int) Math.ceil(AirframeShape.LENGTH * layout.scale());
        for (int side : new int[]{1, -1}) {
            BlockState facingIn = screen.setValue(PassengerScreenBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST);
            int last = -WALL_SPACING;
            for (int z = 0; z < length; z++) {
                int x = layout.besideWall(side, floor + EYES, z);
                boolean fits = x != 0 && layout.isOpen(x, floor + EYES, z) && layout.isPlainHull(x + side, floor + EYES, z)
                    && windowAt(side, z - 1) && windowAt(side, z + 1) && !seats.contains(new BlockPos(x, floor + 1, z));
                if (fits && z - last >= WALL_SPACING && rows.subMap(z - reach, true, z + reach, true).isEmpty()) {
                    layout.furnish(x, floor + EYES, z, facingIn);
                    last = z;
                }
            }
        }
    }

    private void seatBack(int x, int z, int behind, BlockState screen) {
        int at = z + 1;
        while (at < behind && solid(x, floor + 1, at)) {
            at++;
        }
        if (at < behind && holdsScreen(x, floor + EYES, at - 1)) {
            layout.furnish(x, floor + EYES, at, screen);
        }
    }

    private boolean solid(int x, int y, int z) {
        return layout.stateAt(x, y, z).isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private boolean holdsScreen(int x, int y, int z) {
        BlockState state = layout.stateAt(x, y, z);
        return solid(x, y, z) || CabinSeatBlock.isBack(state) && state.getValue(CabinSeatBlock.FACING) == Direction.NORTH;
    }

    private boolean windowAt(int side, int z) {
        int x = layout.besideWall(side, floor + EYES, z);
        return x != 0 && CabinWindowBlock.isPane(layout.stateAt(x + side, floor + EYES, z));
    }

    private NavigableMap<Integer, Set<Integer>> seatRows() {
        NavigableMap<Integer, Set<Integer>> rows = new TreeMap<>();
        for (BlockPos seat : seats) {
            rows.computeIfAbsent(seat.getZ(), z -> new TreeSet<>()).add(seat.getX());
        }
        rows.values().removeIf(row -> row.size() < ROW_SEATS);
        return rows;
    }

    private void hangLight(int x, int z, int height) {
        int top = layout.ceiling(x, z);
        int bottom = Math.max(floor + 3, Math.min(floor + height, top));
        if (!layout.isOpen(x, top, z)) {
            return;
        }
        for (int y = top; y > bottom; y--) {
            layout.furnish(x, y, z, SkylinersRegistry.LIGHT_CABLE.get().defaultBlockState());
        }
        layout.furnish(x, bottom, z, SkylinersRegistry.PENDANT_LIGHT.get().defaultBlockState());
    }
}
