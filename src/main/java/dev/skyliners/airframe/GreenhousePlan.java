package dev.skyliners.airframe;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import javax.annotation.Nullable;

final class GreenhousePlan {
    private static final int PATH = 1;
    private static final int SHORTEST = 2;
    private static final int LONGEST = 6;
    private static final int NARROW_ONE_IN = 4;
    private static final int MIXED_ONE_IN = 2;
    static final int WATERED = 4;
    private static final Cell VALVE_AT = new Cell(-2, -RocketLayout.SHAFT - 2);
    private static final Cell LIFT_EXIT = new Cell(0, -RocketLayout.SHAFT - 1);
    private static final int TREE_EVERY = 7;
    private static final int TREES_APART = 6;
    private static final int TREE_CHOICES = 3;
    private static final int POT_ONE_IN = 2;
    private static final int MOSS_EVERY = 14;
    private static final int MOSS_FROM = 1;
    private static final int MOSS_TO = 2;
    private static final int BARE_ONE_IN = 4;

    static final int[][] SIDES = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
    static final int NORTH = 0;
    static final int EAST = 1;
    static final int SOUTH = 2;
    static final int WEST = 3;

    enum Planting {
        CARROTS, POTATOES, BEETROOTS, WHEAT, BERRIES, PUMPKINS, MELONS, FLOWERS;

        boolean vegetable() {
            return ordinal() <= WHEAT.ordinal();
        }
    }

    private static final Planting[] VEGETABLES = {Planting.CARROTS, Planting.POTATOES, Planting.BEETROOTS, Planting.WHEAT};
    private static final Planting[] DECK = {
        Planting.CARROTS, Planting.POTATOES, Planting.PUMPKINS, Planting.BEETROOTS, Planting.WHEAT, Planting.BERRIES, Planting.CARROTS,
        Planting.MELONS, Planting.POTATOES, Planting.FLOWERS, Planting.BEETROOTS, Planting.WHEAT};

    enum Thing {
        VALVE, CHERRY_TREE, AZALEA_TREE, COMPOSTER, WATER_BUTT, BARREL, BENCH, SOIL_HEAP, BEAN_BAG, HERB_POT
    }

    private static final Thing[] TREES = {Thing.CHERRY_TREE, Thing.AZALEA_TREE, Thing.CHERRY_TREE};
    private static final Thing[] POTTING = {Thing.COMPOSTER, Thing.WATER_BUTT, Thing.BARREL, Thing.BENCH, Thing.BENCH, Thing.SOIL_HEAP};

    record Cell(int x, int z) {
        Cell step(int side) {
            return new Cell(x + SIDES[side][0], z + SIDES[side][1]);
        }

        int reach(Cell other) {
            return Math.max(Math.abs(x - other.x), Math.abs(z - other.z));
        }
    }

    record Bed(Cell from, Cell to, boolean alongX, Planting first, Planting second, @Nullable Cell sprinkler) {
        boolean contains(Cell cell) {
            return cell.x() >= from.x() && cell.x() <= to.x() && cell.z() >= from.z() && cell.z() <= to.z();
        }

        int length() {
            return alongX ? to.x() - from.x() + 1 : to.z() - from.z() + 1;
        }

        int width() {
            return alongX ? to.z() - from.z() + 1 : to.x() - from.x() + 1;
        }

        int along(Cell cell) {
            return alongX ? cell.x() - from.x() : cell.z() - from.z();
        }

        int across(Cell cell) {
            return alongX ? cell.z() - from.z() : cell.x() - from.x();
        }

        Cell at(int along, int across) {
            return alongX ? new Cell(from.x() + along, from.z() + across) : new Cell(from.x() + across, from.z() + along);
        }

        Planting planting(Cell cell) {
            return along(cell) < (length() + 1) / 2 ? first : second;
        }

        List<Cell> cells() {
            List<Cell> cells = new ArrayList<>();
            for (int i = 0; i < length() * width(); i++) {
                cells.add(at(i % length(), i / length()));
            }
            return cells;
        }

        Bed withSprinkler(Cell at) {
            return new Bed(from, to, alongX, first, second, at);
        }
    }

    record Spot(Cell at, Thing thing, int facing) {
    }

    record Plan(List<Bed> beds, List<Spot> spots, List<Cell> moss) {
    }

    interface Room {
        boolean free(int x, int z);

        boolean plantable(int x, int z);
    }

    private record Quarter(int signX, int signZ, boolean alongX, int acrossFrom, int alongFrom) {
        Cell cell(int across, int along) {
            return alongX ? new Cell(signX * along, signZ * across) : new Cell(signX * across, signZ * along);
        }

        boolean contains(Cell cell) {
            int across = alongX ? signZ * cell.z() : signX * cell.x();
            int along = alongX ? signX * cell.x() : signZ * cell.z();
            return across >= acrossFrom && along >= alongFrom;
        }
    }

    private static final Quarter[] QUARTERS = {
        new Quarter(1, -1, false, 2, 1), new Quarter(1, 1, true, 1, 1), new Quarter(-1, 1, false, 1, 1), new Quarter(-1, -1, true, 1, 2)};

    private final Room room;
    private final int reach;
    private final IntUnaryOperator dice;
    private final List<Planting> deck = new ArrayList<>(List.of(DECK));
    private int dealt;
    private final List<Bed> beds = new ArrayList<>();
    private final Set<Cell> paths = new HashSet<>();
    private final Map<Cell, Quarter> spare = new HashMap<>();
    private final List<Cell> spareInOrder = new ArrayList<>();
    private final Map<Cell, Spot> spots = new HashMap<>();
    private final List<Spot> spotsInOrder = new ArrayList<>();

    private GreenhousePlan(Room room, int reach, IntUnaryOperator dice) {
        this.room = room;
        this.reach = reach;
        this.dice = dice;
    }

    static Plan of(Room room, double wall, IntUnaryOperator dice) {
        GreenhousePlan plan = new GreenhousePlan(room, (int) Math.ceil(wall), dice);
        plan.shuffle();
        for (Quarter quarter : QUARTERS) {
            plan.lay(quarter);
        }
        plan.water();
        plan.leftOver();
        plan.valve();
        plan.trees();
        plan.pottingCorner();
        plan.beanBag();
        plan.herbPots();
        return new Plan(List.copyOf(plan.beds), List.copyOf(plan.spotsInOrder), plan.moss());
    }

    private int roll(int below) {
        return dice.applyAsInt(below);
    }

    private void shuffle() {
        for (int i = deck.size() - 1; i > 0; i--) {
            deck.set(i, deck.set(roll(i + 1), deck.get(i)));
        }
    }

    private Planting deal() {
        return deck.get(dealt++ % deck.size());
    }

    private void lay(Quarter quarter) {
        int across = quarter.acrossFrom();
        while (across <= reach) {
            int width = roll(NARROW_ONE_IN) == 0 ? 1 : 2;
            row(quarter, across, width);
            pathAlong(quarter, across + width);
            across += width + PATH;
        }
    }

    private void row(Quarter quarter, int across, int width) {
        int along = quarter.alongFrom();
        while (along <= reach) {
            int length = run(quarter, across, width, along);
            cut(quarter, across, width, along, length);
            along += length + 1;
        }
    }

    private int run(Quarter quarter, int across, int width, int along) {
        int length = 0;
        while (along + length <= reach && plantable(quarter, across, width, along + length)) {
            length++;
        }
        return length;
    }

    private boolean plantable(Quarter quarter, int across, int width, int along) {
        for (int over = 0; over < width; over++) {
            Cell cell = quarter.cell(across + over, along);
            if (cell.equals(VALVE_AT) || !room.plantable(cell.x(), cell.z())) {
                return false;
            }
        }
        return true;
    }

    private void cut(Quarter quarter, int across, int width, int from, int length) {
        int at = from;
        int end = from + length;
        while (end - at >= SHORTEST) {
            int bed = Math.min(end - at, SHORTEST + roll(LONGEST - SHORTEST + 1));
            beds.add(bed(quarter, across, width, at, bed));
            at += bed;
            if (at < end) {
                pathAcross(quarter, across, width, at);
            }
            at += PATH;
        }
    }

    private Bed bed(Quarter quarter, int across, int width, int along, int length) {
        Cell one = quarter.cell(across, along);
        Cell other = quarter.cell(across + width - 1, along + length - 1);
        Cell from = new Cell(Math.min(one.x(), other.x()), Math.min(one.z(), other.z()));
        Cell to = new Cell(Math.max(one.x(), other.x()), Math.max(one.z(), other.z()));
        Planting first = deal();
        boolean mixed = first.vegetable() && roll(MIXED_ONE_IN) == 0;
        Planting second = mixed ? VEGETABLES[roll(VEGETABLES.length)] : first;
        return new Bed(from, to, quarter.alongX(), first, second, null);
    }

    private void pathAlong(Quarter quarter, int across) {
        for (int along = quarter.alongFrom(); along <= reach; along++) {
            path(quarter.cell(across, along));
        }
    }

    private void pathAcross(Quarter quarter, int across, int width, int along) {
        for (int over = 0; over < width; over++) {
            path(quarter.cell(across + over, along));
        }
    }

    private void path(Cell cell) {
        if (room.free(cell.x(), cell.z())) {
            paths.add(cell);
        }
    }

    private void water() {
        List<Integer> bySize = new ArrayList<>();
        for (int i = 0; i < beds.size(); i++) {
            bySize.add(i);
        }
        bySize.sort(Comparator.comparingInt((Integer i) -> -beds.get(i).cells().size()).thenComparingInt(i -> i));
        List<Cell> sprinklers = new ArrayList<>();
        for (int i : bySize) {
            Bed bed = beds.get(i);
            if (!watered(bed, sprinklers)) {
                Cell middle = bed.at(bed.length() / 2, roll(bed.width()));
                sprinklers.add(middle);
                beds.set(i, bed.withSprinkler(middle));
            }
        }
    }

    private static boolean watered(Bed bed, List<Cell> sprinklers) {
        for (Cell cell : bed.cells()) {
            if (sprinklers.stream().noneMatch(sprinkler -> sprinkler.reach(cell) <= WATERED)) {
                return false;
            }
        }
        return true;
    }

    private void leftOver() {
        for (Quarter quarter : QUARTERS) {
            for (int i = 0; i < reach * reach; i++) {
                spareAt(quarter, quarter.cell(quarter.acrossFrom() + i / reach, quarter.alongFrom() + i % reach));
            }
        }
    }

    private void spareAt(Quarter quarter, Cell cell) {
        if (room.free(cell.x(), cell.z()) && !paths.contains(cell) && bedAt(cell) == null && !spare.containsKey(cell)) {
            spare.put(cell, quarter);
            spareInOrder.add(cell);
        }
    }

    @Nullable
    private Bed bedAt(Cell cell) {
        for (Bed bed : beds) {
            if (bed.contains(cell)) {
                return bed;
            }
        }
        return null;
    }

    private boolean walkable(Cell cell) {
        boolean shaft = Math.abs(cell.x()) <= RocketLayout.SHAFT && Math.abs(cell.z()) <= RocketLayout.SHAFT;
        if (shaft || bedAt(cell) != null || spots.containsKey(cell) || spare.containsKey(cell)) {
            return false;
        }
        return paths.contains(cell) || !room.free(cell.x(), cell.z()) || inNoQuarter(cell);
    }

    private static boolean inNoQuarter(Cell cell) {
        for (Quarter quarter : QUARTERS) {
            if (quarter.contains(cell)) {
                return false;
            }
        }
        return true;
    }

    private int toWalkable(Cell cell) {
        for (int side = 0; side < SIDES.length; side++) {
            if (walkable(cell.step(side))) {
                return side;
            }
        }
        return -1;
    }

    private void place(Cell cell, Thing thing, int facing) {
        Spot spot = new Spot(cell, thing, facing);
        spots.put(cell, spot);
        spotsInOrder.add(spot);
        spare.remove(cell);
    }

    private List<Cell> stillSpare() {
        return spareInOrder.stream().filter(spare::containsKey).toList();
    }

    private void valve() {
        if (spare.containsKey(VALVE_AT) && toWalkable(VALVE_AT) >= 0) {
            place(VALVE_AT, Thing.VALVE, toWalkable(VALVE_AT));
            return;
        }
        Cell nearest = null;
        for (Cell cell : stillSpare()) {
            boolean nearer = nearest == null || distance(cell, LIFT_EXIT) < distance(nearest, LIFT_EXIT);
            if (nearer && toWalkable(cell) >= 0) {
                nearest = cell;
            }
        }
        if (nearest != null) {
            place(nearest, Thing.VALVE, toWalkable(nearest));
        }
    }

    private static double distance(Cell one, Cell other) {
        return Math.hypot(one.x() - other.x(), one.z() - other.z());
    }

    private void trees() {
        List<Quarter> order = new ArrayList<>(List.of(QUARTERS));
        for (int i = order.size() - 1; i > 0; i--) {
            order.set(i, order.set(roll(i + 1), order.get(i)));
        }
        int count = Math.min(TREES.length, 1 + reach / TREE_EVERY);
        int planted = 0;
        for (int i = 0; i < order.size() && planted < count; i++) {
            Cell at = treeSpot(order.get(i));
            if (at != null) {
                place(at, TREES[planted++], NORTH);
            }
        }
    }

    @Nullable
    private Cell treeSpot(Quarter quarter) {
        List<Cell> choices = stillSpare().stream()
            .filter(cell -> spare.get(cell) == quarter && apartFromTrees(cell))
            .sorted(Comparator.comparingDouble((Cell cell) -> -Math.hypot(cell.x(), cell.z())))
            .limit(TREE_CHOICES)
            .toList();
        return choices.isEmpty() ? null : choices.get(roll(choices.size()));
    }

    private boolean apartFromTrees(Cell cell) {
        return spotsInOrder.stream().noneMatch(spot -> isTree(spot.thing()) && spot.at().reach(cell) < TREES_APART);
    }

    private static boolean isTree(Thing thing) {
        return thing == Thing.CHERRY_TREE || thing == Thing.AZALEA_TREE;
    }

    private void pottingCorner() {
        List<Cell> corner = List.of();
        for (Cell cell : stillSpare()) {
            List<Cell> gathered = gathered(cell, POTTING.length);
            boolean bigger = gathered.size() > corner.size();
            boolean asBigAndNearer = gathered.size() == corner.size() && !corner.isEmpty() && ring(cell) < ring(corner.get(0));
            if (bigger || asBigAndNearer) {
                corner = gathered;
            }
        }
        for (int i = 0; i < corner.size(); i++) {
            place(corner.get(i), POTTING[i], Math.max(0, toWalkable(corner.get(i))));
        }
    }

    private static int ring(Cell cell) {
        return Math.max(Math.abs(cell.x()), Math.abs(cell.z()));
    }

    private List<Cell> gathered(Cell first, int most) {
        Set<Cell> found = new LinkedHashSet<>();
        Deque<Cell> next = new ArrayDeque<>(List.of(first));
        while (!next.isEmpty() && found.size() < most) {
            Cell cell = next.poll();
            if (found.add(cell)) {
                next.addAll(beside(cell));
            }
        }
        return List.copyOf(found);
    }

    private List<Cell> beside(Cell cell) {
        List<Cell> beside = new ArrayList<>();
        for (int side = 0; side < SIDES.length; side++) {
            if (spare.containsKey(cell.step(side))) {
                beside.add(cell.step(side));
            }
        }
        return beside;
    }

    private void beanBag() {
        List<Cell> choices = stillSpare().stream().filter(cell -> toWalkable(cell) >= 0).toList();
        if (!choices.isEmpty()) {
            Cell at = choices.get(roll(choices.size()));
            place(at, Thing.BEAN_BAG, outward(at));
        }
    }

    private static int outward(Cell cell) {
        if (Math.abs(cell.x()) > Math.abs(cell.z())) {
            return cell.x() > 0 ? EAST : WEST;
        }
        return cell.z() > 0 ? SOUTH : NORTH;
    }

    private void herbPots() {
        for (Cell cell : stillSpare()) {
            if (roll(POT_ONE_IN) == 0) {
                place(cell, Thing.HERB_POT, NORTH);
            }
        }
    }

    private List<Cell> moss() {
        List<Cell> ground = new ArrayList<>();
        for (int i = 0; i < (2 * reach + 1) * (2 * reach + 1); i++) {
            Cell cell = new Cell(i % (2 * reach + 1) - reach, i / (2 * reach + 1) - reach);
            if (room.free(cell.x(), cell.z()) && bedAt(cell) == null && !spots.containsKey(cell)) {
                ground.add(cell);
            }
        }
        List<Cell> middles = new ArrayList<>();
        spotsInOrder.stream().filter(spot -> isTree(spot.thing())).forEach(spot -> middles.add(spot.at()));
        int patches = ground.isEmpty() ? 0 : Math.max(1, ground.size() / MOSS_EVERY);
        for (int i = 0; i < patches; i++) {
            middles.add(ground.get(roll(ground.size())));
        }
        Set<Cell> moss = new LinkedHashSet<>();
        for (Cell middle : middles) {
            patch(ground, middle, MOSS_FROM + roll(MOSS_TO - MOSS_FROM + 1), moss);
        }
        return List.copyOf(moss);
    }

    private void patch(List<Cell> ground, Cell middle, int radius, Set<Cell> moss) {
        for (Cell cell : ground) {
            if (distance(cell, middle) <= radius + 0.5 && roll(BARE_ONE_IN) != 0) {
                moss.add(cell);
            }
        }
    }
}
