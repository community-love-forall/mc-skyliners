package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BeanBagBlock;
import dev.skyliners.block.Brightness;
import dev.skyliners.block.CabinCarpetBlock;
import dev.skyliners.block.CabinRailBlock;
import dev.skyliners.block.CabinStairsBlock;
import dev.skyliners.block.CoffeeMachineBlock;
import dev.skyliners.block.DisplayShelfBlock;
import dev.skyliners.block.GalleyOvenBlock;
import dev.skyliners.block.GalleyUnitBlock;
import dev.skyliners.block.PlanterBlock;
import dev.skyliners.block.SnackMachineBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

final class RocketObservationDeck extends RocketRoom {
    static final int STORY = 8;
    private static final int TALLEST = 16;
    private static final int BAND_FROM = 1;
    private static final int BAND_TO = 5;
    private static final int MEZZANINE_UP = 7;
    private static final int MEZZANINE_FRONT = RocketLayout.SHAFT + 1;
    private static final int CLEAR_OVER = 3;
    private static final int CAFE_ROWS = 3;
    private static final int HEADROOM = 3;
    private static final int RAILED_FROM = 2;
    private static final int LANE_FROM = 2;
    private static final int BOOKCASE_ROWS = 2;
    private static final double SNACKS_FROM = 115;
    private static final double COUNTER_FROM = 150;
    private static final double COUNTER_TO = 210;
    private static final double CABINET_TO = 245;
    private static final int SPOTS_A_TABLE = 4;
    private static final float STOOLS = 0.5F;
    private static final float CAFE_PLANTS = 0.5F;
    private static final double GROUPS_OUT = 5.75;
    private static final double GROUPS_APART = 5;
    private static final double GROUP_ROUND = 8;
    private static final double GROUP_OUT_JITTER = 0.75;
    private static final double GROUP_ROUND_JITTER = 0.4;
    private static final float ARMCHAIRS = 0.6F;
    private static final float GROUP_PLANTS = 0.5F;
    private static final int GROUP_SEATS = 3;
    private static final int GROUP_SEARCH = 2;
    private static final List<BlockPos> NEARBY = BlockPos.betweenClosedStream(-GROUP_SEARCH, 0, -GROUP_SEARCH, GROUP_SEARCH, 0, GROUP_SEARCH)
        .filter(at -> Math.hypot(at.getX(), at.getZ()) <= GROUP_SEARCH)
        .map(BlockPos::immutable)
        .sorted(Comparator.comparingDouble(at -> Math.hypot(at.getX(), at.getZ())))
        .toList();
    private static final double RUG_RADIUS = 2.25;
    private static final double WINDOW_IN = 2.25;
    private static final double WINDOW_ROUND = 9;
    private static final double PAIR_APART = 2;
    private static final double PLANT_ROUND = 12;
    private static final double PLANT_IN = 2;
    private static final int EDGE_LIGHT_APART = 3;
    private static final List<DyeColor> ARMCHAIR_COLOURS = List.of(DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.CYAN, DyeColor.MAGENTA);
    private static final List<DyeColor> BEAN_BAG_COLOURS = List.of(DyeColor.LIGHT_BLUE, DyeColor.PINK, DyeColor.YELLOW, DyeColor.LIME);
    private static final List<DyeColor> CAFE_COLOURS = List.of(DyeColor.RED, DyeColor.WHITE, DyeColor.BLACK);
    private static final List<DyeColor> RUG_COLOURS = List.of(DyeColor.PURPLE, DyeColor.BLUE, DyeColor.CYAN, DyeColor.BROWN, DyeColor.GRAY);
    private static final List<PlanterBlock.Plant> PLANTS = List.of(PlanterBlock.Plant.values());
    private static final List<Block> POTTED = List.of(Blocks.POTTED_ORANGE_TULIP, Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_ALLIUM);

    private final RandomSource random = scatter();
    private final Set<BlockPos> kept = new HashSet<>();
    private final List<BlockPos> upperFloor = new ArrayList<>();
    private final List<BlockPos> lamps = new ArrayList<>();
    private boolean hasMezzanine;
    private int outer;

    RocketObservationDeck(RocketLayout layout) {
        super(layout, STORY);
    }

    @Override
    protected boolean windowed() {
        return false;
    }

    static boolean furnished(RocketLayout layout, int story) {
        return story == STORY && layout.rooms();
    }

    static int ceilingOf(RocketLayout layout, int story, int floor, int over) {
        int lid = floor + TALLEST;
        boolean lidded = furnished(layout, story) && lid < over;
        return lidded ? lid : over;
    }

    static int underCeiling(RocketLayout layout, int story, int ceiling) {
        return furnished(layout, story) ? ceiling - 2 : ceiling - 1;
    }

    @Override
    public void build() {
        band();
        int ceiling = Math.min(top() + 1, floor() + TALLEST);
        if (ceiling <= top()) {
            lid(ceiling);
        }
        OptionalInt flight = ceiling - 1 - mezzanineFloor() > CLEAR_OVER ? flightColumn() : OptionalInt.empty();
        hasMezzanine = flight.isPresent();
        if (hasMezzanine) {
            outer = flight.getAsInt();
            stairs();
            mezzanine();
        }
        starlight(ceiling - 1);
        starryWall(ceiling - 1);
        if (hasMezzanine) {
            rails();
            cafeteria(mezzanineFloor() + 1);
            bookcase();
        }
        lounge(floor() + 1);
        lights();
    }

    @Override
    protected boolean free(int x, int y, int z) {
        if (kept.contains(new BlockPos(x, y, z))) {
            return false;
        }
        if (inCafe(x, y, z)) {
            return openAir(x, y, z) && z > MEZZANINE_FRONT;
        }
        return super.free(x, y, z) && !underStairs(x, y, z);
    }

    private boolean inCafe(int x, int y, int z) {
        int up = y - mezzanineFloor();
        return hasMezzanine && up >= 1 && up <= CAFE_ROWS && z >= MEZZANINE_FRONT;
    }

    private boolean underStairs(int x, int y, int z) {
        boolean column = x == outer || x == outer - 1;
        return hasMezzanine && column && z >= treadZ(1) && z <= treadZ(MEZZANINE_UP) && y <= mezzanineFloor();
    }

    private boolean openAir(int x, int y, int z) {
        return layout.isOpen(x, y, z) && layout.inFrom(x, y, z, 0);
    }

    private int mezzanineFloor() {
        return floor() + MEZZANINE_UP;
    }

    private static int treadZ(int step) {
        return MEZZANINE_FRONT - (MEZZANINE_UP - step);
    }

    private static int landingZ() {
        return treadZ(MEZZANINE_UP) + 1;
    }

    private void band() {
        int reach = layout.reach();
        BlockState glass = SkylinersRegistry.SMOKED_GLASS.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(-reach, floor() + BAND_FROM, -reach, reach, floor() + BAND_TO, reach)) {
            BlockState skin = layout.stateAt(at.getX(), at.getY(), at.getZ());
            if (skin.is(SkylinersRegistry.ZEPPELIN_COVER.get()) || skin.is(SkylinersRegistry.OVAL_WINDOW.get())) {
                layout.glaze(at.getX(), at.getY(), at.getZ(), glass);
            }
        }
    }

    private void lid(int y) {
        int reach = (int) Math.ceil(wall()) + 1;
        BlockState floor = SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(-reach, y, -reach, reach, y, reach)) {
            boolean inShaft = Math.abs(at.getX()) < RocketLayout.SHAFT && Math.abs(at.getZ()) < RocketLayout.SHAFT;
            if (!inShaft && layout.isOpen(at.getX(), y, at.getZ()) && layout.inFrom(at.getX(), y, at.getZ(), 0)) {
                layout.set(at.getX(), y, at.getZ(), floor);
            }
        }
    }

    private OptionalInt flightColumn() {
        for (int column = (int) Math.ceil(wall()); column - 1 > RocketLayout.SHAFT + 1; column--) {
            if (footOpen(column - 1) && footOpen(column) && flightFits(column - 1) && flightFits(column)) {
                return OptionalInt.of(column);
            }
        }
        return OptionalInt.empty();
    }

    private boolean footOpen(int x) {
        return columnOpen(x, floor() + 1, floor() + HEADROOM, treadZ(1) - 1);
    }

    private boolean flightFits(int x) {
        for (int step = 1; step <= MEZZANINE_UP; step++) {
            if (!columnOpen(x, floor() + Math.max(1, step - 1), floor() + step + HEADROOM, treadZ(step))) {
                return false;
            }
        }
        return columnOpen(x, mezzanineFloor(), mezzanineFloor() + HEADROOM, landingZ());
    }

    private boolean columnOpen(int x, int from, int to, int z) {
        for (int y = from; y <= to; y++) {
            if (!openAir(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private void mezzanine() {
        int y = mezzanineFloor();
        int reach = (int) Math.ceil(wall()) + 1;
        BlockState floor = SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(-reach, y, MEZZANINE_FRONT, reach, y, reach)) {
            if (openAir(at.getX(), y, at.getZ())) {
                layout.set(at.getX(), y, at.getZ(), floor);
                upperFloor.add(at.immutable());
            }
        }
    }

    private void stairs() {
        BlockState tread = SkylinersRegistry.CABIN_STAIRS.get().defaultBlockState().setValue(CabinStairsBlock.FACING, Direction.SOUTH);
        BlockState underside = tread.setValue(CabinStairsBlock.FACING, Direction.NORTH).setValue(CabinStairsBlock.HALF, Half.TOP);
        for (int step = 1; step <= MEZZANINE_UP; step++) {
            tread(outer - 1, step, tread, underside);
            tread(outer, step, tread, underside);
        }
        for (int x = LANE_FROM; x <= outer; x++) {
            keepOver(x, floor(), treadZ(1) - 1);
        }
        keepOver(outer - 1, mezzanineFloor(), landingZ());
        keepOver(outer, mezzanineFloor(), landingZ());
    }

    private void tread(int x, int step, BlockState tread, BlockState underside) {
        int y = floor() + step;
        int z = treadZ(step);
        layout.set(x, y, z, tread);
        if (step > 1) {
            layout.set(x, y - 1, z, underside);
        }
        keepOver(x, y, z);
    }

    private void keepOver(int x, int y, int z) {
        for (int up = 1; up <= HEADROOM; up++) {
            kept.add(new BlockPos(x, y + up, z));
        }
    }

    private void starlight(int y) {
        int reach = (int) Math.ceil(wall());
        BlockState panel = SkylinersRegistry.STARLIGHT_PANEL.get().defaultBlockState().setValue(Brightness.PROPERTY, Brightness.DIM);
        for (BlockPos at : BlockPos.betweenClosed(-reach, y, -reach, reach, y, reach)) {
            put(at.getX(), at.getY(), at.getZ(), panel);
        }
    }

    private void starryWall(int highest) {
        int reach = (int) Math.ceil(wall()) + 1;
        BlockState panel = SkylinersRegistry.STARLIGHT_PANEL.get().defaultBlockState().setValue(Brightness.PROPERTY, Brightness.DIM);
        for (BlockPos at : BlockPos.betweenClosed(-reach, floor() + BAND_TO + 1, -reach, reach, highest, reach)) {
            int x = at.getX();
            int y = at.getY();
            int z = at.getZ();
            boolean wall = layout.inFrom(x, y, z, 0) && !inRoom(x, y, z, 0) && layout.isOpen(x, y, z) && !kept.contains(at) && !inCafe(x, y, z);
            if (wall) {
                layout.set(x, y, z, panel);
            }
        }
    }

    private boolean againstSkin(int x, int y, int z) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean outward = side.getStepX() * x + side.getStepZ() * z > 0;
            if (outward && layout.stateAt(x + side.getStepX(), y, z + side.getStepZ()).is(SkylinersRegistry.ZEPPELIN_COVER.get())) {
                return true;
            }
        }
        return false;
    }

    private void rails() {
        for (BlockPos at : upperFloor) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                railBeside(at.getX(), at.getY(), at.getZ(), side);
            }
        }
        for (int step = RAILED_FROM; step <= MEZZANINE_UP; step++) {
            railBeside(outer - 1, floor() + step, treadZ(step), Direction.WEST);
            railBeside(outer, floor() + step, treadZ(step), Direction.EAST);
        }
    }

    private void railBeside(int x, int y, int z, Direction side) {
        BlockState rail = SkylinersRegistry.CABIN_RAIL.get().defaultBlockState();
        BlockState there = layout.stateAt(x, y + 1, z);
        boolean room = layout.isOpen(x, y + 1, z) || there.is(rail.getBlock());
        if (room && openAir(x + side.getStepX(), y, z + side.getStepZ())) {
            layout.set(x, y + 1, z, CabinRailBlock.along(there, side, layout.stateAt(x, y, z), rail));
        }
    }

    private void cafeteria(int y) {
        counter(alongSkin(y, COUNTER_FROM, COUNTER_TO));
        snackMachine(alongSkin(y, SNACKS_FROM, COUNTER_FROM).reversed());
        drinksCabinet(alongSkin(y, COUNTER_TO, CABINET_TO));
        int reach = (int) Math.ceil(wall()) + 1;
        List<BlockPos> spots = BlockPos.betweenClosedStream(-reach, y, MEZZANINE_FRONT + 2, reach, y, reach)
            .filter(at -> free(at.getX(), y, at.getZ()))
            .map(BlockPos::immutable)
            .toList();
        for (int table = 0; table < spots.size() / SPOTS_A_TABLE; table++) {
            cafeTable(pick(spots));
        }
        for (BlockPos at : alongSkin(y, 0, 360)) {
            plant(at, CAFE_PLANTS);
        }
    }

    private List<BlockPos> alongSkin(int y, double from, double to) {
        int reach = (int) Math.ceil(wall()) + 1;
        return BlockPos.betweenClosedStream(-reach, y, MEZZANINE_FRONT + 1, reach, y, reach)
            .filter(at -> free(at.getX(), y, at.getZ()) && againstSkin(at.getX(), y, at.getZ()))
            .filter(at -> roundOf(at.getX(), at.getZ()) >= from && roundOf(at.getX(), at.getZ()) < to)
            .map(BlockPos::immutable)
            .sorted(Comparator.comparingDouble(at -> roundOf(at.getX(), at.getZ())))
            .toList();
    }

    private void counter(List<BlockPos> run) {
        List<BlockPos> worktops = new ArrayList<>();
        for (int unit = 0; unit < run.size(); unit++) {
            BlockPos at = run.get(unit);
            Direction facing = inward(roundOf(at.getX(), at.getZ()));
            boolean worktop = unit % 2 == 0 && unit != run.size() / 2;
            if (put(at.getX(), at.getY(), at.getZ(), galleyUnit(unit, run.size(), facing)) && worktop) {
                worktops.add(at);
            }
            keepFront(at, facing);
        }
        if (!worktops.isEmpty()) {
            BlockPos first = worktops.getFirst();
            put(first.getX(), first.getY() + 1, first.getZ(), SkylinersRegistry.COFFEE_MACHINE.get().defaultBlockState()
                .setValue(CoffeeMachineBlock.FACING, inward(roundOf(first.getX(), first.getZ()))));
        }
        if (worktops.size() > 1) {
            BlockPos last = worktops.getLast();
            put(last.getX(), last.getY() + 1, last.getZ(), Blocks.CAKE.defaultBlockState());
        }
        if (worktops.size() > 2) {
            BlockPos middle = worktops.get(worktops.size() / 2);
            put(middle.getX(), middle.getY() + 1, middle.getZ(), pick(POTTED).defaultBlockState());
        }
    }

    private static BlockState galleyUnit(int unit, int units, Direction facing) {
        if (unit == units / 2) {
            return SkylinersRegistry.GALLEY_OVEN.get().defaultBlockState().setValue(GalleyOvenBlock.FACING, facing);
        }
        Block kind = unit % 2 == 1 ? SkylinersRegistry.GALLEY_STOWAGE.get() : SkylinersRegistry.GALLEY_WORKTOP.get();
        return kind.defaultBlockState().setValue(GalleyUnitBlock.FACING, facing);
    }

    private void keepFront(BlockPos at, Direction facing) {
        keepOver(at.getX() + facing.getStepX(), at.getY() - 1, at.getZ() + facing.getStepZ());
    }

    private void snackMachine(List<BlockPos> run) {
        for (BlockPos at : run) {
            if (free(at.getX(), at.getY() + 1, at.getZ())) {
                Direction facing = inward(roundOf(at.getX(), at.getZ()));
                BlockState lower = SnackMachineBlock.lower(SkylinersRegistry.SNACK_MACHINE.get(), facing);
                layout.set(at.getX(), at.getY(), at.getZ(), lower);
                layout.set(at.getX(), at.getY() + 1, at.getZ(), SnackMachineBlock.upper(lower));
                keepFront(at, facing);
                return;
            }
        }
    }

    private void drinksCabinet(List<BlockPos> run) {
        for (BlockPos at : run) {
            if (free(at.getX(), at.getY() + 1, at.getZ())) {
                Direction facing = inward(roundOf(at.getX(), at.getZ()));
                BlockState cabinet = SkylinersRegistry.BACK_BAR.get().defaultBlockState().setValue(DisplayShelfBlock.FACING, facing);
                layout.set(at.getX(), at.getY(), at.getZ(), cabinet);
                layout.set(at.getX(), at.getY() + 1, at.getZ(), cabinet.setValue(DisplayShelfBlock.TIER, DisplayShelfBlock.Tier.SHELVES));
                keepFront(at, facing);
                return;
            }
        }
    }

    private void cafeTable(BlockPos at) {
        int x = at.getX();
        int y = at.getY();
        int z = at.getZ();
        if (!roomAround(x, y, z) || !put(x, y, z, SkylinersRegistry.LOUNGE_TABLE.get().defaultBlockState())) {
            return;
        }
        Direction side = random.nextBoolean() ? Direction.EAST : Direction.NORTH;
        boolean stools = random.nextFloat() < STOOLS;
        DyeColor colour = pick(CAFE_COLOURS);
        for (Direction way : List.of(side, side.getOpposite())) {
            if (stools) {
                put(x + way.getStepX(), y, z + way.getStepZ(), SkylinersRegistry.BAR_STOOL.get().defaultBlockState());
            } else {
                seat(x + way.getStepX(), y, z + way.getStepZ(), way.getOpposite(), colour);
            }
        }
        for (BlockPos aisle : BlockPos.betweenClosed(x - 2, y, z - 2, x + 2, y, z + 2)) {
            if (Math.max(Math.abs(aisle.getX() - x), Math.abs(aisle.getZ() - z)) == 2) {
                keepOver(aisle.getX(), y - 1, aisle.getZ());
            }
        }
    }

    private boolean roomAround(int x, int y, int z) {
        return BlockPos.betweenClosedStream(x - 1, y, z - 1, x + 1, y, z + 1).allMatch(at -> free(at.getX(), y, at.getZ()));
    }

    private <T> T pick(List<T> from) {
        return from.get(random.nextInt(from.size()));
    }

    private void plant(BlockPos at, float chance) {
        if (random.nextFloat() < chance) {
            Direction facing = inward(roundOf(at.getX(), at.getZ()));
            put(at.getX(), at.getY(), at.getZ(), PlanterBlock.planted(SkylinersRegistry.PLANTER.get(), pick(PLANTS), facing));
        }
    }

    private void bookcase() {
        for (int step = MEZZANINE_UP - 1; step <= MEZZANINE_UP; step++) {
            shelves(outer - 1, treadZ(step));
        }
    }

    private void shelves(int x, int z) {
        for (int y = floor() + 1; y <= floor() + BOOKCASE_ROWS; y++) {
            if (openAir(x, y, z)) {
                layout.set(x, y, z, Blocks.BOOKSHELF.defaultBlockState());
            }
        }
    }

    private void lounge(int y) {
        for (double out = GROUPS_OUT; out < wall(); out += GROUPS_APART) {
            ringOfGroups(y, out);
        }
        double window = wall() - WINDOW_IN;
        int pairs = (int) (2 * Math.PI * window / WINDOW_ROUND);
        double first = random.nextDouble() * 360;
        for (int pair = 0; pair < pairs; pair++) {
            beanBagsByTheGlass(y, window, first + pair * 360.0 / pairs);
        }
        double edge = wall() - PLANT_IN;
        int plants = (int) (2 * Math.PI * edge / PLANT_ROUND);
        for (int plant = 0; plant < plants; plant++) {
            double round = random.nextDouble() * 360;
            plant(new BlockPos(across(edge, round), y, along(edge, round)), 1);
        }
    }

    private void ringOfGroups(int y, double out) {
        int groups = (int) (2 * Math.PI * out / GROUP_ROUND);
        double apart = 360.0 / groups;
        double first = random.nextDouble() * apart;
        for (int group = 0; group < groups; group++) {
            double round = first + apart * (group + (random.nextDouble() - 0.5) * GROUP_ROUND_JITTER);
            double at = out + (random.nextDouble() * 2 - 1) * GROUP_OUT_JITTER;
            group(across(at, round), y, along(at, round));
        }
    }

    private void group(int x, int y, int z) {
        BlockPos table = NEARBY.stream()
            .map(near -> new BlockPos(x + near.getX(), y, z + near.getZ()))
            .filter(this::groupFits)
            .findFirst()
            .orElse(null);
        if (table == null || !put(table.getX(), y, table.getZ(), SkylinersRegistry.LOUNGE_TABLE.get().defaultBlockState())) {
            return;
        }
        DyeColor armchairs = pick(ARMCHAIR_COLOURS);
        DyeColor beanBags = pick(BEAN_BAG_COLOURS);
        int wayIn = wayInto(table);
        for (int side = 0; side < 4; side++) {
            Direction way = Direction.from2DDataValue(side);
            if (side != wayIn) {
                sitFacing(table.relative(way), way.getOpposite(), armchairs, beanBags);
            }
        }
        Direction corner = Direction.from2DDataValue(random.nextInt(4));
        plant(table.relative(corner).relative(corner.getClockWise()), GROUP_PLANTS);
        rug(table.getX(), y, table.getZ(), pick(RUG_COLOURS));
        if (table.getZ() >= MEZZANINE_FRONT) {
            lamps.add(new BlockPos(table.getX(), mezzanineFloor(), table.getZ()));
        }
    }

    private boolean groupFits(BlockPos at) {
        boolean table = free(at.getX(), at.getY(), at.getZ()) && inRoom(at.getX(), at.getY(), at.getZ(), 1);
        return table && Direction.Plane.HORIZONTAL.stream().filter(side -> seatFree(at.relative(side))).count() >= GROUP_SEATS;
    }

    private boolean seatFree(BlockPos at) {
        return free(at.getX(), at.getY(), at.getZ()) && free(at.getX(), at.getY() + 1, at.getZ());
    }

    private int wayInto(BlockPos table) {
        for (int side = 0; side < 4; side++) {
            if (!seatFree(table.relative(Direction.from2DDataValue(side)))) {
                return side;
            }
        }
        return random.nextInt(4);
    }

    private void sitFacing(BlockPos at, Direction facing, DyeColor armchairs, DyeColor beanBags) {
        if (random.nextFloat() < ARMCHAIRS) {
            seat(at.getX(), at.getY(), at.getZ(), facing, armchairs);
        } else {
            put(at.getX(), at.getY(), at.getZ(), beanBag(facing, beanBags));
        }
    }

    private void rug(int x, int y, int z, DyeColor colour) {
        BlockState carpet = CabinCarpetBlock.carpet(SkylinersRegistry.CABIN_CARPET.get(), colour);
        int reach = (int) Math.ceil(RUG_RADIUS);
        for (BlockPos at : BlockPos.betweenClosed(x - reach, y, z - reach, x + reach, y, z + reach)) {
            if (Math.hypot(at.getX() - x, at.getZ() - z) <= RUG_RADIUS) {
                put(at.getX(), y, at.getZ(), carpet);
            }
        }
    }

    private void beanBagsByTheGlass(int y, double out, double round) {
        DyeColor colour = pick(BEAN_BAG_COLOURS);
        double half = Math.toDegrees(PAIR_APART / 2 / out);
        for (int side = -1; side <= 1; side += 2) {
            double at = round + side * half;
            put(across(out, at), y, along(out, at), beanBag(inward(at).getOpposite(), colour));
        }
    }

    private void lights() {
        BlockState light = SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState().setValue(Brightness.PROPERTY, Brightness.DIM);
        for (BlockPos at : upperFloor) {
            boolean edge = at.getZ() == MEZZANINE_FRONT && Math.abs(at.getX()) > RocketLayout.SHAFT && at.getX() % EDGE_LIGHT_APART == 0;
            if ((edge || lamps.contains(at)) && layout.stateAt(at.getX(), at.getY(), at.getZ()).is(SkylinersRegistry.CABIN_FLOOR.get())) {
                layout.set(at.getX(), at.getY(), at.getZ(), light);
            }
        }
    }

    private static BlockState beanBag(Direction facing, DyeColor colour) {
        return SkylinersRegistry.BEAN_BAG.get().defaultBlockState().setValue(BeanBagBlock.FACING, facing).setValue(BeanBagBlock.COLOR, colour);
    }
}
