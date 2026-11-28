package dev.skyliners.airframe;

import static dev.skyliners.airframe.ZeppelinShape.*;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.ZeppelinPilot;
import dev.skyliners.block.AirstairControllerBlockEntity;
import dev.skyliners.block.AirstairFlight;
import dev.skyliners.block.BoardingStairsBlockEntity;
import dev.skyliners.block.CabinRailBlock;
import dev.skyliners.block.CabinStairsBlock;
import dev.skyliners.block.PropellerBlock;
import dev.skyliners.block.PropellerBlockEntity;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import dev.skyliners.block.ThrustRelayBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

public final class ZeppelinLayout implements Layout {
    static final String[] CELL_COLOURS = {
        "red", "orange", "yellow", "lime", "green", "cyan", "light_blue", "blue", "purple", "magenta", "pink", "white", "light_gray",
        "gray", "brown", "black"
    };
    private static final int MOST_BURNERS = 12;
    private static final int LEAST_BURNERS = 2;
    private static final int BURNER_SPACING = 3;
    private static final int BURNER_STAGGER = 2;
    private static final int BURNER_RISE = 2;
    private static final int PILOT_FLAME = 1;
    private static final int HANGER_SPACING = 6;
    private static final double COVER_BAND_OUT = 2.5;
    private static final double COVER_BAND_IN = 3.5;
    private static final double RING_INSET = 1;
    private static final double RING_DEPTH = 2;
    private static final int LAMP_SPACING = 6;
    private static final int GANGWAY_HALF_WIDTH = 1;
    private static final double DECK_INSET = 0.5;
    private static final int ROOM_HEIGHT = 5;
    private static final int HEADROOM = 3;
    private static final int LOWER_FLIGHT_ACROSS = 2;
    private static final int LOWER_FLIGHT_AHEAD = 4;
    private static final int UPPER_FLIGHT_AFT = 2;
    private static final int FLIGHT_WIDTH = 2;
    private static final int BOARDING_ACROSS = 3;
    private static final int BOARDING_AFT = 6;
    private static final int BOARDING_BAY = 4;
    private static final double WINDOW_FACING = 0.6;
    private static final int CAR_SILL = 2;
    private static final int CALL_BUTTON_AFT = 4;
    private static final int CALL_BUTTON_UP = 1;
    static final int CAR_ROWS = 28;
    private static final int CAR_HALF = 5;
    private static final int CAR_FLOOR_ROW = 1;
    private static final int CAR_ROOM = 6;
    static final int CAR_ROOF = CAR_FLOOR_ROW + CAR_ROOM + 1;
    private static final int CAR_LAMP_OUT = 3;
    private static final int DECK_ROWS = 80;
    private static final int LOWER_DECK_ROWS = 2;
    private static final int UPPER_DECK_ROWS = 8;
    private static final int SINGLE_DECK_ROWS = 3;
    private static final int DECKS_AFT_OF_CAR = 2;
    private static final double DECKS_NARROWEST = 0.95;
    private static final int FAIRING_HIGHEST = 16;
    private static final double POD_SKIN = 1.2;
    private static final int[][] AHEAD_THRUSTERS = {{-1, -1}, {0, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}};
    private static final int[][] ASTERN_THRUSTERS = {{-1, 0}, {1, 0}};

    private static final List<Function<ZeppelinLayout, ZeppelinPiece>> PIECES = List.of(
        ZeppelinSkyDeck::new,
        ZeppelinSkyDeckLaunch::new,
        ZeppelinCellGallery::new,
        ZeppelinDecks::new,
        ZeppelinFlankScreen::new,
        ZeppelinLights::new,
        ZeppelinHornCord::new,
        ZeppelinLiverySelector::new,
        ZeppelinCameraDisplay::new,
        ZeppelinFestive::new,
        ZeppelinColours::new,
        ZeppelinChristening::new,
        ZeppelinEngineRooms::new,
        ZeppelinTrimCar::new,
        ZeppelinTechnoRoom::new,
        ZeppelinLookout::new,
        ZeppelinUpShip::new,
        ZeppelinScreens::new,
        ZeppelinSearchlights::new,
        ZeppelinFloodlights::new,
        ZeppelinBoost::new,
        ZeppelinPost::new,
        ZeppelinTowedBanner::new,
        ZeppelinSkyCrane::new,
        ZeppelinFlightDeck::new,
        ZeppelinSkywriting::new,
        ZeppelinPaintings::new,
        ZeppelinDeckRail::new);

    private final AirframePalette.Balloon palette;
    private final ZeppelinOptions options;
    private final Map<BlockPos, BlockState> cells = new HashMap<>();
    private final Map<BlockPos, Fitting> fittings = new HashMap<>();
    private final List<ZeppelinShape.Cell> balloons = new ArrayList<>();
    private final List<List<BlockPos>> burnerRelays = new ArrayList<>();
    private final List<Double> cellGas = new ArrayList<>();
    private final Map<Integer, List<BlockPos>> aheadRelays = new HashMap<>();
    private final Map<Integer, List<BlockPos>> asternRelays = new HashMap<>();
    private final List<BlockPos> engineCars = new ArrayList<>();
    private final double scale;
    private final int length;
    private final int axis;
    private final double axisHeight;
    private final int deckFront;
    private final int deckBack;
    private final int deckBase;
    private final boolean twoDecks;
    private final int gangway;
    private final double[] radii;
    private int stairsTop;
    private Car car;
    private int air = -1;

    private ZeppelinLayout(AirframePalette.Balloon palette, ZeppelinOptions options) {
        this.palette = palette;
        this.options = options;
        this.scale = options.size().scale();
        this.length = (int) Math.ceil(LENGTH * scale);
        this.axis = options.size().axis();
        this.axisHeight = axis / scale;
        this.radii = new double[length + 4];
        for (int z = -2; z <= length + 1; z++) {
            radii[z + 2] = radius((z + 0.5) / scale) * scale;
        }
        int carBack = (int) Math.round(CAR_FRONT * scale) + CAR_ROWS;
        this.deckFront = Math.max((int) Math.ceil(DECKS_FRONT * scale), carBack + DECKS_AFT_OF_CAR);
        int back = deckFront;
        while (back < deckFront + DECK_ROWS && radiusAt(back + 1) >= DECKS_NARROWEST * RADIUS * scale) {
            back++;
        }
        this.deckBack = back;
        this.deckBase = (int) Math.round(ZeppelinShape.belly((deckFront + deckBack) / 2.0 / scale, axisHeight) * scale);
        this.twoDecks = deckBase + UPPER_DECK_ROWS + ROOM_HEIGHT + 1 < axis - 1;
        this.gangway = twoDecks ? axis - 1 : deckBase + SINGLE_DECK_ROWS + ROOM_HEIGHT + 2;
    }

    public static ZeppelinLayout create(ZeppelinOptions options) {
        ZeppelinLayout layout = new ZeppelinLayout(AirframePalette.balloon(), options);
        layout.cover();
        layout.rings();
        layout.gasCells();
        layout.controlCar();
        layout.decks();
        layout.gangway();
        for (int engine = 0; engine < 4; engine++) {
            layout.engineCar(engine);
        }
        layout.fins();
        for (Function<ZeppelinLayout, ZeppelinPiece> kind : PIECES) {
            ZeppelinPiece piece = kind.apply(layout);
            if (piece.fits(options.size()) && piece.wanted(options)) {
                piece.build();
            }
        }
        layout.countAir();
        return layout;
    }

    boolean inHull(int x, int y, int z) {
        return ZeppelinShape.inHull(x / scale, (y + 0.5) / scale, (z + 0.5) / scale, axisHeight);
    }

    double depthAt(int x, int y, int z) {
        return ZeppelinShape.depth(x / scale, (y + 0.5) / scale, (z + 0.5) / scale, axisHeight) * scale;
    }

    void set(int x, int y, int z, BlockState state) {
        cells.put(new BlockPos(x, y, z), state);
    }

    BlockState stateAt(int x, int y, int z) {
        return cells.getOrDefault(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
    }

    boolean isOpen(int x, int y, int z) {
        return !cells.containsKey(new BlockPos(x, y, z));
    }

    int wallX(int y, int z) {
        for (int x = reach(); x > 0; x--) {
            if (isOpen(x, y, z) && inHull(x, y, z) && !isOpen(x, y - 1, z)) {
                return x;
            }
        }
        return 0;
    }

    void clear(int x, int y, int z) {
        cells.remove(new BlockPos(x, y, z));
    }

    double radiusAt(int z) {
        return z < -2 || z > length + 1 ? 0 : radii[z + 2];
    }

    @FunctionalInterface
    private interface Cell {
        void at(int x, int y, int z);
    }

    private static void box(int x0, int y0, int z0, int x1, int y1, int z1, Cell cell) {
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            cell.at(pos.getX(), pos.getY(), pos.getZ());
        }
    }

    private int reach() {
        return (int) Math.ceil(RADIUS * scale) + 1;
    }

    private void cover() {
        int reach = reach() + 1;
        box(-reach, axis - reach, -1, reach, axis + reach, length, this::coverAt);
    }

    private void coverAt(int x, int y, int z) {
        double across = Math.hypot(x, y + 0.5 - axis);
        double widest = Math.max(radiusAt(z - 1), Math.max(radiusAt(z), radiusAt(z + 1)));
        double narrowest = Math.min(radiusAt(z - 1), Math.min(radiusAt(z), radiusAt(z + 1)));
        if (across > widest + COVER_BAND_OUT || across < narrowest - COVER_BAND_IN) {
            return;
        }
        int shape = coverShape(x, y, z);
        if (shape != ShellGeometry.NONE) {
            BlockState skin = promenade(x, y, z) ? SkylinersRegistry.HULL_GLASS.get().defaultBlockState()
                : SkylinersRegistry.ZEPPELIN_COVER.get().defaultBlockState();
            set(x, y, z, ShellBlock.withShape(skin, shape));
        }
    }

    private int coverShape(int x, int y, int z) {
        return SurfaceCut.shape(hull, x - 0.5, y, z);
    }

    private final SurfaceCut.Surface hull = new SurfaceCut.Surface() {
        @Override
        public double depth(double x, double y, double z) {
            return ZeppelinShape.depth(x / scale, y / scale, z / scale, axisHeight) * scale;
        }

        @Override
        public double[] outward(double x, double y, double z) {
            return ZeppelinShape.outward(x / scale, y / scale, z / scale, axisHeight);
        }
    };

    private boolean promenade(int x, int y, int z) {
        int floor = upperDeckRow();
        if (y <= floor || y > floor + ROOM_HEIGHT - 1 || z < deckFront() || z > deckBack()) {
            return false;
        }
        double[] out = outward(x / scale, (y + 0.5) / scale, (z + 0.5) / scale, axisHeight);
        return Math.abs(out[0]) >= WINDOW_FACING;
    }

    private void rings() {
        for (int ring = 0; ring <= CELLS; ring++) {
            int z = (int) Math.floor(ringAt(ring) * scale);
            int reach = (int) Math.ceil(radiusAt(z)) + 1;
            box(-reach, axis - reach, z, reach, axis + reach, z, this::ringBlockAt);
        }
    }

    private void ringBlockAt(int x, int y, int z) {
        double depth = depthAt(x, y, z);
        if (depth < -RING_INSET && depth >= -RING_INSET - RING_DEPTH && isOpen(x, y, z)) {
            set(x, y, z, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
    }

    private void gasCells() {
        for (int cell = 0; cell < CELLS; cell++) {
            balloons.add(ZeppelinShape.Cell.of(cell, axisHeight, options.size().cells()));
        }
        for (int cell = 0; cell < CELLS; cell++) {
            burnerRelays.add(gasCell(cell));
        }
    }

    private record CellBox(int front, int back, int across, int low, int high) {
    }

    private CellBox cellBox(int cell) {
        ZeppelinShape.Cell balloon = balloons.get(cell);
        return new CellBox((int) Math.floor((balloon.middle() - balloon.halfLength()) * scale) - 1,
            (int) Math.ceil((balloon.middle() + balloon.halfLength()) * scale) + 1, (int) Math.ceil(balloon.halfWidth() * scale) + 1,
            (int) Math.floor((balloon.centreY() - balloon.halfHeight()) * scale) - 1, (int) Math.ceil((balloon.centreY() + balloon.halfHeight()) * scale) + 1);
    }

    private List<BlockPos> gasCell(int cell) {
        String[] colours = options.livery().cellColours();
        BlockState envelope = palette.envelope(colours[cell % colours.length]);
        CellBox around = cellBox(cell);
        box(-around.across(), around.low(), around.front(), around.across(), around.high(), around.back(), (x, y, z) -> envelopeAt(cell, envelope, x, y, z));
        hangers(cell);
        int middle = (int) Math.floor(balloons.get(cell).middle() * scale);
        int bottom = around.low();
        while (bottom < around.high() && !inCell(cell, 0, bottom, middle)) {
            bottom++;
        }
        return burners(cell, bottom + BURNER_RISE);
    }

    private int gasHeld(int cell) {
        CellBox around = cellBox(cell);
        int[] held = {0};
        box(-around.across(), around.low(), around.front(), around.across(), around.high(), around.back(), (x, y, z) -> held[0] += inGas(cell, x, y, z) ? 1 : 0);
        return held[0];
    }

    private void envelopeAt(int cell, BlockState envelope, int x, int y, int z) {
        if (inCell(cell, x, y, z) && onCellWall(cell, x, y, z)) {
            set(x, y, z, envelope);
        }
    }

    boolean inCell(int cell, int x, int y, int z) {
        return balloons.get(cell).contains(x / scale, (y + 0.5) / scale, (z + 0.5) / scale);
    }

    private boolean onCellWall(int cell, int x, int y, int z) {
        for (BlockPos beside : BlockPos.betweenClosed(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1)) {
            if (!inCell(cell, beside.getX(), beside.getY(), beside.getZ())) {
                return true;
            }
        }
        return false;
    }

    boolean inGas(int cell, int x, int y, int z) {
        return inCell(cell, x, y, z) && !onCellWall(cell, x, y, z);
    }

    private void hangers(int cell) {
        int middle = (int) Math.floor(balloons.get(cell).middle() * scale);
        for (int z = middle - HANGER_SPACING; z <= middle + HANGER_SPACING; z += HANGER_SPACING) {
            hanger(cell, z);
        }
    }

    private void hanger(int cell, int z) {
        int y = axis + reach();
        while (y > axis && !(isOpen(0, y, z) && inHull(0, y, z))) {
            y--;
        }
        int top = y;
        while (y > axis && isOpen(0, y, z)) {
            y--;
        }
        if (y <= axis || !inCell(cell, 0, y, z)) {
            return;
        }
        for (int at = y + 1; at <= top; at++) {
            set(0, at, z, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
    }

    private List<BlockPos> burners(int cell, int row) {
        List<BlockPos> relays = new ArrayList<>();
        if (palette.burner().isEmpty()) {
            cellGas.add(0.0);
            return relays;
        }
        int held = gasHeld(cell);
        double size = cellScale(cell);
        int pattern = Math.max(LEAST_BURNERS, (int) Math.round(MOST_BURNERS * size * size));
        int count = Math.max(1, Math.min(pattern, (int) Math.ceil(held / ZeppelinPilot.BURNER_GAS)));
        int middle = (int) Math.floor(balloons.get(cell).middle() * scale);
        int pairs = (count + 1) / 2;
        for (int i = 0; i < count; i++) {
            int across = (i / 2) * BURNER_SPACING - (pairs - 1) * BURNER_SPACING / 2;
            int z = middle + (i % 2 == 0 ? -BURNER_STAGGER : BURNER_STAGGER);
            if (inGas(cell, across, row, z) && inGas(cell, across + 1, row, z)) {
                relays.add(burner(across, row, z));
            }
        }
        BlockPos room = relays.isEmpty() ? roomForBurner(cell, row, middle) : null;
        if (room != null) {
            relays.add(burner(room.getX(), room.getY(), room.getZ()));
        }
        turnDown(relays, held);
        return relays;
    }

    @Nullable
    private BlockPos roomForBurner(int cell, int from, int middle) {
        CellBox around = cellBox(cell);
        for (int y = from; y < around.high(); y++) {
            BlockPos room = roomInRow(cell, y, middle, around);
            if (room != null) {
                return room;
            }
        }
        return null;
    }

    @Nullable
    private BlockPos roomInRow(int cell, int y, int middle, CellBox around) {
        for (int k = 0; k <= around.back() - around.front(); k++) {
            int z = middle + (k % 2 == 0 ? k / 2 : -(k + 1) / 2);
            for (int x = -around.across(); x < around.across(); x++) {
                if (inGas(cell, x, y, z) && inGas(cell, x + 1, y, z)) {
                    return new BlockPos(x, y, z);
                }
            }
        }
        return null;
    }

    private void turnDown(List<BlockPos> relays, int held) {
        double each = relays.isEmpty() ? 0 : Math.min(ZeppelinPilot.BURNER_GAS, (double) held / relays.size());
        if (each < ZeppelinPilot.BURNER_GAS) {
            for (BlockPos relay : relays) {
                fittings.put(relay.west(), Burners.turnedDown(Math.max(1, (int) each)));
            }
        }
        cellGas.add(each * relays.size());
    }

    private BlockPos burner(int x, int y, int z) {
        set(x, y, z, palette.burner().orElseThrow());
        set(x + 1, y, z, SkylinersRegistry.THRUST_RELAY.get().defaultBlockState().setValue(ThrustRelayBlock.POWER, PILOT_FLAME));
        for (int below = y - 1; below > 0 && isOpen(x + 1, below, z); below--) {
            set(x + 1, below, z, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
        return new BlockPos(x + 1, y, z);
    }

    int gangwayRow() {
        return gangway;
    }

    private void gangway() {
        int from = (int) Math.floor(ringAt(1) * scale);
        int to = (int) Math.ceil(ringAt(CELLS - 1) * scale);
        for (int z = from; z <= to; z++) {
            gangwayRow(z);
        }
        for (int ring = 1; ring < CELLS; ring++) {
            post((int) Math.floor(ringAt(ring) * scale));
        }
        gangwayLanding(stairsTop);
    }

    private void gangwayRow(int z) {
        int row = gangwayRow();
        BlockState catwalk = SkylinersRegistry.ZEPPELIN_CATWALK.get().defaultBlockState();
        BlockState rail = SkylinersRegistry.CABIN_RAIL.get().defaultBlockState();
        for (int x = -GANGWAY_HALF_WIDTH; x <= GANGWAY_HALF_WIDTH; x++) {
            boolean lamp = Math.abs(x) == GANGWAY_HALF_WIDTH && Math.floorMod(z, LAMP_SPACING) == 0;
            set(x, row, z, lamp ? SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState() : catwalk);
        }
        set(-GANGWAY_HALF_WIDTH, row + 1, z, CabinRailBlock.along(stateAt(-GANGWAY_HALF_WIDTH, row + 1, z), Direction.WEST, catwalk, rail));
        set(GANGWAY_HALF_WIDTH, row + 1, z, CabinRailBlock.along(stateAt(GANGWAY_HALF_WIDTH, row + 1, z), Direction.EAST, catwalk, rail));
    }

    private void post(int z) {
        int y = gangwayRow() - 1;
        while (y > 0 && isOpen(0, y, z) && inHull(0, y, z)) {
            y--;
        }
        if (!stateAt(0, y, z).is(SkylinersRegistry.ZEPPELIN_GIRDER.get()) && inHull(0, y, z)) {
            return;
        }
        for (int at = y + 1; at < gangwayRow(); at++) {
            set(0, at, z, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
    }

    private void gangwayLanding(int z) {
        int row = gangwayRow();
        int outer = GANGWAY_HALF_WIDTH + 2 + FLIGHT_WIDTH;
        for (int at = z; at <= z + FLIGHT_WIDTH; at++) {
            for (int x = GANGWAY_HALF_WIDTH + 1; x <= outer; x++) {
                landingAt(x, row, at);
            }
            clear(GANGWAY_HALF_WIDTH, row + 1, at);
            railAlong(outer, row, at, Direction.EAST);
        }
        for (int x = GANGWAY_HALF_WIDTH + 1; x <= outer; x++) {
            railAlong(x, row, z + FLIGHT_WIDTH, Direction.SOUTH);
        }
        for (int x = GANGWAY_HALF_WIDTH + 1; x < outer - FLIGHT_WIDTH + 1; x++) {
            railAlong(x, row, z, Direction.NORTH);
        }
    }

    private void landingAt(int x, int y, int z) {
        if (!stateAt(x, y, z).is(SkylinersRegistry.CABIN_STAIRS.get())) {
            set(x, y, z, SkylinersRegistry.ZEPPELIN_CATWALK.get().defaultBlockState());
        }
    }

    int lowerDeckRow() {
        return twoDecks() ? LOWER_DECK_ROWS + deckBase() : upperDeckRow();
    }

    int upperDeckRow() {
        return (twoDecks() ? UPPER_DECK_ROWS : SINGLE_DECK_ROWS) + deckBase();
    }

    boolean twoDecks() {
        return twoDecks;
    }

    int deckFront() {
        return deckFront;
    }

    int deckBack() {
        return deckBack;
    }

    private int deckBase() {
        return deckBase;
    }

    private void decks() {
        int front = deckFront();
        int back = deckBack();
        int lower = lowerDeckRow();
        int upper = upperDeckRow();
        int reach = reach();
        int[] floors = twoDecks() ? new int[]{lower, upper, upper + ROOM_HEIGHT + 1} : new int[]{upper, upper + ROOM_HEIGHT + 1};
        for (int row : floors) {
            box(-reach, row, front, reach, row, back, this::deckFloorAt);
        }
        int middle = (front + back) / 2;
        if (twoDecks()) {
            stairs(LOWER_FLIGHT_ACROSS, lower + 1, middle - LOWER_FLIGHT_AHEAD, upper - lower, Direction.NORTH);
        }
        int rise = gangwayRow() - upper;
        stairs(GANGWAY_HALF_WIDTH + 3, upper + 1, middle + UPPER_FLIGHT_AFT, rise, Direction.SOUTH);
        stairsTop = middle + UPPER_FLIGHT_AFT + rise - 1;
        boardingStairs(-BOARDING_ACROSS, lower, front + BOARDING_AFT);
        boardingStairs(BOARDING_ACROSS, lower, front + BOARDING_AFT);
    }

    private void deckFloorAt(int x, int y, int z) {
        if (depthAt(x, y, z) > -DECK_INSET || !isOpen(x, y, z)) {
            return;
        }
        boolean lit = Math.floorMod(x, LAMP_SPACING) == 0 && Math.floorMod(z, LAMP_SPACING) == 0;
        set(x, y, z, lit ? SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState() : SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState());
    }

    private void stairs(int x, int from, int z, int rise, Direction climbs) {
        for (int k = 0; k < rise; k++) {
            for (int dx = 0; dx < FLIGHT_WIDTH; dx++) {
                step(x + dx, from + k, z + climbs.getStepZ() * k, climbs, Integer.MAX_VALUE);
            }
        }
        for (int k = 0; k < rise; k++) {
            railAlong(x, from + k, z + climbs.getStepZ() * k, Direction.WEST);
            railAlong(x + FLIGHT_WIDTH - 1, from + k, z + climbs.getStepZ() * k, Direction.EAST);
        }
    }

    void railAlong(int x, int y, int z, Direction edge) {
        BlockState rail = SkylinersRegistry.CABIN_RAIL.get().defaultBlockState();
        set(x, y + 1, z, CabinRailBlock.along(stateAt(x, y + 1, z), edge, stateAt(x, y, z), rail));
    }

    void fixToCover(int x, int y, int z, Direction toCover) {
        BlockPos cover = new BlockPos(x, y, z).relative(toCover);
        BlockState there = stateAt(cover.getX(), cover.getY(), cover.getZ());
        if (!ShellGeometry.whole(ShellBlock.shape(there), toCover.getOpposite())) {
            set(cover.getX(), cover.getY(), cover.getZ(), ShellBlock.withShape(there, ShellGeometry.WHOLE));
        }
    }

    void coverUnder(int x, int deck, int z) {
        BlockState cover = ShellBlock.withShape(SkylinersRegistry.ZEPPELIN_COVER.get().defaultBlockState(), ShellGeometry.WHOLE);
        int y = deck - 1;
        while (isOpen(x, y, z) && !inHull(x, y, z)) {
            set(x, y, z, cover);
            y--;
        }
        fixToCover(x, y + 1, z, Direction.DOWN);
    }

    private void step(int x, int y, int z, Direction climbs, int highest) {
        BlockState step = SkylinersRegistry.CABIN_STAIRS.get().defaultBlockState().setValue(CabinStairsBlock.FACING, climbs);
        set(x, y, z, step);
        if (y > 0) {
            set(x, y - 1, z, step.setValue(CabinStairsBlock.HALF, Half.TOP));
        }
        for (int head = 1; head <= HEADROOM && y + head <= highest; head++) {
            clearHead(x, y + head, z);
        }
    }

    private void clearHead(int x, int y, int z) {
        if (!stateAt(x, y, z).is(SkylinersRegistry.ZEPPELIN_GIRDER.get())) {
            clear(x, y, z);
        }
    }

    private void boardingStairs(int x, int deck, int foot) {
        int outboard = Integer.signum(x);
        int left = Math.max(x, x - outboard);
        int rise = deck + 1;
        int fitting = AirstairFlight.sectionsFor(rise, BOARDING_BAY);
        int sections = fitting > 0 ? fitting : AirstairFlight.MOST_SECTIONS;
        int headRow = foot + rise;
        BlockPos head = new BlockPos(left, deck + 1, headRow);
        BlockPos button = new BlockPos(x + outboard, deck + 1, headRow);
        int well = Math.max((int) Math.ceil(AirstairFlight.bayLength(rise, sections)) + 1, stepsInside(head, rise));
        List<AirstairControllerBlockEntity.Step> hatch = new ArrayList<>();
        box(left - 1, 0, headRow - well, left, deck, headRow - 1, (at, y, along) -> addHatch(hatch, at, y, along, button));
        set(button.getX(), button.getY(), button.getZ(), SkylinersRegistry.BOARDING_STAIRS_BUTTON.get().defaultBlockState()
            .setValue(ButtonBlock.FACE, AttachFace.FLOOR).setValue(ButtonBlock.FACING, Direction.SOUTH));
        fit(button, (blockEntity, rotation) -> rigAirstairs(blockEntity, head.subtract(button), rise, sections, hatch, rotation));
    }

    private int stepsInside(BlockPos head, int rise) {
        int inside = 0;
        for (int down = 1; down <= rise; down++) {
            inside = openOver(head.getX(), head.getY() - down, head.getZ() - down)
                && openOver(head.getX() - 1, head.getY() - down, head.getZ() - down) ? inside : down;
        }
        return inside;
    }

    private boolean openOver(int x, int y, int z) {
        for (int up = 0; up <= HEADROOM; up++) {
            if (!stateAt(x, y + up, z).isAir()) {
                return false;
            }
        }
        return true;
    }

    private void addHatch(List<AirstairControllerBlockEntity.Step> hatch, int x, int y, int z, BlockPos button) {
        BlockState state = stateAt(x, y, z);
        if (!state.isAir()) {
            hatch.add(new AirstairControllerBlockEntity.Step(new BlockPos(x, y, z).subtract(button), state));
        }
    }

    private static void rigAirstairs(BlockEntity blockEntity, BlockPos head, int rise, int sections, List<AirstairControllerBlockEntity.Step> hatch,
                                     Rotation rotation) {
        if (blockEntity instanceof BoardingStairsBlockEntity stairs) {
            stairs.rigAirstairs(head.rotate(rotation), rotation.rotate(Direction.NORTH), rotation.rotate(Direction.WEST), rise, sections,
                hatch.stream().map(part -> new AirstairControllerBlockEntity.Step(part.offset().rotate(rotation), part.state().rotate(rotation))).toList());
        }
    }

    record Car(int front, int back, int half, int floor, int roof) {
        int lounge() {
            return (front + back) / 2;
        }

        boolean wall(int x, int z) {
            return Math.abs(x) == half || z == front || z == back;
        }
    }

    private void controlCar() {
        int front = (int) Math.round(CAR_FRONT * scale);
        Car car = new Car(front, front + CAR_ROWS, CAR_HALF, CAR_FLOOR_ROW, CAR_FLOOR_ROW + CAR_ROOM + 1);
        box(-car.half(), car.floor(), car.front(), car.half(), car.roof(), car.back(), (x, y, z) -> set(x, y, z, carBlock(car, x, y, z)));
        for (int z = car.front() + 2; z < car.back(); z += LAMP_SPACING / 2) {
            for (int x = -CAR_LAMP_OUT; x <= CAR_LAMP_OUT; x += CAR_LAMP_OUT) {
                set(x, car.roof(), z, SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState());
            }
        }
        new ZeppelinControlCar(this).fit(car.front(), car.back(), car.floor());
        this.car = car;
        set(0, car.floor() - 1, car.lounge(), SkylinersRegistry.LANDING_GEAR_TIRE.get().defaultBlockState());
        neck(car.back() - 1, car.floor() + 1, car.roof());
        set(-car.half() - 1, car.floor() + CALL_BUTTON_UP, car.front() + CALL_BUTTON_AFT, SkylinersRegistry.BOARDING_STAIRS_BUTTON.get().defaultBlockState()
            .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.WEST));
        box(-car.half(), car.roof() + 1, car.front(), car.half(), car.roof() + 1, car.back(), this::fairingAt);
    }

    private void fairingAt(int x, int y, int z) {
        BlockState cover = ShellBlock.withShape(SkylinersRegistry.ZEPPELIN_COVER.get().defaultBlockState(), ShellGeometry.WHOLE);
        for (int at = y; at < y + FAIRING_HIGHEST && isOpen(x, at, z) && !inHull(x, at, z); at++) {
            set(x, at, z, cover);
        }
    }

    private BlockState carBlock(Car car, int x, int y, int z) {
        boolean wall = car.wall(x, z);
        if (y == car.floor()) {
            if (wall) {
                return SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState();
            }
            return z > car.lounge() ? SkylinersRegistry.HULL_GLASS.get().defaultBlockState() : SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState();
        }
        if (y == car.roof() || wall && y < car.floor() + CAR_SILL) {
            return SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState();
        }
        return wall ? SkylinersRegistry.COCKPIT_GLASS.get().defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    private void neck(int z, int from, int roof) {
        int top = lowerDeckRow();
        for (int y = roof; y < top; y++) {
            box(-1, y, z - 1, 1, y, z + 1, (x, at, along) -> shaftWallAt(x, at, along, z));
        }
        BlockState catwalk = SkylinersRegistry.ZEPPELIN_CATWALK.get().defaultBlockState();
        for (int at = z - 1; at <= deckFront(); at++) {
            box(-1, top, at, 1, top, at, (x, y, along) -> corridorAt(x, y, along, catwalk));
        }
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        for (int y = from; y <= top; y++) {
            set(0, y, z, ladder);
        }
    }

    private void shaftWallAt(int x, int y, int z, int middle) {
        if (x != 0 || z != middle) {
            set(x, y, z, SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState());
        }
    }

    private void corridorAt(int x, int y, int z, BlockState catwalk) {
        if (isOpen(x, y, z) && inHull(x, y, z)) {
            set(x, y, z, catwalk);
        }
    }

    private record EngineCar(double station, int side) {
        static EngineCar of(int engine) {
            int side = engine < 2 ? -1 : 1;
            int pair = engine < 2 ? engine : 3 - engine;
            return new EngineCar(ENGINE_STATIONS[pair], side);
        }
    }

    private record Pod(int x, int y, int front, int back, double radius, double nose) {
        double radiusAt(int z) {
            return radius * Math.min(1, Math.sqrt(Math.max(0, (z - front + 0.5) / nose)));
        }
    }

    private void engineCar(int engine) {
        EngineCar car = EngineCar.of(engine);
        ZeppelinSize.EngineCarShape shape = options.size().engineCars();
        double hullRadius = radius(car.station());
        double drop = ENGINE_DROP * hullRadius;
        double out = Math.sqrt(hullRadius * hullRadius - drop * drop) * scale + shape.standoff();
        int station = (int) Math.round(car.station() * scale);
        Pod pod = new Pod((int) Math.round(car.side() * out), (int) Math.round((axisHeight - drop) * scale), station - shape.halfLength(),
            station + shape.halfLength(), shape.radius(), shape.nose());
        int reach = (int) Math.ceil(pod.radius());
        box(pod.x() - reach, pod.y() - reach, pod.front(), pod.x() + reach, pod.y() + reach, pod.back(), (x, y, z) -> podAt(pod, x, y, z));
        List<BlockPos> ahead = new ArrayList<>();
        for (int[] at : AHEAD_THRUSTERS) {
            thruster(pod.x() + at[0], pod.y() + at[1], pod.back(), Direction.NORTH);
            ahead.add(relay(pod.x() + at[0], pod.y() + at[1], pod.back() - 1));
        }
        BlockPos hub = new BlockPos(pod.x(), pod.y(), pod.back());
        set(hub.getX(), hub.getY(), hub.getZ(), SkylinersRegistry.PROPELLER.get().defaultBlockState().setValue(PropellerBlock.FACING, Direction.NORTH));
        if (shape.propellerReach() != PropellerBlockEntity.FULL_REACH) {
            fittings.put(hub, (blockEntity, rotation) -> reachTo(blockEntity, shape.propellerReach()));
        }
        ahead.add(hub);
        List<BlockPos> astern = new ArrayList<>();
        for (int[] at : ASTERN_THRUSTERS) {
            thruster(pod.x() + at[0], pod.y() + at[1], pod.front(), Direction.SOUTH);
            astern.add(relay(pod.x() + at[0], pod.y() + at[1], pod.front() + 1));
        }
        closeBehind(pod.x(), pod.y(), pod.back() - 1);
        closeBehind(pod.x(), pod.y(), pod.front() + 1);
        aheadRelays.put(engine, ahead);
        asternRelays.put(engine, astern);
        engineCars.add(new BlockPos(pod.x(), pod.y(), (pod.front() + pod.back()) / 2));
        strut(pod.x(), pod.y(), station, car.side(), pod.radius());
    }

    private void closeBehind(int x, int y, int z) {
        if (stateAt(x, y, z).isAir() && !isOpen(x, y, z)) {
            set(x, y, z, SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState());
        }
    }

    private static void reachTo(BlockEntity blockEntity, float reach) {
        if (blockEntity instanceof PropellerBlockEntity propeller) {
            propeller.reachTo(reach);
        }
    }

    private void podAt(Pod pod, int x, int y, int z) {
        double off = Math.hypot(x - pod.x(), y - pod.y());
        double radius = pod.radiusAt(z);
        if (off > radius) {
            return;
        }
        boolean skin = off > radius - POD_SKIN || z == pod.front() || z == pod.back();
        set(x, y, z, skin ? SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState() : Blocks.AIR.defaultBlockState());
    }

    BlockPos relay(int x, int y, int z) {
        set(x, y, z, SkylinersRegistry.THRUST_RELAY.get().defaultBlockState());
        return new BlockPos(x, y, z);
    }

    boolean booster(int x, int y, int z, Direction pushes) {
        if (palette.engine().isEmpty()) {
            return false;
        }
        set(x, y, z, AirframePalette.with(palette.engine().get(), "facing", pushes.getSerializedName()));
        fittings.put(new BlockPos(x, y, z), Thrusters.thrust(EngineFlames.PROPULSION_PLUME, 1));
        return true;
    }

    private void thruster(int x, int y, int z, Direction pushes) {
        if (palette.engine().isEmpty()) {
            return;
        }
        set(x, y, z, AirframePalette.with(palette.engine().get(), "facing", pushes.getSerializedName()));
        fittings.put(new BlockPos(x, y, z), Thrusters.thrust(EngineFlames.NONE, options.size().engineCars().thrust()));
    }

    private void strut(int x, int y, int z, int side, double podRadius) {
        int start = x - side * (int) Math.ceil(podRadius);
        for (int at = start; at * side > 0 && !inHull(at, y, z); at -= side) {
            strutAt(at, y, z);
        }
        int end = start;
        while (stateAt(end - side, y, z).is(SkylinersRegistry.ZEPPELIN_GIRDER.get())) {
            end -= side;
        }
        fixToCover(end, y, z, side > 0 ? Direction.WEST : Direction.EAST);
    }

    private void strutAt(int x, int y, int z) {
        if (isOpen(x, y, z)) {
            set(x, y, z, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
    }

    private void fins() {
        int lowest = Integer.MAX_VALUE;
        int lowestZ = 0;
        for (int z = (int) Math.floor(FIN_ROOT_FRONT * scale); z <= Math.ceil(FIN_ROOT_BACK * scale); z++) {
            int reach = (int) Math.round(finReach((z + 0.5) / scale) * scale);
            for (Direction way : new Direction[]{Direction.UP, Direction.EAST, Direction.WEST}) {
                fin(way, z, reach);
            }
            int bottom = fin(Direction.DOWN, z, reach);
            if (bottom < lowest) {
                lowest = bottom;
                lowestZ = z;
            }
        }
        if (lowest == Integer.MAX_VALUE) {
            return;
        }
        for (int y = 1; y < lowest; y++) {
            set(0, y, lowestZ, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
        set(0, 0, lowestZ, SkylinersRegistry.LANDING_GEAR_TIRE.get().defaultBlockState());
    }

    private int fin(Direction way, int z, int reach) {
        int end = Integer.MAX_VALUE;
        for (int k = 1; k <= reach; k++) {
            int x = way.getStepX() * k;
            int y = axis + way.getStepY() * k;
            if (y >= 1 && !inHull(x, y, z) && (isOpen(x, y, z) || stateAt(x, y, z).is(SkylinersRegistry.ZEPPELIN_COVER.get()))) {
                set(x, y, z, SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState());
                end = y;
            }
        }
        return end;
    }

    private void countAir() {
        int[] count = {0};
        forEachAir((x, y, z) -> count[0]++);
        air = count[0];
    }

    private void forEachAir(Cell cell) {
        for (int z = 0; z < length; z++) {
            int r = (int) Math.ceil(radiusAt(z)) + 1;
            box(-r, Math.max(0, axis - r), z, r, axis + r, z, (x, y, at) -> airAt(cell, x, y, at));
        }
    }

    private void airAt(Cell cell, int x, int y, int z) {
        if (inHull(x, y, z) && isOpen(x, y, z)) {
            cell.at(x, y, z);
        }
    }

    @Override
    public void inOrder(BiConsumer<BlockPos, BlockState> cell) {
        BlockState open = Blocks.AIR.defaultBlockState();
        forEachAir((x, y, z) -> cell.accept(new BlockPos(x, y, z), open));
        List<Map.Entry<BlockPos, BlockState>> sorted = new ArrayList<>(cells.entrySet());
        sorted.sort((a, b) -> a.getValue().isAir() != b.getValue().isAir()
            ? (a.getValue().isAir() ? -1 : 1)
            : Integer.compare(a.getKey().getY(), b.getKey().getY()));
        sorted.forEach(entry -> cell.accept(entry.getKey(), entry.getValue()));
    }

    @Override
    public int size() {
        return air + cells.size();
    }

    @Override
    public Map<BlockPos, Fitting> fittings() {
        return fittings;
    }

    @Override
    public boolean glued() {
        return false;
    }

    @Override
    public String message(String what) {
        return "message.skyliners.zeppelin_" + what;
    }

    void fit(BlockPos at, Fitting fitting) {
        fittings.put(at, fitting);
    }

    List<List<BlockPos>> burnerRelays() {
        return burnerRelays;
    }

    List<Double> cellGas() {
        return cellGas;
    }

    double liftMiddle() {
        double middle = 0;
        int burners = 0;
        for (int cell = 0; cell < burnerRelays.size(); cell++) {
            int count = burnerRelays.get(cell).size();
            middle += count * cellMiddle(cell) * scale;
            burners += count;
        }
        return burners > 0 ? middle / burners : 0;
    }

    Map<Integer, List<BlockPos>> aheadRelays() {
        return aheadRelays;
    }

    List<BlockPos> engineCars() {
        return engineCars;
    }

    Livery livery() {
        return options.livery();
    }

    Car car() {
        return car;
    }

    int axis() {
        return axis;
    }

    double scale() {
        return scale;
    }

    ZeppelinSize hullSize() {
        return options.size();
    }

    ZeppelinShape.Cell balloon(int cell) {
        return balloons.get(cell);
    }

    double belly(double aft) {
        return ZeppelinShape.belly(aft / scale, axisHeight) * scale;
    }

    int length() {
        return length;
    }

    Map<Integer, List<BlockPos>> asternRelays() {
        return asternRelays;
    }

    List<BlockPos> frameCorners() {
        BlockPos min = null;
        BlockPos max = null;
        for (BlockPos pos : cells.keySet()) {
            min = min == null ? pos : BlockPos.min(min, pos);
            max = max == null ? pos : BlockPos.max(max, pos);
        }
        return min == null ? List.of(BlockPos.ZERO, BlockPos.ZERO) : List.of(min, max);
    }
}
