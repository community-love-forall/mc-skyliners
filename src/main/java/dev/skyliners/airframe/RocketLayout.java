package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.RocketFlight;
import dev.skyliners.autopilot.RocketPilot;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.block.AutopilotScreenBlock;
import dev.skyliners.block.AutopilotScreenBlockEntity;
import dev.skyliners.block.FlightDisplayBlock;
import dev.skyliners.block.InstrumentPanelBlock;
import dev.skyliners.block.OvalWindowBlock;
import dev.skyliners.block.RocketFinish;
import dev.skyliners.block.RocketLiningPanelBlock;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

public final class RocketLayout extends HullLayout {
    private static final int EXHAUST_CLEAR = 11;
    private static final int ENGINE_ROOM = 5;
    private static final int[] STORIES = {9, 10, 9, 9, 12, 12, 11, 12, 14};
    static final int SHAFT = 2;
    static final int DOOR_HALF = 1;
    static final int DOOR_ROWS = 3;
    private static final int WINDOW_FROM = 1;
    private static final int COCKPIT_GLASS = 7;
    private static final double SOFFIT_REACH = 3;
    private static final double BELL_OUT = 2.75;
    private static final int[][] BELL_THRUSTERS = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int JETS_UP = 3;
    private static final int JETS_DOWN = 4;
    private static final int[][] FINS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final List<Function<RocketLayout, RocketPiece>> PIECES = List.of(
        RocketLadder::new,
        RocketAirstairs::new,
        RocketCameraDisplay::new,
        RocketLiverySelector::new,
        RocketLift::new,
        RocketPilotSeats::new,
        RocketCockpitControls::new,
        RocketSelfDestruct::new,
        RocketDome::new,
        RocketCockpitLights::new,
        RocketEntry::new,
        RocketMess::new,
        RocketBunks::new,
        RocketPool::new,
        RocketGreenhouse::new,
        RocketClub::new,
        RocketObservationDeck::new,
        RocketRoverBay::new,
        RocketCargoHold::new,
        RocketLab::new,
        RocketGirders::new,
        RocketGirderDecor::new,
        RocketWallLights::new,
        RocketPosters::new,
        RocketShaftDecor::new,
        RocketLedStrips::new,
        RocketWindowDimmers::new,
        RocketPaintings::new,
        RocketDomeLimit::new);
    private static final Livery BUILT_IN = Livery.MIDNIGHT;

    private final AirframePalette.Balloon palette;
    private final double scale;
    private final boolean rooms;
    private final int height;
    private final double radius;
    private final int bottom;
    private final int noseFoot;
    private final double base;
    private final List<Integer> floors = new ArrayList<>();
    private final List<List<BlockPos>> bells = new ArrayList<>();
    private final Map<Direction, BlockPos> topJets = new HashMap<>();
    private final Map<Direction, BlockPos> bottomJets = new HashMap<>();
    @Nullable
    private BlockPos head;
    @Nullable
    private RocketFlightDeck flightDeck;
    private RocketFinish nose = RocketFinish.COCKPIT;

    private final SurfaceCut.Surface surface = new SurfaceCut.Surface() {
        @Override
        public double depth(double x, double y, double z) {
            return RocketShape.depth(x / scale, y / scale, z / scale, base) * scale;
        }

        @Override
        public double[] outward(double x, double y, double z) {
            return RocketShape.outward(x / scale, y / scale, z / scale, base);
        }
    };

    private RocketLayout(AirframePalette.Balloon palette, double scale) {
        this.palette = palette;
        this.scale = scale;
        this.rooms = SkylinersConfig.ROCKET_ROOMS.get();
        this.height = heightRows(scale);
        this.radius = RocketShape.RADIUS * scale;
        this.bottom = bottomRow(scale);
        this.base = bottom / scale;
        this.noseFoot = noseFootRow(scale);
    }

    public static int heightRows(double scale) {
        return (int) Math.round(RocketShape.HEIGHT * scale);
    }

    private static int bottomRow(double scale) {
        return Math.max((int) Math.round(RocketShape.BASE * scale), EXHAUST_CLEAR);
    }

    private static int noseFootRow(double scale) {
        return (int) Math.round(RocketShape.NOSE_BASE * scale);
    }

    public static int[] storyRows(double scale) {
        int noseFoot = noseFootRow(scale);
        List<Integer> rows = new ArrayList<>();
        int floor = bottomRow(scale) + ENGINE_ROOM;
        for (int story : STORIES) {
            if (floor + story > noseFoot) {
                break;
            }
            rows.add(floor);
            floor += story;
        }
        rows.add(noseFoot);
        return rows.stream().mapToInt(Integer::intValue).toArray();
    }

    public static double radiusAt(double scale) {
        return RocketShape.RADIUS * scale;
    }

    public static int reachAt(double scale) {
        return (int) Math.ceil(RocketShape.FIN_TIP * scale) + 1;
    }

    public static List<int[]> footColumns(double scale) {
        double height = 0.5 / scale;
        double out = RocketShape.finReach(height) * scale;
        double in = RocketShape.finInner(height, bottomRow(scale) / scale) * scale;
        List<int[]> feet = new ArrayList<>();
        for (int[] fin : FINS) {
            addFoot(feet, fin, in, out);
        }
        return feet;
    }

    private static void addFoot(List<int[]> feet, int[] fin, double in, double out) {
        for (int i = 0; i <= out; i++) {
            addFootRow(feet, fin, i, in, out);
        }
    }

    private static void addFootRow(List<int[]> feet, int[] fin, int i, double in, double out) {
        for (int j = Math.max(0, i - 1); j <= i + 1; j++) {
            double across = Math.hypot(i, j);
            if (across <= out && across >= in) {
                feet.add(new int[]{fin[0] * i, fin[1] * j});
            }
        }
    }

    public static RocketLayout create() {
        RocketLayout layout = new RocketLayout(AirframePalette.balloon(), SkylinersConfig.SCALE.get());
        layout.skin();
        layout.fins();
        layout.stories();
        layout.windows();
        layout.shaft();
        layout.door();
        layout.engines();
        layout.jets();
        layout.cockpit();
        for (Function<RocketLayout, RocketPiece> kind : PIECES) {
            RocketPiece piece = kind.apply(layout);
            if (piece.wanted()) {
                piece.build();
            }
        }
        if (SkylinersConfig.ROCKET_FINISHES.get()) {
            layout.finishInside();
        }
        layout.joinGirders();
        layout.countAir();
        return layout;
    }

    private void finishInside() {
        Map<BlockPos, BlockState> finished = new HashMap<>();
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            BlockState done = finished(cell.getKey(), cell.getValue());
            if (done != null) {
                finished.put(cell.getKey(), done);
            }
        }
        cells.putAll(finished);
    }

    @Nullable
    private BlockState finished(BlockPos at, BlockState state) {
        if (state.is(SkylinersRegistry.CABIN_FLOOR.get())) {
            return withinSurface(at) ? finishedFloor(at.getY()) : null;
        }
        RocketFinish finish = at.getY() == domeFloor() ? RocketFinish.COCKPIT : finishAt(at.getY());
        if (finish != null && state.getBlock() instanceof OvalWindowBlock) {
            return state.setValue(OvalWindowBlock.WALL, OvalWindowBlock.Wall.of(finish));
        }
        if (!state.is(SkylinersRegistry.ZEPPELIN_COVER.get()) || finish == null) {
            return null;
        }
        int shape = ShellBlock.shape(state);
        if (shape != ShellGeometry.WHOLE) {
            return seenFromInside(at, null) ? SkylinersRegistry.ROCKET_LINED_COVER.get().lined(shape, finish) : null;
        }
        BlockState panel = SkylinersRegistry.ROCKET_LINING_PANEL.get().defaultBlockState().setValue(RocketFinish.PROPERTY, finish);
        boolean seen = false;
        for (Direction side : Direction.values()) {
            if (seenFromInside(at, side)) {
                panel = RocketLiningPanelBlock.linedOn(panel, side);
                seen = true;
            }
        }
        return seen ? panel : null;
    }

    @Nullable
    private BlockState finishedFloor(int y) {
        int story = floors.indexOf(y);
        if (y == noseFoot) {
            return SkylinersRegistry.ROCKET_FLOOR.get().between(RocketFinish.COCKPIT, RocketFinish.ofStory(floors.size() - 1));
        }
        if (story >= 0) {
            return SkylinersRegistry.ROCKET_FLOOR.get().between(RocketFinish.ofStory(story), RocketFinish.ofStory(Math.max(0, story - 1)));
        }
        RocketFinish within = finishAt(y);
        RocketFinish under = finishAt(y - 1);
        return within == null || under == null ? null : SkylinersRegistry.ROCKET_FLOOR.get().between(within, under);
    }

    @Nullable
    private RocketFinish finishAt(int y) {
        if (floors.isEmpty() || y < floors.getFirst()) {
            return null;
        }
        if (y >= noseFoot) {
            return y >= domeFloor() ? nose : RocketFinish.COCKPIT;
        }
        int story = 0;
        while (story + 1 < floors.size() && floors.get(story + 1) <= y) {
            story++;
        }
        return RocketFinish.ofStory(story);
    }

    boolean rooms() {
        return rooms;
    }

    int storyTop(int story) {
        return (story + 1 < floors.size() ? floors.get(story + 1) : noseFoot) - 1;
    }

    double radius() {
        return radius;
    }

    int reach() {
        return reachAt(scale);
    }

    List<Integer> floors() {
        return floors;
    }

    int frontSkin(int x, int y) {
        for (int z = -(int) Math.ceil(radius) - 2; z < 0; z++) {
            if (!isOpen(x, y, z)) {
                return z;
            }
        }
        return 0;
    }

    int cockpitFloor() {
        return noseFoot;
    }

    int domeFloor() {
        return noseFoot + COCKPIT_GLASS + 1;
    }

    int height() {
        return height;
    }

    void finishNose(RocketFinish finish) {
        nose = finish;
    }

    @Nullable
    BlockPos autopilot() {
        return head;
    }

    RocketFlightDeck flightDeck() {
        return flightDeck;
    }

    private void skin() {
        int out = (int) Math.ceil(radius) + 2;
        for (int y = bottom; y <= height; y++) {
            for (int x = -out; x <= out; x++) {
                skinRow(x, y, out);
            }
        }
    }

    private void skinRow(int x, int y, int out) {
        for (int z = -out; z <= out; z++) {
            int shape = SurfaceCut.shape(surface, x - 0.5, y, z - 0.5);
            if (shape != ShellGeometry.NONE && !behindGlass(x, y, z, shape)) {
                set(x, y, z, ShellBlock.withShape(skinAt(y), shape));
            }
        }
    }

    private BlockState skinAt(int y) {
        return cockpitGlass(y) ? SkylinersRegistry.SMOKED_GLASS.get().defaultBlockState() : SkylinersRegistry.ZEPPELIN_COVER.get().defaultBlockState();
    }

    private boolean cockpitGlass(int y) {
        return y > noseFoot && y <= noseFoot + COCKPIT_GLASS;
    }

    private boolean behindGlass(int x, int y, int z, int shape) {
        return shape == ShellGeometry.WHOLE && cockpitGlass(y) && !touchesSky(x, y, z);
    }

    private void fins() {
        int top = (int) Math.ceil(RocketShape.FIN_ROOT_TOP * scale);
        for (int[] fin : FINS) {
            for (int y = 0; y <= top; y++) {
                finRow(fin, y);
            }
        }
    }

    private void finRow(int[] fin, int y) {
        double height = (y + 0.5) / scale;
        double out = RocketShape.finReach(height) * scale;
        double in = RocketShape.finInner(height, base) * scale;
        for (int i = 0; i <= out; i++) {
            for (int j = Math.max(0, i - 1); j <= i + 1; j++) {
                finAt(fin[0] * i, y, fin[1] * j, in, out);
            }
        }
    }

    private void finAt(int x, int y, int z, double in, double out) {
        double across = Math.hypot(x, z);
        if (across <= out && across >= in && surface.depth(x, y + 0.5, z) > 0 && isOpen(x, y, z)) {
            set(x, y, z, SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState());
        }
    }

    private void stories() {
        int[] rows = storyRows(scale);
        for (int story = 0; story < rows.length - 1; story++) {
            floors.add(rows[story]);
            floorAt(rows[story]);
        }
        floorAt(noseFoot);
    }

    private void floorAt(int y) {
        int out = (int) Math.ceil(radius);
        for (int x = -out; x <= out; x++) {
            for (int z = -out; z <= out; z++) {
                floorBlock(x, y, z);
            }
        }
    }

    private void floorBlock(int x, int y, int z) {
        if (surface.depth(x, y + 0.5, z) < 0 && isOpen(x, y, z)) {
            set(x, y, z, SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState());
        }
    }

    private void windows() {
        for (int floor : floors) {
            for (Direction way : Direction.Plane.HORIZONTAL) {
                window(floor, way);
            }
        }
    }

    private void window(int floor, Direction way) {
        if (way == Direction.NORTH && floor == floors.getFirst() || RocketRoverBay.takesWindow(this, floor, way)) {
            return;
        }
        int pieces = OvalWindowBlock.COLUMNS * OvalWindowBlock.ROWS;
        Map<BlockPos, BlockState> window = new HashMap<>();
        for (int piece = 0; piece < pieces; piece++) {
            int column = piece % OvalWindowBlock.COLUMNS;
            int row = piece / OvalWindowBlock.COLUMNS;
            BlockPos at = windowPiece(floor, way, column, row);
            if (at == null) {
                return;
            }
            window.put(at, SkylinersRegistry.OVAL_WINDOW.get().piece(way, column, row));
        }
        cells.putAll(window);
    }

    BlockPos windowPiece(int floor, Direction way, int column, int row) {
        Direction left = way.getClockWise();
        int across = OvalWindowBlock.COLUMNS / 2 - column;
        int y = floor + WINDOW_FROM + OvalWindowBlock.ROWS - 1 - row;
        BlockPos skin = outermost(way, across * left.getStepX(), y, across * left.getStepZ());
        return skin != null && stateAt(skin.getX(), y, skin.getZ()).is(SkylinersRegistry.ZEPPELIN_COVER.get()) ? skin : null;
    }

    private void shaft() {
        if (floors.isEmpty()) {
            return;
        }
        int from = floors.getFirst();
        for (int y = from; y <= noseFoot; y++) {
            for (int x = -SHAFT; x <= SHAFT; x++) {
                shaftRow(x, y);
            }
        }
        List<Integer> landings = new ArrayList<>(floors);
        landings.add(noseFoot);
        for (int floor : landings) {
            doorway(floor);
        }
    }

    private void shaftRow(int x, int y) {
        for (int z = -SHAFT; z <= SHAFT; z++) {
            boolean wall = Math.abs(x) == SHAFT || Math.abs(z) == SHAFT;
            if (wall) {
                set(x, y, z, shaftWall(x, z));
            } else if (y > floors.getFirst()) {
                cells.remove(new BlockPos(x, y, z));
            }
        }
    }

    static BlockState shaftWall(int x, int z) {
        boolean corner = Math.abs(x) == SHAFT && Math.abs(z) == SHAFT;
        return corner ? SkylinersRegistry.STEEL_GIRDER.get().defaultBlockState() : SkylinersRegistry.LIFT_GLASS.get().defaultBlockState();
    }

    private void doorway(int floor) {
        for (int y = floor + 1; y <= floor + 2; y++) {
            cells.remove(new BlockPos(0, y, -SHAFT));
        }
    }

    private void door() {
        if (floors.isEmpty()) {
            return;
        }
        int floor = floors.getFirst();
        int front = -(int) Math.ceil(radius) - 1;
        for (int z = front; z < 0; z++) {
            doorColumn(floor, z);
        }
    }

    private void doorColumn(int floor, int z) {
        for (int x = -DOOR_HALF; x <= DOOR_HALF; x++) {
            for (int y = floor + 1; y <= floor + DOOR_ROWS; y++) {
                doorBlock(x, y, z);
            }
        }
    }

    private void doorBlock(int x, int y, int z) {
        if (!inside(x, y, z)) {
            cells.remove(new BlockPos(x, y, z));
        }
    }

    private void engines() {
        Optional<BlockState> engine = palette.engine();
        if (engine.isEmpty()) {
            return;
        }
        int out = (int) Math.round(BELL_OUT * scale);
        int[][] middles = {{0, 0}, {0, -out}, {out, 0}, {0, out}, {-out, 0}};
        for (int[] middle : middles) {
            List<BlockPos> relays = new ArrayList<>();
            for (int[] at : BELL_THRUSTERS) {
                relays.add(thruster(engine.get(), middle[0] + at[0], bottom, middle[1] + at[1], Direction.UP, EngineFlames.PROPULSION_PLUME));
            }
            bells.add(relays);
        }
    }

    private void jets() {
        Optional<BlockState> engine = palette.engine();
        if (engine.isEmpty()) {
            return;
        }
        ring(engine.get(), noseFoot - JETS_DOWN, topJets);
        ring(engine.get(), bottom + JETS_UP, bottomJets);
    }

    private void ring(BlockState engine, int y, Map<Direction, BlockPos> jets) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos skin = outermost(side, 0, y, 0);
            if (skin != null) {
                jets.put(side.getOpposite(), thruster(engine, skin.getX(), y, skin.getZ(), side.getOpposite(), EngineFlames.NONE));
            }
        }
    }

    private BlockPos outermost(Direction side, int fromX, int y, int fromZ) {
        for (int k = (int) Math.ceil(radius) + 2; k > 0; k--) {
            int x = fromX + side.getStepX() * k;
            int z = fromZ + side.getStepZ() * k;
            if (!isOpen(x, y, z)) {
                return new BlockPos(x, y, z);
            }
        }
        return null;
    }

    private void cockpit() {
        soffit();
        int front = -(int) Math.ceil(radius) - 1;
        flightDeck = RocketFlightDeck.plan(noseFoot, front, this::isOpen, (x, y, z) -> inFrom(x, y, z, 0), this::inside);
        BlockState casing = SkylinersRegistry.INSTRUMENT_PANEL.get().defaultBlockState().setValue(InstrumentPanelBlock.FACING, Direction.SOUTH)
            .setValue(InstrumentPanelBlock.BLANK, true);
        flightDeck.casing().forEach(at -> cells.put(at, casing));
        BlockState display = SkylinersRegistry.FLIGHT_DISPLAY.get().defaultBlockState().setValue(FlightDisplayBlock.FACING, Direction.SOUTH);
        flightDeck.flightDisplays().forEach(at -> cells.put(at, display));
        head = flightDeck.head();
        if (head == null) {
            return;
        }
        set(head.getX(), head.getY(), head.getZ(), SkylinersRegistry.AUTOPILOT.get().defaultBlockState().setValue(AutopilotBlock.FACING, Direction.NORTH));
        fit(head, (blockEntity, rotation) -> {
            if (blockEntity instanceof AutopilotBlockEntity autopilot) {
                wire(autopilot, head, rotation);
            }
        });
        if (flightDeck.screen() != null) {
            autopilotScreen(flightDeck.screen());
        }
    }

    private void autopilotScreen(BlockPos origin) {
        BlockState screen = SkylinersRegistry.AUTOPILOT_SCREEN.get().defaultBlockState().setValue(AutopilotScreenBlock.FACING, Direction.SOUTH);
        for (int part = 0; part < AutopilotScreenBlock.COLUMNS * AutopilotScreenBlock.ROWS; part++) {
            cells.put(origin.offset(part % AutopilotScreenBlock.COLUMNS, part / AutopilotScreenBlock.COLUMNS, 0),
                screen.setValue(AutopilotScreenBlock.PART, part));
        }
        BlockPos linked = head.subtract(origin);
        fit(origin, (blockEntity, rotation) -> {
            if (blockEntity instanceof AutopilotScreenBlockEntity shown) {
                shown.configure(linked.rotate(rotation));
            }
        });
    }

    private void soffit() {
        int y = domeFloor();
        int out = (int) Math.ceil(radius);
        int side = 2 * out + 1;
        for (int i = 0; i < side * side; i++) {
            int x = i % side - out;
            int z = i / side - out;
            if (isOpen(x, y, z) && inFrom(x, y, z, 0) && !inFrom(x, y, z, SOFFIT_REACH)) {
                set(x, y, z, SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState());
            }
        }
    }

    private void wire(AutopilotBlockEntity autopilot, BlockPos at, Rotation rotation) {
        List<List<BlockPos>> turned = bells.stream().map(relays -> offsets(at, relays, rotation)).toList();
        RocketFlight rocket = autopilot.wire(RocketFlight.class, at.getY());
        rocket.configure(turned, jets(at, topJets, rotation), jets(at, bottomJets, rotation), storyRows(scale), rooms);
        autopilot.paint(BUILT_IN);
        int reach = reach();
        List<BlockPos> frame = offsets(at, List.of(new BlockPos(-reach, 0, -reach), new BlockPos(reach, height, reach)), rotation);
        autopilot.frame(frame.get(0), frame.get(1));
    }

    private static RocketPilot.Jets jets(BlockPos at, Map<Direction, BlockPos> jets, Rotation rotation) {
        Function<Direction, BlockPos> offset = way -> jets.containsKey(way) ? jets.get(way).subtract(at).rotate(rotation) : null;
        return new RocketPilot.Jets(offset.apply(Direction.NORTH), offset.apply(Direction.EAST), offset.apply(Direction.SOUTH), offset.apply(Direction.WEST));
    }

    @Override
    SurfaceCut.Surface surface() {
        return surface;
    }

    @Override
    Box airBox() {
        int out = (int) Math.ceil(radius) + 1;
        return new Box(-out, bottom + 1, -out, out, height - 1, out);
    }

    @Override
    int handedBack() {
        return reach();
    }

    @Override
    public String message(String what) {
        return "message.skyliners.rocket_" + what;
    }
}
