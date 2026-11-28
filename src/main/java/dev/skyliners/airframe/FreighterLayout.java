package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.FreighterFlight;
import dev.skyliners.autopilot.FreighterPilot;
import dev.skyliners.block.AirstairControllerBlockEntity;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.block.AutopilotScreenBlock;
import dev.skyliners.block.AutopilotScreenBlockEntity;
import dev.skyliners.block.BarCounterBlock;
import dev.skyliners.block.BoardingRamp;
import dev.skyliners.block.BunkBlock;
import dev.skyliners.block.CabinRailBlock;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.CanopyLiningBlock;
import dev.skyliners.block.CanopyLiningBlockEntity;
import dev.skyliners.block.CargoCrateBlock;
import dev.skyliners.block.CoffeeMachineBlock;
import dev.skyliners.block.DeckRobotBlock;
import dev.skyliners.block.DimmingGlassBlock;
import dev.skyliners.block.DisplayShelfBlock;
import dev.skyliners.block.DrinkTapBlock;
import dev.skyliners.block.GalleyFridgeBlock;
import dev.skyliners.block.GalleyFridgeBlockEntity;
import dev.skyliners.block.GalleyOvenBlock;
import dev.skyliners.block.GalleyUnitBlock;
import dev.skyliners.block.LegBayBlockEntity;
import dev.skyliners.block.LightTone;
import dev.skyliners.block.Mount;
import dev.skyliners.block.PalletRackBlock;
import dev.skyliners.block.ParcelScannerBlock;
import dev.skyliners.block.PilotSeatBlock;
import dev.skyliners.block.RampPanelBlock;
import dev.skyliners.block.RampPanelBlockEntity;
import dev.skyliners.block.RobotBartenderBlock;
import dev.skyliners.block.RungLadderBlock;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import dev.skyliners.block.WallLightBlock;
import dev.skyliners.block.WindowDimmerBlock;
import dev.skyliners.block.WindowDimmerBlockEntity;
import dev.skyliners.club.BandstandBlock;
import dev.skyliners.console.ConsoleBlock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

public final class FreighterLayout extends HullLayout {
    static final double SCALE = 2.4;
    private static final double DECK = 3.0;
    static final double BULKHEAD = 9.5;
    static final int CORE = 2;
    private static final int CORE_INSIDE = 2 * CORE - 1;
    private static final int TURRET_LADDER_X = CORE - 1;
    static final double CORRIDOR = 6.5;
    private static final int[] ROOM_WALLS = {30, 90, 150, 210, 270, 330};
    private static final int[] DOORWAYS = {0, 60, 120, 180, 240, 300};
    private static final int DOOR_ROWS = 3;
    private static final double DOOR_HALF = 1.5;
    private static final List<FreighterShape.Part> PASSAGES =
        List.of(FreighterShape.Part.TUBE, FreighterShape.Part.POD, FreighterShape.Part.PRONG);
    private static final double PASSAGE_WALL = 1;
    private static final double LIFT_OUT = 4.9;
    private static final int[][] PLUS = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[] MAIN_BEARINGS = {165, 171, 177, 183, 189, 195};
    private static final int CANOPY_SPOKES = 4;
    private static final int CANOPY_RIBS = 6;
    private static final double LINING_IN = 0.6;
    private static final int LINING_SEARCH = 4;
    private static final int CUBE_CORNERS = 8;
    private static final int MAIN_ROWS_UP = 2;
    private static final double NOZZLE_OUT = 0.6;
    private static final double RETRO_OUT = 3.4;
    private static final int GRILLE_REACH = 30;
    private static final double GRILLE_STEP = 0.5;
    private static final int GRILLE_LOWEST_ROW = 1;
    private static final int GRILLE_HIGHEST_ROW = 3;
    private static final double NOSE_JET_OUT = 4.5;
    private static final double NOSE_JET_AHEAD = 19;
    private static final double TAIL_JET_OUT = 0.8;
    private static final double TAIL_JET_ASTERN = 10.8;
    private static final Direction[] JET_PUSHES = {Direction.EAST, Direction.WEST, Direction.EAST, Direction.WEST};
    private static final int NOSE_JETS = 2;
    private static final int PORT_NOSE_JET = 0;
    private static final int STARBOARD_NOSE_JET = 1;
    private static final int SEATS_BEHIND = 2;
    private static final int PILOTS_OUT = 2;
    private static final int JUMP_BEHIND = 2;
    private static final int SCREEN_OUT = 4;
    private static final int SCREEN_UP = 1;
    private static final int SCREEN_BEHIND = 1;
    private static final double ROBOT_OUT = 9;
    private static final int[] ROBOT_BEARINGS = {20, 200};
    private static final int RAMP_HEAD = 7;
    private static final int RAMP_MIDDLE = -2;
    private static final int RAMP_WIDTH = 3;
    private static final int RAMP_PANEL_OUT = 1;
    private static final int RAMP_PANEL_UP = 2;
    private static final int RAIL_FROM = 2;
    private static final int RAMP_BUTTON_LEG = 1;
    private static final int RAMP_BUTTON_UP = 2;
    private static final double BANDSTAND_OUT = 16;
    private static final int BAR_IN = 3;
    private static final int BAR_FROM = 8;
    private static final int BAR_TO = 14;
    private static final int TAPS_APART = 2;
    private static final int BACK_BAR_SHELVES = 1;
    private static final int[] BUNK_HEADS = {9, 12, 15, 18};
    private static final DyeColor[] BLANKETS = {DyeColor.BLUE, DyeColor.PURPLE, DyeColor.CYAN, DyeColor.LIGHT_BLUE};
    private static final int PASSAGE_LIGHT = 4;
    private static final int LOUNGE_BEARING = 137;
    private static final double LOUNGE_OUT = 20.5;
    private static final int LOUNGE_SEAT_OUT = 2;
    private static final DyeColor[] LOUNGE_SEATS = {DyeColor.ORANGE, DyeColor.BROWN};
    private static final int RACKS_OUT = 5;
    private static final int RACKS_FROM = 14;
    private static final int RACKS_TO = 17;
    private static final int RACK_BAYS = 2;
    private static final PalletRackBlock.Load[] RACK_LOADS = {PalletRackBlock.Load.BOXES, PalletRackBlock.Load.DRUMS, PalletRackBlock.Load.CRATES};
    private static final Crate[] CRATES = {new Crate(-2, -12, 0), new Crate(-1, -12, 1), new Crate(2, -13, 2), new Crate(-2, -14, 3)};
    private static final int SCANNER_X = 3;
    private static final int SCANNER_Z = -10;
    private static final Direction SCANNER_FACING = Direction.WEST;
    private static final int GALLEY_FROM = 8;
    private static final int GALLEY_TO = 14;
    private static final Direction[] LOUNGE_SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final int LIGHT_UP = 3;
    private static final double CORRIDOR_LIGHT_FROM = 4.5;
    private static final int[] CORRIDOR_LIGHT_OFFS = {-14, 0, 14};
    private static final double[] ROOM_LIGHTS_OUT = {11, 17};
    private static final double LIGHT_STEP_OUT = 0.5;
    private static final double LIGHT_FURTHEST_OUT = 2.5;
    private static final double ROOM_END_LIGHT_OUT = 21.6;
    private static final int CLUB_BEARING = 300;
    private static final int QUARTERS_BEARING = 240;
    private static final int ROOM_HALF_TURN = 30;
    private static final int DIMMER_UP = 1;
    private static final int DIMMER_OUT = 2;

    private static final double HULL_MARGIN = 2;
    private static final Map<Integer, List<Offset>> UNDER_HULL = new ConcurrentHashMap<>();
    private static final List<Offset> FEET = footPlates();
    public static final int FOOT_CELLS = 9;

    private final double scale;
    private final int deck;
    private final int front;
    private final int back;
    private final int side;
    private final int top;
    private final double bulkhead;
    private final List<List<BlockPos>> clusters = new ArrayList<>();
    private final List<BlockPos> mains = new ArrayList<>();
    private final List<BlockPos> retros = new ArrayList<>();
    private final BlockPos[] jets = new BlockPos[4];
    private final List<BlockPos> feet = new ArrayList<>();
    private final List<Leg> legs = new ArrayList<>();
    private final List<BlockPos> grille = new ArrayList<>();
    @Nullable
    private BlockPos canopyLow;
    @Nullable
    private BlockPos canopyHigh;
    @Nullable
    private BlockPos head;
    @Nullable
    private BlockPos canopyPane;

    private final SurfaceCut.Surface surface = new SurfaceCut.Surface() {
        @Override
        public double depth(double x, double y, double z) {
            return FreighterShape.depth(x / scale, y / scale, z / scale) * scale;
        }

        @Override
        public double[] outward(double x, double y, double z) {
            return FreighterShape.outward(x / scale, y / scale, z / scale);
        }
    };

    private FreighterLayout(double scale) {
        this.scale = scale;
        this.deck = deckRow(scale);
        this.front = (int) Math.floor(FreighterShape.PRONG_TIP * scale) - 1;
        this.back = (int) Math.ceil(FreighterShape.RADIUS * scale) + 1;
        this.side = (int) Math.ceil(FreighterShape.SIDE_REACH * scale) + 1;
        this.top = (int) Math.ceil(FreighterShape.TOP_DOME_CROWN * scale) + 1;
        this.bulkhead = BULKHEAD * scale;
    }

    public record Offset(int right, int astern, int up) {
    }

    private record Leg(BlockPos top, boolean retracts, List<BlockPos> parts) {
    }

    public static List<Offset> feet() {
        return FEET;
    }

    public static List<Vec3> mainNozzles() {
        double out = FreighterShape.RADIUS * SCALE + NOZZLE_OUT;
        return Arrays.stream(MAIN_BEARINGS).mapToObj(FreighterLayout::way).map(way -> new Vec3(way[0] * out, MAIN_ROWS_UP - 1, way[1] * out)).toList();
    }

    private static List<Offset> footPlates() {
        List<Offset> feet = new ArrayList<>();
        for (double[] leg : FreighterShape.LEGS) {
            int x = (int) Math.round(leg[0] * SCALE);
            int z = (int) Math.round(leg[1] * SCALE);
            for (int i = 0; i < FOOT_CELLS; i++) {
                feet.add(new Offset(x + i % 3 - 1, z + i / 3 - 1, 0));
            }
        }
        return List.copyOf(feet);
    }

    public static List<Offset> underHull(int every) {
        return UNDER_HULL.computeIfAbsent(every, FreighterLayout::columnsUnderHull);
    }

    private static List<Offset> columnsUnderHull(int every) {
        int side = (int) Math.ceil(FreighterShape.SIDE_REACH * SCALE + HULL_MARGIN);
        int front = (int) Math.floor(FreighterShape.PRONG_TIP * SCALE - HULL_MARGIN);
        int back = (int) Math.ceil(FreighterShape.RADIUS * SCALE + HULL_MARGIN);
        List<Offset> columns = new ArrayList<>();
        for (int x = -side; x <= side; x += every) {
            for (int z = front; z <= back; z += every) {
                int underside = underside(x, z);
                if (underside >= 0) {
                    columns.add(new Offset(x, z, underside));
                }
            }
        }
        return List.copyOf(columns);
    }

    private static int underside(int x, int z) {
        int top = (int) Math.ceil(FreighterShape.TOP_DOME_CROWN * SCALE);
        for (int y = 0; y <= top; y++) {
            if (FreighterShape.depth(x / SCALE, (y + 0.5) / SCALE, z / SCALE) * SCALE < HULL_MARGIN) {
                return y;
            }
        }
        return -1;
    }

    static int deckRow(double scale) {
        return (int) Math.round(DECK * scale) - 1;
    }

    public static int headOverFeet() {
        return deckRow(SCALE) + 1;
    }

    public static FreighterLayout create() {
        FreighterLayout layout = new FreighterLayout(SCALE);
        layout.skin();
        layout.deck();
        layout.bulkhead();
        layout.passageWalls();
        layout.core();
        layout.corridor();
        layout.roomWalls();
        FreighterFloors.build(layout, layout.deck, layout.side, layout.front);
        layout.legs();
        layout.engines();
        layout.engineBays();
        layout.engineGrille();
        layout.cockpit();
        layout.robots();
        layout.ramp();
        layout.wireLegs();
        layout.turret();
        FreighterPlating.build(layout);
        FreighterLights.build(layout);
        FreighterExterior.build(layout);
        layout.bandstand();
        layout.clubBar();
        layout.quarters();
        layout.lounge();
        layout.cargoHold();
        FreighterTractorBeam.build(layout, layout.deck);
        layout.galley();
        LoungeTank.build(layout, layout.deck);
        FreighterChillout.build(layout, layout.deck);
        FreighterPaintings.build(layout, layout.deck);
        FreighterGallery.build(layout, layout.deck, layout.scale);
        FreighterSmugglerDen.build(layout, layout.deck, layout.jets[STARBOARD_NOSE_JET]);
        FreighterEngineering.build(layout, layout.deck);
        FreighterEntryHall.build(layout, layout.deck);
        FreighterStickerMap.build(layout, layout.deck);
        FreighterRepairs.build(layout, layout.deck);
        FreighterFurnishings.build(layout, layout.deck);
        FreighterSpookie.build(layout, layout.deck);
        FreighterEngineering.breakerBoard(layout, layout.deck, FreighterLedStrips.build(layout, layout.deck, layout.side, layout.front, layout.scale));
        FreighterZeroGravity.build(layout, layout.deck, layout.side, layout.front);
        FreighterPortholes.build(layout, layout.deck, layout.scale);
        FreighterLookout.build(layout, layout.deck, layout.jets[PORT_NOSE_JET]);
        FreighterBowling.build(layout, layout.deck, layout.jets[STARBOARD_NOSE_JET]);
        layout.lights();
        if (SkylinersConfig.FREIGHTER_LIGHTS.get()) {
            DarkCorners.light(layout, LightTone.WARM, layout::leastLight, at -> !layout.underCanopy(at), at -> !layout.onCanopy(at));
        }
        layout.countAir();
        return layout;
    }

    private void skin() {
        BlockState cover = SkylinersRegistry.FREIGHTER_COVER.get().defaultBlockState();
        for (int y = 0; y <= top; y++) {
            for (int x = -side; x <= side; x++) {
                skinRow(cover, x, y);
            }
        }
        for (int y = 0; y <= top; y++) {
            for (int x = -side; x <= side; x++) {
                glassRow(x, y);
            }
        }
        fillCanopy();
    }

    private void fillCanopy() {
        if (!SkylinersConfig.FREIGHTER_SMOOTH_CANOPY.get()) {
            return;
        }
        BlockState canopy = SkylinersRegistry.DIMMING_GLASS.get().defaultBlockState().setValue(DimmingGlassBlock.LINED, true);
        boolean dimming = SkylinersConfig.FREIGHTER_CANOPY_DIMMER.get();
        int noseFront = (int) Math.floor(FreighterShape.POD_TIP * scale);
        int noseBack = (int) Math.ceil(FreighterShape.NOSE_FROM * scale);
        int across = (int) Math.ceil(FreighterShape.POD_RADIUS * scale) + 1;
        int wide = 2 * across + 1;
        int axisX = (int) Math.round(FreighterShape.TUBE_OUT * scale);
        int axisY = (int) Math.round(FreighterShape.POD_UP * scale);
        for (int cell = 0; cell < wide * wide; cell++) {
            fillNose(axisX + cell % wide - across, axisY + cell / wide - across, noseFront, noseBack, canopy, dimming);
        }
    }

    private void fillNose(int x, int y, int from, int to, BlockState canopy, boolean dimming) {
        for (int z = from; z <= to; z++) {
            if (isOpen(x, y, z) && throughCanopy(x, y, z)) {
                set(x, y, z, canopy);
                noteCanopy(dimming, new BlockPos(x, y, z));
            }
        }
    }

    private boolean underCanopy(BlockPos at) {
        double x = at.getX() / scale;
        double y = (at.getY() + 0.5) / scale;
        double z = at.getZ() / scale;
        return z < FreighterShape.NOSE_FROM && FreighterShape.nearest(x, y, z) == FreighterShape.Part.POD;
    }

    private boolean onCanopy(BlockPos at) {
        return stateAt(at.getX(), at.getY() - 1, at.getZ()).getBlock() instanceof DimmingGlassBlock;
    }

    private boolean throughCanopy(int x, int y, int z) {
        boolean inNose = surface.depth(x, y + 0.5, z) < 0 && z / scale < FreighterShape.NOSE_FROM
            && FreighterShape.nearest(x / scale, (y + 0.5) / scale, z / scale) == FreighterShape.Part.POD;
        if (!inNose) {
            return false;
        }
        for (int corner = 0; corner < CUBE_CORNERS; corner++) {
            double cornerX = x - 0.5 + (corner & 1);
            double cornerY = y + (corner >> 1 & 1);
            double cornerZ = z - 0.5 + (corner >> 2 & 1);
            if (FreighterShape.depth(FreighterShape.Part.POD, cornerX / scale, cornerY / scale, cornerZ / scale) > 0) {
                return true;
            }
        }
        return false;
    }

    private void skinRow(BlockState cover, int x, int y) {
        for (int z = front; z <= back; z++) {
            int shape = SurfaceCut.shape(surface, x - 0.5, y, z - 0.5);
            if (shape != ShellGeometry.NONE) {
                set(x, y, z, ShellBlock.withShape(cover, shape));
            }
        }
    }

    private void glassRow(int x, int y) {
        BlockState glass = SkylinersRegistry.SMOKED_GLASS.get().defaultBlockState();
        boolean dimming = SkylinersConfig.FREIGHTER_CANOPY_DIMMER.get();
        boolean smooth = SkylinersConfig.FREIGHTER_SMOOTH_CANOPY.get();
        BlockState dimmingGlass = SkylinersRegistry.DIMMING_GLASS.get().defaultBlockState().setValue(DimmingGlassBlock.LINED, smooth);
        BlockState canopy = dimming || smooth ? dimmingGlass : glass;
        for (int z = front; z <= back; z++) {
            if (isOpen(x, y, z)) {
                continue;
            }
            if (glazed(x, y + 0.5, z, smooth)) {
                boolean onCanopy = FreighterShape.nearest(x / scale, (y + 0.5) / scale, z / scale) == FreighterShape.Part.POD;
                glaze(x, y, z, onCanopy ? canopy : glass);
                noteCanopy(onCanopy && dimming, new BlockPos(x, y, z));
                canopyPane = onCanopy && canopyPane == null && !isOpen(x, y, z) ? new BlockPos(x, y, z) : canopyPane;
            } else if (FreighterShape.nearest(x / scale, (y + 0.5) / scale, z / scale) == FreighterShape.Part.DOME) {
                domeRib(x, y, z);
            }
        }
    }

    private void domeRib(int x, int y, int z) {
        BlockState cover = stateAt(x, y, z);
        if (cover.is(SkylinersRegistry.FREIGHTER_COVER.get())) {
            set(x, y, z, ShellBlock.withShape(SkylinersRegistry.HULL_PLATE_DARK.get().defaultBlockState(), ShellBlock.shape(cover)));
        }
    }

    private void noteCanopy(boolean dimming, BlockPos at) {
        if (dimming) {
            canopyLow = canopyLow == null ? at : BlockPos.min(canopyLow, at);
            canopyHigh = canopyHigh == null ? at : BlockPos.max(canopyHigh, at);
        }
    }

    private boolean glazed(double x, double y, double z, boolean smooth) {
        double mx = x / scale;
        double my = y / scale;
        double mz = z / scale;
        FreighterShape.Part part = FreighterShape.nearest(mx, my, mz);
        if (part == FreighterShape.Part.DOME) {
            return !onDomeRib(mx, mz);
        }
        return part == FreighterShape.Part.POD && mz < FreighterShape.NOSE_FROM && (smooth || !strut(mx, my, mz));
    }

    private boolean onDomeRib(double x, double z) {
        return Math.min(Math.abs(x), Math.abs(z)) * scale < 0.5;
    }

    private boolean strut(double x, double y, double z) {
        double ring = (FreighterShape.NOSE_FROM + FreighterShape.POD_TIP) / 2;
        if (Math.abs(z - ring) * scale < 0.5) {
            return true;
        }
        double round = Math.atan2(y - FreighterShape.POD_UP, x - FreighterShape.TUBE_OUT);
        double spoke = 2 * Math.PI / CANOPY_SPOKES;
        double off = Math.abs(round - spoke * Math.round(round / spoke));
        return off * Math.hypot(x - FreighterShape.TUBE_OUT, y - FreighterShape.POD_UP) * scale < 0.5;
    }

    private void deck() {
        BlockState floor = SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState();
        for (int x = -side; x <= side; x++) {
            for (int z = front; z <= back; z++) {
                if (isOpen(x, deck, z) && surface.depth(x, deck + 0.5, z) < 0) {
                    set(x, deck, z, floor);
                }
            }
        }
    }

    private void bulkhead() {
        for (int x = -side; x <= side; x++) {
            for (int z = front; z <= back; z++) {
                int column = x;
                int row = z;
                if (onCircle(x, z, bulkhead)) {
                    wallUp(x, z, y -> inPassage(column, y, row));
                }
            }
        }
    }

    private void passageWalls() {
        for (int y = deck + 1; y <= top; y++) {
            for (int x = -side; x <= side; x++) {
                passageWallRow(x, y);
            }
        }
    }

    private void passageWallRow(int x, int y) {
        BlockState wall = SkylinersRegistry.PADDED_BULKHEAD.get().defaultBlockState();
        for (int z = front; z <= back; z++) {
            boolean inVoid = Math.hypot(x, z) > bulkhead && isOpen(x, y, z) && surface.depth(x, y + 0.5, z) < 0;
            if (inVoid && !inPassage(x, y, z) && nearPassage(x, y, z)) {
                set(x, y, z, wall);
            }
        }
    }

    private boolean inPassage(int x, int y, int z) {
        return passageDepth(x, y, z) < 0;
    }

    private boolean nearPassage(int x, int y, int z) {
        return passageDepth(x, y, z) < PASSAGE_WALL;
    }

    private double passageDepth(int x, int y, int z) {
        double least = Double.MAX_VALUE;
        for (FreighterShape.Part part : PASSAGES) {
            least = Math.min(least, FreighterShape.depth(part, x / scale, (y + 0.5) / scale, z / scale) * scale);
        }
        return least;
    }

    private void core() {
        for (int x = -CORE; x <= CORE; x++) {
            for (int z = -CORE; z <= CORE; z++) {
                if (Math.abs(x) == CORE || Math.abs(z) == CORE) {
                    wallUp(x, z, z == -CORE && x == 0 ? this::doorway : y -> false);
                }
            }
        }
    }

    private void corridor() {
        for (int x = -side; x <= side; x++) {
            for (int z = front; z <= back; z++) {
                if (onCircle(x, z, CORRIDOR)) {
                    wallUp(x, z, inDoorway(x, z) ? this::doorway : y -> false);
                }
            }
        }
    }

    private static boolean inDoorway(int x, int z) {
        for (int bearing : DOORWAYS) {
            double[] way = way(bearing);
            double along = x * way[0] + z * way[1];
            double across = Math.abs(-x * way[1] + z * way[0]);
            if (along > 0 && across < DOOR_HALF) {
                return true;
            }
        }
        return false;
    }

    private void roomWalls() {
        for (int bearing : ROOM_WALLS) {
            for (int x = -side; x <= side; x++) {
                roomWallRow(bearing, x);
            }
        }
    }

    private void roomWallRow(int bearing, int x) {
        double[] way = way(bearing);
        double cover = (Math.abs(way[0]) + Math.abs(way[1])) / 2;
        for (int z = front; z <= back; z++) {
            double along = x * way[0] + z * way[1];
            double across = Math.abs(-x * way[1] + z * way[0]);
            if (across <= cover && along > CORRIDOR && along < bulkhead) {
                wallUp(x, z, y -> false);
            }
        }
    }

    private void wallUp(int x, int z, IntPredicate leftOpen) {
        BlockState wall = SkylinersRegistry.PADDED_BULKHEAD.get().defaultBlockState();
        for (int y = deck + 1; y <= top && surface.depth(x, y + 0.5, z) < 0; y++) {
            if (isOpen(x, y, z) && !leftOpen.test(y)) {
                set(x, y, z, wall);
            }
        }
    }

    private boolean doorway(int y) {
        return y <= deck + DOOR_ROWS;
    }

    private void legs() {
        BlockState strut = SkylinersRegistry.LANDING_GEAR.get().defaultBlockState();
        BlockState foot = SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState();
        boolean retracting = SkylinersConfig.FREIGHTER_RETRACTING_LEGS.get();
        for (double[] leg : FreighterShape.LEGS) {
            int x = (int) Math.round(leg[0] * scale);
            int z = (int) Math.round(leg[1] * scale);
            List<BlockPos> parts = new ArrayList<>();
            int y = 1;
            for (; isOpen(x, y, z) && surface.depth(x, y + 0.5, z) > 0; y++) {
                set(x, y, z, strut);
                parts.add(new BlockPos(x, y, z));
            }
            for (int i = 0; i < FOOT_CELLS; i++) {
                BlockPos plate = new BlockPos(x + i % 3 - 1, 0, z + i / 3 - 1);
                set(plate.getX(), 0, plate.getZ(), foot);
                parts.add(plate);
            }
            feet.add(new BlockPos(x, 0, z));
            legs.add(legTop(new BlockPos(x, y, z), retracting, parts));
        }
    }

    private Leg legTop(BlockPos over, boolean retracting, List<BlockPos> parts) {
        boolean intoSkin = isOpen(over.getX(), over.getY(), over.getZ()) || skin(stateAt(over.getX(), over.getY(), over.getZ()));
        BlockPos top = intoSkin ? over : over.below();
        if (top.getY() < 1) {
            return new Leg(top, false, parts);
        }
        parts.remove(top);
        BlockState mount = retracting ? SkylinersRegistry.LEG_BAY.get().defaultBlockState() : SkylinersRegistry.LANDING_GEAR.get().defaultBlockState();
        set(top.getX(), top.getY(), top.getZ(), mount);
        return new Leg(top, retracting, parts);
    }

    private void wireLegs() {
        for (Leg leg : legs) {
            if (!leg.retracts()) {
                continue;
            }
            BlockPos top = leg.top();
            List<BlockPos> parts = List.copyOf(leg.parts());
            fit(top, (blockEntity, rotation) -> {
                if (blockEntity instanceof LegBayBlockEntity bay) {
                    bay.configure(offsets(top, parts, rotation));
                }
            });
        }
    }

    private List<BlockPos> legBays() {
        return legs.stream().filter(Leg::retracts).map(Leg::top).toList();
    }

    private void engines() {
        Optional<BlockState> engine = AirframePalette.balloon().engine();
        if (engine.isEmpty()) {
            return;
        }
        int out = (int) Math.round(LIFT_OUT * scale);
        for (int[] sides : FreighterPilot.CLUSTER_SIDES) {
            List<BlockPos> relays = new ArrayList<>();
            for (int[] at : PLUS) {
                BlockPos relay = liftThruster(engine.get(), sides[1] * out + at[0], -sides[0] * out + at[1]);
                if (relay != null) {
                    relays.add(relay);
                }
            }
            clusters.add(relays);
        }
        for (int bearing : MAIN_BEARINGS) {
            BlockPos relay = mainThruster(engine.get(), bearing);
            if (relay != null) {
                mains.add(relay);
            }
        }
        for (int side : new int[]{-1, 1}) {
            BlockPos relay = retro(engine.get(), (int) Math.round(side * RETRO_OUT * scale));
            if (relay != null) {
                retros.add(relay);
            }
        }
        int noseX = (int) Math.round(NOSE_JET_OUT * scale);
        int noseZ = (int) Math.round(-NOSE_JET_AHEAD * scale);
        int tailX = (int) Math.round(TAIL_JET_OUT * scale);
        int tailZ = (int) Math.round(TAIL_JET_ASTERN * scale);
        jets[0] = jet(engine.get(), -noseX, noseZ, JET_PUSHES[0]);
        jets[1] = jet(engine.get(), noseX, noseZ, JET_PUSHES[1]);
        jets[2] = jet(engine.get(), -tailX, tailZ, JET_PUSHES[2]);
        jets[3] = jet(engine.get(), tailX, tailZ, JET_PUSHES[3]);
    }

    private void engineBays() {
        FreighterEngineBays bays = new FreighterEngineBays(this, deck);
        retros.forEach(bays::bulkhead);
        for (int jet = 0; jet < NOSE_JETS; jet++) {
            bays.housing(jets[jet], JET_PUSHES[jet]);
        }
    }

    @Nullable
    private BlockPos liftThruster(BlockState engine, int x, int z) {
        for (int y = 0; y + 1 < deck; y++) {
            boolean over = isOpen(x, y + 1, z) || skin(stateAt(x, y + 1, z));
            if (!isOpen(x, y, z) && skin(stateAt(x, y, z)) && over) {
                return thruster(engine, x, y, z, Direction.UP, EngineFlames.PROPULSION_PLUME, FreighterPilot.LIFT_SETTING);
            }
        }
        return null;
    }

    private void engineGrille() {
        if (!SkylinersConfig.FREIGHTER_ENGINE_GRILLE.get()) {
            return;
        }
        BlockState dark = SkylinersRegistry.ENGINE_GRILLE.get().defaultBlockState();
        for (double bearing = 180 - GRILLE_REACH; bearing <= 180 + GRILLE_REACH; bearing += GRILLE_STEP) {
            for (int row = GRILLE_LOWEST_ROW; row <= GRILLE_HIGHEST_ROW; row++) {
                BlockPos cell = outermostSkin(bearing, deck + row);
                if (cell != null && !grille.contains(cell)) {
                    set(cell.getX(), cell.getY(), cell.getZ(), dark);
                    grille.add(cell);
                }
            }
        }
    }

    @Nullable
    private BlockPos outermostSkin(double bearing, int y) {
        double[] way = way(bearing);
        for (int k = back + 1; k > bulkhead; k--) {
            int x = (int) Math.round(way[0] * k);
            int z = (int) Math.round(way[1] * k);
            if (!isOpen(x, y, z)) {
                return skin(stateAt(x, y, z)) ? new BlockPos(x, y, z) : null;
            }
        }
        return null;
    }

    @Nullable
    private BlockPos mainThruster(BlockState engine, int bearing) {
        double[] way = way(bearing);
        int y = deck + MAIN_ROWS_UP;
        for (int k = back + 1; k > bulkhead; k--) {
            int x = (int) Math.round(way[0] * k);
            int z = (int) Math.round(way[1] * k);
            if (!isOpen(x, y, z) && skin(stateAt(x, y, z)) && isOpen(x, y, z - 1)) {
                return thruster(engine, x, y, z, Direction.NORTH, EngineFlames.PROPULSION_PLUME, FreighterPilot.MAIN_SETTING);
            }
        }
        return null;
    }

    @Nullable
    private BlockPos retro(BlockState engine, int x) {
        int y = deck + 1;
        for (int z = front; z < 0; z++) {
            if (!isOpen(x, y, z) && skin(stateAt(x, y, z)) && isOpen(x, y, z + 1)) {
                return thruster(engine, x, y, z, Direction.SOUTH, EngineFlames.NONE, FreighterPilot.RETRO_SETTING);
            }
        }
        return null;
    }

    @Nullable
    private BlockPos jet(BlockState engine, int x, int z, Direction pushes) {
        int y = deck + 1;
        if (!isOpen(x, y, z) || surface.depth(x, y + 0.5, z) >= 0) {
            return null;
        }
        BlockPos at = walkedThrough(x, y, z) ? intoWall(new BlockPos(x, y, z), pushes.getOpposite()) : new BlockPos(x, y, z);
        BlockPos relay = at == null ? null : at.relative(pushes);
        if (relay == null || !isOpen(relay.getX(), y, relay.getZ())) {
            return null;
        }
        return thruster(engine, at.getX(), y, at.getZ(), pushes, EngineFlames.NONE, FreighterPilot.JET_SETTING);
    }

    private boolean walkedThrough(int x, int y, int z) {
        return Math.hypot(x, z) > bulkhead && inPassage(x, y, z);
    }

    @Nullable
    private BlockPos intoWall(BlockPos from, Direction way) {
        BlockPos at = from;
        for (int step = 0; step <= 2 * side && isOpen(at.getX(), at.getY(), at.getZ()); step++) {
            at = at.relative(way);
        }
        return skin(stateAt(at.getX(), at.getY(), at.getZ())) ? at : null;
    }

    private void cockpit() {
        int x = (int) Math.round(FreighterShape.TUBE_OUT * scale);
        int y = deck + 1;
        int z = (int) Math.round(FreighterShape.NOSE_FROM * scale) + SEATS_BEHIND;
        BlockPos at = new BlockPos(x, y, z);
        head = at;
        set(x, y, z, SkylinersRegistry.AUTOPILOT.get().defaultBlockState().setValue(AutopilotBlock.FACING, Direction.NORTH));
        fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof AutopilotBlockEntity autopilot) {
                wire(autopilot, at, rotation);
            }
        });
        seat(x - PILOTS_OUT, y, z, PilotSeatBlock.Stick.LEFT);
        seat(x + PILOTS_OUT, y, z, PilotSeatBlock.Stick.RIGHT);
        seat(x - PILOTS_OUT, y, z + JUMP_BEHIND, PilotSeatBlock.Stick.NONE);
        seat(x + PILOTS_OUT, y, z + JUMP_BEHIND, PilotSeatBlock.Stick.NONE);
        autopilotScreen(new BlockPos(x + SCREEN_OUT, y + SCREEN_UP, z + SCREEN_BEHIND - AutopilotScreenBlock.COLUMNS / 2), Direction.WEST);
        selfDestruct(new BlockPos(x + PILOTS_OUT, y + 1, z + JUMP_BEHIND + 1), at);
        canopyDimmer(new BlockPos(x - PILOTS_OUT - 1, y + DIMMER_UP, z));
        canopyLining();
        FreighterConsole.build(this, at);
    }

    private void canopyLining() {
        if (!SkylinersConfig.FREIGHTER_SMOOTH_CANOPY.get()) {
            return;
        }
        int x = (int) Math.round(FreighterShape.TUBE_OUT * scale);
        int y = (int) Math.floor(FreighterShape.POD_UP * scale);
        int tip = (int) Math.round(FreighterShape.POD_TIP * scale);
        int z = tip + 1;
        while (z <= tip + LINING_SEARCH && !isOpen(x, y, z)) {
            z++;
        }
        if (!isOpen(x, y, z)) {
            return;
        }
        BlockPos at = new BlockPos(x, y, z);
        set(x, y, z, SkylinersRegistry.CANOPY_LINING.get().defaultBlockState().setValue(CanopyLiningBlock.FACING, Direction.NORTH));
        CanopyLiningBlockEntity.Cone cone = liningCone(at);
        BlockPos pane = canopyPane == null ? null : canopyPane.subtract(at);
        fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof CanopyLiningBlockEntity lining) {
                lining.shape(cone, pane, rotation);
            }
        });
    }

    private CanopyLiningBlockEntity.Cone liningCone(BlockPos at) {
        double length = (FreighterShape.NOSE_FROM - FreighterShape.POD_TIP) * scale - LINING_IN;
        double baseZ = FreighterShape.NOSE_FROM * scale;
        Vec3 base = new Vec3(FreighterShape.TUBE_OUT * scale - at.getX(), FreighterShape.POD_UP * scale - at.getY() - 0.5, baseZ - at.getZ());
        return new CanopyLiningBlockEntity.Cone(base, length, FreighterShape.POD_RADIUS * scale - LINING_IN,
            FreighterShape.TIP_RADIUS * scale - LINING_IN, CanopyLiningBlockEntity.NO_RING, CANOPY_RIBS, LINING_IN, true);
    }

    private void seat(int x, int y, int z, PilotSeatBlock.Stick stick) {
        if (!isOpen(x, y, z) || !isOpen(x, y + 1, z)) {
            return;
        }
        BlockState seat = SkylinersRegistry.PILOT_SEAT.get().defaultBlockState().setValue(PilotSeatBlock.FACING, Direction.NORTH)
            .setValue(PilotSeatBlock.STICK, stick);
        set(x, y, z, seat);
        set(x, y + 1, z, seat.setValue(PilotSeatBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void canopyDimmer(BlockPos beside) {
        BlockPos at = beside;
        for (int out = 0; out < DIMMER_OUT && isOpen(at.getX() - 1, at.getY(), at.getZ())
            && surface.depth(at.getX() - 1, at.getY() + 0.5, at.getZ()) < 0; out++) {
            at = at.west();
        }
        if (canopyLow == null || canopyHigh == null || !isOpen(at.getX(), at.getY(), at.getZ())) {
            return;
        }
        BlockState facingIn = SkylinersRegistry.WINDOW_DIMMER.get().defaultBlockState().setValue(WindowDimmerBlock.FACING, Direction.EAST);
        set(at.getX(), at.getY(), at.getZ(), facingIn);
        BlockPos from = canopyLow.subtract(at);
        BlockPos to = canopyHigh.subtract(at);
        fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof WindowDimmerBlockEntity dimmer) {
                dimmer.story(from.rotate(rotation), to.rotate(rotation), 0);
            }
        });
    }

    private void robots() {
        if (!SkylinersConfig.FREIGHTER_ROBOTS.get()) {
            return;
        }
        BlockState robot = SkylinersRegistry.DECK_ROBOT.get().defaultBlockState();
        for (int bearing : ROBOT_BEARINGS) {
            double[] way = way(bearing);
            int x = (int) Math.round(way[0] * ROBOT_OUT);
            int z = (int) Math.round(way[1] * ROBOT_OUT);
            if (isOpen(x, deck + 1, z) && !isOpen(x, deck, z)) {
                set(x, deck + 1, z, robot.setValue(DeckRobotBlock.FACING, Direction.getNearest(-way[0], 0, -way[1])));
            }
        }
    }

    private void ramp() {
        int rise = deck + 1;
        int reach = (int) Math.ceil(Math.hypot(2 * rise, rise));
        int left = RAMP_MIDDLE - RAMP_WIDTH / 2;
        if (!SkylinersConfig.FREIGHTER_RAMP.get() || !wellHolds(left, reach)) {
            return;
        }
        openWellHead(left);
        railAlongWell(left - 1, reach);
        lineWell(left - 1, reach);
        lineWell(left + RAMP_WIDTH, reach);
        BlockPos panel = new BlockPos(RAMP_HEAD + RAMP_PANEL_OUT, deck + RAMP_PANEL_UP, left + RAMP_WIDTH - 1);
        BlockState panelState = SkylinersRegistry.RAMP_PANEL.get().defaultBlockState().setValue(RampPanelBlock.FACING, Direction.NORTH);
        set(panel.getX(), panel.getY(), panel.getZ(), panelState);
        rampButton();
        List<AirstairControllerBlockEntity.Step> hatch = new ArrayList<>();
        for (int cell = 0; cell < reach * RAMP_WIDTH; cell++) {
            hatchColumn(hatch, RAMP_HEAD + cell / RAMP_WIDTH, left + cell % RAMP_WIDTH, panel);
            keepOffHatch(RAMP_HEAD + cell / RAMP_WIDTH, left + cell % RAMP_WIDTH);
        }
        BlockPos head = new BlockPos(RAMP_HEAD, deck, RAMP_MIDDLE).subtract(panel);
        fit(panel, (blockEntity, rotation) -> {
            if (blockEntity instanceof RampPanelBlockEntity keeper) {
                keeper.rigRamp(new BoardingRamp.Frame(head.rotate(rotation), rotation.rotate(Direction.EAST), RAMP_WIDTH, rise),
                    hatch.stream().map(part -> turned(part, rotation)).toList());
            }
        });
    }

    private void keepOffHatch(int x, int z) {
        if (isOpen(x, deck + 1, z) && !isOpen(x, deck, z) && inside(x, deck + 1, z)) {
            keepClear(x, deck + 1, z);
        }
    }

    private static AirstairControllerBlockEntity.Step turned(AirstairControllerBlockEntity.Step part, Rotation rotation) {
        return new AirstairControllerBlockEntity.Step(part.offset().rotate(rotation), part.state().rotate(rotation));
    }

    private void turret() {
        int under = deck + 1;
        while (isOpen(0, under + 1, 0)) {
            under++;
        }
        int seat = under - 1;
        if (!SkylinersConfig.FREIGHTER_TURRETS.get() || seat <= deck + 2) {
            return;
        }
        BlockState ladder = SkylinersRegistry.CREW_LADDER.get().defaultBlockState()
            .setValue(RungLadderBlock.FACING, Direction.NORTH);
        for (int y = deck + 1; y <= seat; y++) {
            set(TURRET_LADDER_X, y, CORE - 1, ladder.setValue(RungLadderBlock.TOP, y == seat));
        }
        turretFloor(seat - 1);
        openDomeRow(under);
        seat(0, seat, 0, PilotSeatBlock.Stick.NONE);
        set(0, seat, -1, SkylinersRegistry.CONSOLE_SCANNER.get().defaultBlockState().setValue(ConsoleBlock.FACING, Direction.SOUTH)
            .setValue(ConsoleBlock.MOUNT, Mount.FLOOR));
        BlockState lamp = SkylinersRegistry.FLOOR_LIGHT.get().defaultBlockState();
        set(-1, seat, -1, lamp);
        set(1, seat, -1, lamp);
        keepClear(TURRET_LADDER_X, seat, 0);
        int crown = under + 1;
        while (!isOpen(0, crown, 0) && crown < top) {
            crown++;
        }
        set(0, crown, 0, SkylinersRegistry.LASER_CANNON.get().defaultBlockState());
        FreighterExterior.pad(this, new BlockPos(0, crown, 0), Direction.DOWN);
    }

    private void turretFloor(int y) {
        BlockState floor = SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState();
        for (int cell = 0; cell < CORE_INSIDE * CORE_INSIDE; cell++) {
            int x = cell % CORE_INSIDE - (CORE - 1);
            int z = cell / CORE_INSIDE - (CORE - 1);
            if (x != TURRET_LADDER_X || z != CORE - 1) {
                set(x, y, z, floor);
            }
        }
    }

    private void bandstand() {
        double[] way = way(CLUB_BEARING);
        int x = (int) Math.round(way[0] * BANDSTAND_OUT);
        int z = (int) Math.round(way[1] * BANDSTAND_OUT);
        Direction facing = Direction.getNearest(-way[0], 0, -way[1]);
        Direction across = facing.getClockWise();
        boolean room = isOpen(x + across.getStepX(), deck + 1, z + across.getStepZ())
            && isOpen(x - across.getStepX(), deck + 1, z - across.getStepZ());
        if (SkylinersConfig.FREIGHTER_BANDSTAND.get() && room && isOpen(x, deck + 1, z) && !isOpen(x, deck, z)) {
            set(x, deck + 1, z, SkylinersRegistry.BANDSTAND.get().defaultBlockState().setValue(BandstandBlock.FACING, facing));
        }
    }

    private void clubBar() {
        if (!SkylinersConfig.FREIGHTER_CLUB_BAR.get()) {
            return;
        }
        int counterZ = -BAR_IN;
        int middle = -(BAR_FROM + BAR_TO) / 2;
        BlockState counter = SkylinersRegistry.BAR_COUNTER.get().defaultBlockState().setValue(BarCounterBlock.FACING, Direction.NORTH);
        for (int x = -BAR_FROM; x >= -BAR_TO; x--) {
            boolean placed = onFloor(x, counterZ, counter);
            if (placed && (x - middle) % 2 == 0) {
                onFloor(x, counterZ - 1, SkylinersRegistry.BAR_STOOL.get().defaultBlockState());
            }
        }
        BlockState tap = SkylinersRegistry.DRINK_TAP.get().defaultBlockState().setValue(DrinkTapBlock.FACING, Direction.NORTH);
        for (int side = -1; side <= 1; side += 2) {
            int x = middle + side * TAPS_APART;
            if (stateAt(x, deck + 1, counterZ).is(SkylinersRegistry.BAR_COUNTER.get()) && isOpen(x, deck + 2, counterZ)) {
                set(x, deck + 2, counterZ, tap);
            }
        }
        BlockState lower = RobotBartenderBlock.lower(SkylinersRegistry.ROBOT_BARTENDER.get(), Direction.NORTH);
        if (isOpen(middle, deck + 2, counterZ + 1) && onFloor(middle, counterZ + 1, lower)) {
            set(middle, deck + 2, counterZ + 1, RobotBartenderBlock.upper(lower));
        }
        backBar(middle, counterZ + 1);
    }

    private void backBar(int middle, int z) {
        BlockState shelf = SkylinersRegistry.BACK_BAR.get().defaultBlockState().setValue(DisplayShelfBlock.FACING, Direction.NORTH);
        for (int x = -BAR_FROM; x >= -BAR_TO; x--) {
            boolean placed = x != middle && onFloor(x, z, shelf.setValue(DisplayShelfBlock.TIER, DisplayShelfBlock.Tier.CABINET));
            if (placed) {
                shelves(x, z, shelf.setValue(DisplayShelfBlock.TIER, DisplayShelfBlock.Tier.SHELVES));
            }
        }
    }

    private void shelves(int x, int z, BlockState shelves) {
        for (int tier = 1; tier <= BACK_BAR_SHELVES && isOpen(x, deck + 1 + tier, z); tier++) {
            set(x, deck + 1 + tier, z, shelves);
        }
    }

    private boolean onFloor(int x, int z, BlockState state) {
        if (!floorFree(x, z)) {
            return false;
        }
        set(x, deck + 1, z, state);
        return true;
    }

    private boolean floorFree(int x, int z) {
        return isOpen(x, deck + 1, z) && !isOpen(x, deck, z);
    }

    private void quarters() {
        if (!SkylinersConfig.FREIGHTER_ROOMS.get()) {
            return;
        }
        Direction facing = Direction.SOUTH;
        int z = 1;
        Direction foot = BunkBlock.footward(facing);
        for (int bunk = 0; bunk < BUNK_HEADS.length; bunk++) {
            int x = -BUNK_HEADS[bunk];
            int footX = x + foot.getStepX();
            if (!floorFree(x, z) || !floorFree(footX, z)) {
                continue;
            }
            BlockState head = SkylinersRegistry.BUNK.get().defaultBlockState().setValue(BunkBlock.FACING, facing)
                .setValue(BunkBlock.COLOR, BLANKETS[bunk % BLANKETS.length]).setValue(BunkBlock.LIT, true)
                .setValue(BunkBlock.TIER, BunkBlock.Tier.SINGLE);
            set(x, deck + 1, z, head);
            set(footX, deck + 1, z, head.setValue(BunkBlock.PART, BedPart.FOOT));
        }
    }

    private void lounge() {
        if (!SkylinersConfig.FREIGHTER_ROOMS.get()) {
            return;
        }
        double[] way = way(LOUNGE_BEARING);
        int x = (int) Math.round(way[0] * LOUNGE_OUT);
        int z = (int) Math.round(way[1] * LOUNGE_OUT);
        if (!onFloor(x, z, SkylinersRegistry.LOUNGE_TABLE.get().defaultBlockState())) {
            return;
        }
        for (int seat = 0; seat < LOUNGE_SIDES.length; seat++) {
            Direction side = LOUNGE_SIDES[seat];
            loungeSeat(x + side.getStepX() * LOUNGE_SEAT_OUT, z + side.getStepZ() * LOUNGE_SEAT_OUT, side.getOpposite(),
                LOUNGE_SEATS[seat % LOUNGE_SEATS.length]);
        }
    }

    private void loungeSeat(int x, int z, Direction facing, DyeColor colour) {
        if (!floorFree(x, z) || !isOpen(x, deck + 2, z)) {
            return;
        }
        BlockState seat = CabinSeatBlock.seat(SkylinersRegistry.BUSINESS_SEAT.get(), colour, facing);
        set(x, deck + 1, z, seat);
        set(x, deck + 2, z, seat.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    private void galley() {
        if (!SkylinersConfig.FREIGHTER_ROOMS.get()) {
            return;
        }
        Direction facing = Direction.SOUTH;
        int z = 1;
        int oven = (GALLEY_FROM + GALLEY_TO) / 2;
        for (int x = GALLEY_FROM; x <= GALLEY_TO; x++) {
            GalleyUnit unit = x == GALLEY_FROM ? GalleyUnit.COFFEE : x == oven ? GalleyUnit.OVEN : x == GALLEY_TO ? GalleyUnit.FRIDGE
                : GalleyUnit.COUNTER;
            galleyUnit(x, z, facing, unit);
        }
    }

    private enum GalleyUnit { COFFEE, OVEN, FRIDGE, COUNTER }

    private void galleyUnit(int x, int z, Direction facing, GalleyUnit unit) {
        if (unit == GalleyUnit.FRIDGE) {
            if (onFloor(x, z, SkylinersRegistry.GALLEY_FRIDGE.get().defaultBlockState().setValue(GalleyFridgeBlock.FACING, facing))) {
                fit(new BlockPos(x, deck + 1, z), FreighterLayout::stockFridge);
            }
            return;
        }
        boolean placed = onFloor(x, z, unit == GalleyUnit.OVEN ? oven(facing) : counter(x, facing));
        if (placed && unit == GalleyUnit.COFFEE && isOpen(x, deck + 2, z)) {
            set(x, deck + 2, z, SkylinersRegistry.COFFEE_MACHINE.get().defaultBlockState().setValue(CoffeeMachineBlock.FACING, facing));
        }
    }

    private static BlockState oven(Direction facing) {
        return SkylinersRegistry.GALLEY_OVEN.get().defaultBlockState().setValue(GalleyOvenBlock.FACING, facing);
    }

    private static BlockState counter(int x, Direction facing) {
        boolean stowage = (x - GALLEY_FROM) % 2 == 1;
        return (stowage ? SkylinersRegistry.GALLEY_STOWAGE : SkylinersRegistry.GALLEY_WORKTOP).get().defaultBlockState()
            .setValue(GalleyUnitBlock.FACING, facing);
    }

    private static void stockFridge(BlockEntity blockEntity, Rotation rotation) {
        if (blockEntity instanceof GalleyFridgeBlockEntity fridge) {
            fridge.stock();
        }
    }

    private void cargoHold() {
        if (!SkylinersConfig.FREIGHTER_ROOMS.get()) {
            return;
        }
        int load = 0;
        for (int z = -RACKS_FROM; z >= -RACKS_TO; z--) {
            load = rack(-RACKS_OUT, z, Direction.EAST, load);
            load = rack(RACKS_OUT, z, Direction.WEST, load);
        }
        for (Crate crate : CRATES) {
            onFloor(crate.x(), crate.z(), SkylinersRegistry.CARGO_CRATE.get().defaultBlockState()
                .setValue(CargoCrateBlock.FACING, Direction.from2DDataValue(crate.turn())));
        }
        scanner();
    }

    private void scanner() {
        BlockState scanner = SkylinersRegistry.PARCEL_SCANNER.get().defaultBlockState().setValue(ParcelScannerBlock.FACING, SCANNER_FACING);
        if (isOpen(SCANNER_X, deck + 2, SCANNER_Z) && onFloor(SCANNER_X, SCANNER_Z, scanner)) {
            set(SCANNER_X, deck + 2, SCANNER_Z,
                SkylinersRegistry.CARGO_CRATE.get().defaultBlockState().setValue(CargoCrateBlock.FACING, SCANNER_FACING));
        }
    }

    private record Crate(int x, int z, int turn) {
    }

    private int rack(int x, int z, Direction facing, int load) {
        int next = load;
        for (int bay = 0; bay < RACK_BAYS && bayFree(x, z, bay); bay++) {
            set(x, deck + 1 + bay, z, PalletRackBlock.loaded(SkylinersRegistry.PALLET_RACK.get(), RACK_LOADS[next++ % RACK_LOADS.length], facing));
        }
        return next;
    }

    private boolean bayFree(int x, int z, int bay) {
        return bay == 0 ? floorFree(x, z) : isOpen(x, deck + 1 + bay, z);
    }

    private void lights() {
        if (!SkylinersConfig.FREIGHTER_LIGHTS.get()) {
            return;
        }
        for (int wall : ROOM_WALLS) {
            corridorLights(wall);
            for (double out : ROOM_LIGHTS_OUT) {
                wallLight(wall, out, -1, toneAt(wall - ROOM_HALF_TURN));
                wallLight(wall, out, 1, toneAt(wall + ROOM_HALF_TURN));
            }
        }
        for (int room : DOORWAYS) {
            wallLight(room, ROOM_END_LIGHT_OUT, 0, toneAt(room));
        }
    }

    private int leastLight(BlockPos at) {
        boolean roomy = at.getY() > deck && Math.hypot(at.getX(), at.getZ()) < bulkhead;
        return roomy ? DarkCorners.UNLIT : PASSAGE_LIGHT;
    }

    private void corridorLights(int wall) {
        for (int off : CORRIDOR_LIGHT_OFFS) {
            boolean lit = false;
            for (double out = CORRIDOR_LIGHT_FROM; out <= CORRIDOR && !lit; out += LIGHT_STEP_OUT) {
                lit = wallLight(wall + off, out, 0, LightTone.WARM);
            }
        }
    }

    private static LightTone toneAt(double bearing) {
        int room = (int) Math.round(Math.floorMod(Math.round(bearing), 360) / (2.0 * ROOM_HALF_TURN)) * 2 * ROOM_HALF_TURN % 360;
        return room == CLUB_BEARING ? LightTone.PINK : room == QUARTERS_BEARING ? LightTone.COOL : LightTone.WARM;
    }

    private boolean wallLight(double bearing, double out, int side, LightTone tone) {
        double[] way = way(bearing);
        double[] across = {-way[1], way[0]};
        double furthest = side == 0 ? 0 : LIGHT_FURTHEST_OUT;
        for (double step = 0; step <= furthest; step += LIGHT_STEP_OUT) {
            int x = (int) Math.round(way[0] * out + across[0] * side * step);
            int z = (int) Math.round(way[1] * out + across[1] * side * step);
            if (wallLightAt(x, deck + LIGHT_UP, z, tone)) {
                return true;
            }
        }
        return false;
    }

    private boolean wallLightAt(int x, int y, int z, LightTone tone) {
        if (!isOpen(x, y, z) || !isOpen(x, y + 1, z)) {
            return false;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (stateAt(x + side.getStepX(), y, z + side.getStepZ()).is(SkylinersRegistry.PADDED_BULKHEAD.get())) {
                set(x, y, z, SkylinersRegistry.WALL_LIGHT.get().shining(side.getOpposite(), tone));
                return true;
            }
        }
        return false;
    }

    private void openDomeRow(int y) {
        int across = 2 * CORE + 1;
        for (int cell = 0; cell < across * across; cell++) {
            BlockPos at = new BlockPos(cell % across - CORE, y, cell / across - CORE);
            if (stateAt(at.getX(), y, at.getZ()).is(SkylinersRegistry.PADDED_BULKHEAD.get())) {
                cells.remove(at);
            }
        }
    }

    private void rampButton() {
        double[] leg = FreighterShape.LEGS[RAMP_BUTTON_LEG];
        int x = (int) Math.round(leg[0] * scale);
        int z = (int) Math.round(leg[1] * scale) - 1;
        if (isOpen(x, RAMP_BUTTON_UP, z) && stateAt(x, RAMP_BUTTON_UP, z + 1).is(SkylinersRegistry.LANDING_GEAR.get())) {
            set(x, RAMP_BUTTON_UP, z, SkylinersRegistry.RAMP_BUTTON.get().defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH));
            legs.get(RAMP_BUTTON_LEG).parts().add(new BlockPos(x, RAMP_BUTTON_UP, z));
        }
    }

    private boolean wellHolds(int left, int reach) {
        for (int cell = 0; cell < reach * RAMP_WIDTH; cell++) {
            if (!columnHatchable(RAMP_HEAD + cell / RAMP_WIDTH, left + cell % RAMP_WIDTH)) {
                return false;
            }
        }
        return true;
    }

    private boolean columnHatchable(int x, int z) {
        for (int y = 0; y <= deck; y++) {
            BlockState there = stateAt(x, y, z);
            if (!there.isAir() && !hatchable(there)) {
                return false;
            }
        }
        return true;
    }

    private static boolean hatchable(BlockState state) {
        return skin(state) || state.is(SkylinersRegistry.CABIN_FLOOR.get()) || FreighterFloors.isRoomFloor(state)
            || state.is(SkylinersRegistry.PADDED_BULKHEAD.get());
    }

    private void hatchColumn(List<AirstairControllerBlockEntity.Step> hatch, int x, int z, BlockPos panel) {
        for (int y = 0; y <= deck; y++) {
            BlockState there = stateAt(x, y, z);
            if (!there.isAir()) {
                hatch.add(new AirstairControllerBlockEntity.Step(new BlockPos(x, y, z).subtract(panel), there));
            }
        }
    }

    private void openWellHead(int left) {
        for (int cell = 0; cell < RAMP_HEAD * RAMP_WIDTH; cell++) {
            int x = cell / RAMP_WIDTH;
            int z = left + cell % RAMP_WIDTH;
            for (int y = deck + 1; y <= deck + DOOR_ROWS && onCircle(x, z, CORRIDOR); y++) {
                cells.remove(new BlockPos(x, y, z));
            }
        }
    }

    private void lineWell(int z, int reach) {
        BlockState wall = SkylinersRegistry.PADDED_BULKHEAD.get().defaultBlockState();
        for (int cell = 0; cell < reach * deck; cell++) {
            int x = RAMP_HEAD + cell / deck;
            int y = cell % deck;
            if (isOpen(x, y, z) && surface.depth(x, y + 0.5, z) < 0) {
                set(x, y, z, wall);
            }
        }
    }

    private void railAlongWell(int z, int reach) {
        BlockState rail = SkylinersRegistry.CABIN_RAIL.get().defaultBlockState().setValue(CabinRailBlock.SOUTH, true);
        for (int x = RAMP_HEAD + RAIL_FROM; x < RAMP_HEAD + reach; x++) {
            if (isOpen(x, deck + 1, z) && !isOpen(x, deck, z)) {
                set(x, deck + 1, z, rail);
            }
        }
    }

    private void selfDestruct(BlockPos button, BlockPos head) {
        if (!SkylinersConfig.SELF_DESTRUCT.get() || !isOpen(button.getX(), button.getY(), button.getZ())) {
            return;
        }
        set(button.getX(), button.getY(), button.getZ(), SelfDestructFitting.button(Mount.WALL, Direction.EAST));
        fit(button, SelfDestructFitting.linkedTo(button, head));
    }

    private void autopilotScreen(BlockPos origin, Direction facing) {
        BlockState screen = SkylinersRegistry.AUTOPILOT_SCREEN.get().defaultBlockState().setValue(AutopilotScreenBlock.FACING, facing);
        Direction viewersRight = facing.getCounterClockWise();
        for (int part = 0; part < AutopilotScreenBlock.COLUMNS * AutopilotScreenBlock.ROWS; part++) {
            BlockPos at = origin.relative(viewersRight, part % AutopilotScreenBlock.COLUMNS).above(part / AutopilotScreenBlock.COLUMNS);
            cells.put(at, screen.setValue(AutopilotScreenBlock.PART, part));
        }
        BlockPos linked = head.subtract(origin);
        fit(origin, (blockEntity, rotation) -> {
            if (blockEntity instanceof AutopilotScreenBlockEntity shown) {
                shown.configure(linked.rotate(rotation));
            }
        });
    }

    private void wire(AutopilotBlockEntity autopilot, BlockPos at, Rotation rotation) {
        List<List<BlockPos>> turned = clusters.stream().map(cluster -> offsets(at, cluster, rotation)).toList();
        FreighterPilot.Jets jetRelays = new FreighterPilot.Jets(offset(at, jets[0], rotation), offset(at, jets[1], rotation),
            offset(at, jets[2], rotation), offset(at, jets[3], rotation));
        FreighterPilot.Wiring wiring = new FreighterPilot.Wiring(turned, offsets(at, mains, rotation), offsets(at, retros, rotation),
            jetRelays, offsets(at, feet, rotation), offsets(at, grille, rotation), -at.getX(), at.getZ(), Math.round(LIFT_OUT * scale));
        FreighterFlight flight = autopilot.wire(FreighterFlight.class, at.getY());
        flight.configure(wiring);
        flight.wireLegs(offsets(at, legBays(), rotation));
        flight.wireJumpDrive(offset(at, FreighterEngineering.driveAt(deck), rotation));
        List<BlockPos> frame = offsets(at, List.of(new BlockPos(-side, 0, front), new BlockPos(side, top, back)), rotation);
        autopilot.frame(frame.get(0), frame.get(1));
    }

    @Nullable
    private static BlockPos offset(BlockPos from, @Nullable BlockPos to, Rotation rotation) {
        return to == null ? null : to.subtract(from).rotate(rotation);
    }

    private static boolean onCircle(int x, int z, double radius) {
        boolean in = false;
        boolean out = false;
        for (int corner = 0; corner < 4; corner++) {
            double distance = Math.hypot(x - 0.5 + (corner & 1), z - 0.5 + (corner >> 1));
            in |= distance < radius;
            out |= distance >= radius;
        }
        return in && out;
    }

    static double[] way(double bearing) {
        double turn = Math.toRadians(bearing);
        return new double[]{Math.sin(turn), -Math.cos(turn)};
    }

    @Override
    SurfaceCut.Surface surface() {
        return surface;
    }

    @Override
    Box airBox() {
        return new Box(-side, 0, front, side, top, back);
    }

    @Override
    int handedBack() {
        return -front;
    }

    @Override
    public String message(String what) {
        return "message.skyliners.freighter_" + what;
    }
}
