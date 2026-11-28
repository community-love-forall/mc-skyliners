package dev.skyliners.airframe;

import static dev.skyliners.airframe.AirframeShape.*;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.AirstairBlockEntity;
import dev.skyliners.block.AirstairButtonBlock;
import dev.skyliners.block.AirstairControllerBlockEntity;
import dev.skyliners.block.AirstairFlight;
import dev.skyliners.block.AirstairStepBlock;
import dev.skyliners.block.AnnouncementPanelBlock;
import dev.skyliners.block.AnnouncementPanelBlockEntity;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.AutopilotScreenBlock;
import dev.skyliners.block.AutopilotScreenBlockEntity;
import dev.skyliners.block.Brightness;
import dev.skyliners.block.CabinControlBlock;
import dev.skyliners.block.CabinControlBlockEntity;
import dev.skyliners.block.CabinStairsBlock;
import dev.skyliners.block.CabinWindowBlock;
import dev.skyliners.block.CockpitDisplayBlockEntity.Link;
import dev.skyliners.block.CockpitDoorBlock;
import dev.skyliners.block.CockpitGlassBlock;
import dev.skyliners.autopilot.ControlSurfaces;
import dev.skyliners.block.CrewLockerBlock;
import dev.skyliners.block.CrewLockerBlockEntity;
import dev.skyliners.block.CurtainBlock;
import dev.skyliners.block.DoorButtonBlock;
import dev.skyliners.block.DropReleaseBlockEntity;
import dev.skyliners.block.EngineCoreBlock;
import dev.skyliners.block.EngineCoreBlockEntity;
import dev.skyliners.block.FairingBlock;
import dev.skyliners.block.FlightDisplayBlock;
import dev.skyliners.block.FlightMapBlock;
import dev.skyliners.block.GearBayBlock;
import dev.skyliners.block.GearBayBlockEntity;
import dev.skyliners.block.GearLeverBlockEntity;
import dev.skyliners.block.LaserSwitchBlockEntity;
import dev.skyliners.block.LaserTurretBlock;
import dev.skyliners.block.InstrumentPanelBlock;
import dev.skyliners.block.Joining;
import dev.skyliners.block.JumpLightBlock;
import dev.skyliners.block.JumpSwitchBlock;
import dev.skyliners.block.LinkedControlBlockEntity;
import dev.skyliners.block.Mount;
import dev.skyliners.block.NavLightBlock;
import dev.skyliners.block.ParachuteRackBlock;
import dev.skyliners.block.ParkingBrakeBlock;
import dev.skyliners.block.PilotSeatBlock;
import dev.skyliners.block.PlugDoorBlock;
import dev.skyliners.block.SeatbeltSignBlock;
import dev.skyliners.block.SeatbeltSwitchBlock;
import dev.skyliners.block.SeatbeltSwitchBlockEntity;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import dev.skyliners.block.SlideControlBlock;
import dev.skyliners.block.SlideControlBlockEntity;
import dev.skyliners.block.SurfacePanelBlock;
import dev.skyliners.block.TailCameraDisplayBlock;
import dev.skyliners.block.ThrustLeverBlock;
import dev.skyliners.block.ThrustLeverBlockEntity;
import dev.skyliners.block.TiledPanelBlock;
import dev.skyliners.block.TillerBlock;
import dev.skyliners.block.TransponderBlockEntity;
import dev.skyliners.radar.MarkerColour;
import dev.skyliners.radar.MarkerIcon;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public final class AirframeLayout implements Layout {
    static final int LIGHT_SPACING = 6;
    private static final int WINDOW_HEIGHT = 2;
    private static final double WINDOW_FACING = 0.75;
    private static final int SUSPENSION_STRENGTH = 180;
    private static final double SKIN_REACH = 1.5;
    private static final double GLASS_TIE = 0.1;
    private static final double[] TAIL_JET_STATIONS = {0.6, 0.72, 0.84};
    private static final double[] WING_JET_STATIONS = {0.76, 0.82, 0.88};
    private static final int JET_POD_LENGTH = 4;
    private static final double AILERON_INBOARD = 0.45;
    private static final double AILERON_OUTBOARD = 0.97;
    private static final double AILERON_HINGE = 0;
    private static final double AILERON_PANEL_FROM = 0.7;
    private static final double AILERON_PANEL_TO = 0.95;
    private static final double ELEVATOR_PANEL_FROM = 0.2;
    private static final double ELEVATOR_PANEL_TO = 0.95;
    private static final double PANEL_CHORD = 0.2;
    private static final double MOST_PANEL_SPAN = 4;
    private static final AutopilotBlockEntity.Channel[] AILERON = {AutopilotBlockEntity.Channel.ROLL_RIGHT};
    private static final AutopilotBlockEntity.Channel[] ELEVATOR = {
        AutopilotBlockEntity.Channel.PITCH_UP, AutopilotBlockEntity.Channel.PITCH_DOWN
    };
    private static final int SEAT_X = 1;
    private static final int NARROW_SEAT_X = 3;
    private static final int COLUMN_SEARCH = 64;
    private static final int TURRET_WIGGLE = 2;
    private static final int LEGROOM = 1;
    private static final int BAY_SWITCHES = 9;
    private static final double[] ENGINE_STATIONS = {-ENGINE_X[1], -ENGINE_X[0], ENGINE_X[0], ENGINE_X[1]};
    private static final double COCKPIT_DOOR = 7.0;
    private static final int COCKPIT_DOOR_LEFT = -1;
    private static final int TAIL_CAMERA_DISPLAY_HEADROOM = 2;
    private static final int ANNOUNCEMENT_PANEL_HEADROOM = 3;
    private static final int ANNOUNCEMENT_PANEL_LOW_HEADROOM = 2;
    private static final int ANNOUNCEMENT_PANEL_MOUNT = 2;
    private static final int BULKHEAD_PANEL_RAISE = 1;
    private static final int SELF_DESTRUCT_RAISE = 1;
    private static final int STEPS_CLEARANCE = 1;
    static final int STEPS_HALF_WIDTH = 1;
    private static final double[] SEATBELT_SIGN_STATIONS = {16, 21, 30, 38, 45, 55};
    private static final double DROP_BAY_STATION = 44;
    private static final double HOLD_HATCH_STATION = 48;
    private static final int HOLD_HATCH_SHIFT = 3;
    private static final int DOOR_AISLE = 2;
    private static final int STANDING_ROOM = 2;
    private static final double PASSENGER_DOOR_HEIGHT = 1.93;
    private static final int CARGO_DOOR_ROWS = 2;
    private static final int STAIR_MOUTH_SEARCH = 4;
    private static final TagKey<Block> SABLE_WEIGHTLESS = sableTag("weightless");
    private static final TagKey<Block> SABLE_SUPER_LIGHT = sableTag("super_light");
    private static final TagKey<Block> SABLE_LIGHT = sableTag("light");
    private static final TagKey<Block> SABLE_HEAVY = sableTag("heavy");
    private static final TagKey<Block> SABLE_SUPER_HEAVY = sableTag("super_heavy");

    private final double scale;
    private final AirframePalette palette;
    private final ShellStyle style;
    private final Map<Integer, Map<Double, Integer>> postStations = new HashMap<>();
    private final Map<BlockPos, BlockState> cells = new HashMap<>();
    private final Map<BlockPos, Fitting> fittings = new HashMap<>();
    private final List<WcSigns.Wc> wcs = new ArrayList<>();
    private final Map<Double, List<BlockPos>> engineRelays = new HashMap<>();
    private final Map<AutopilotBlockEntity.Channel, List<BlockPos>> jetRelays = new EnumMap<>(AutopilotBlockEntity.Channel.class);
    private final Map<AutopilotBlockEntity.Channel, List<BlockPos>> surfaces = new EnumMap<>(AutopilotBlockEntity.Channel.class);
    private final Map<String, List<BlockPos>> steerRelays = new HashMap<>();
    private final List<BlockPos> brakeRelays = new ArrayList<>();
    private final List<GearLeg> gearLegs = new ArrayList<>();
    @Nullable
    private BlockPos gearLever;
    @Nullable
    private BlockPos callButton;
    @Nullable
    private BlockPos laserSwitch;
    private BlockPos assemblerSpot;
    @Nullable
    private BlockPos assemblerAt;
    private BlockPos jumpSwitch;
    private BlockPos seatbeltSwitch;
    private BlockPos dropRelease;
    private BlockPos bay;
    @Nullable
    private StairBay stairBay;
    private BlockPos cabinLights;
    private BlockPos windowShades;
    private final List<HullDoor> hullDoors = new ArrayList<>();
    private final Set<BlockPos> doorwayFloors = new HashSet<>();
    private final int floorY;
    private int flightDeckBack = -1;
    @Nullable
    private UpperDeck upperDeck;
    private int minY = Integer.MAX_VALUE;
    private int ground;

    private AirframeLayout(double scale, AirframePalette palette, ShellStyle style) {
        this.scale = scale;
        this.palette = palette;
        this.style = style;
        this.floorY = (int) Math.floor(FLOOR * HEIGHT * scale);
    }

    public static AirframeLayout create(double scale, boolean furnished) {
        AirframeLayout layout = new AirframeLayout(scale, AirframePalette.fromConfig(), SkylinersConfig.SHELL_STYLE.get());
        layout.fuselage();
        layout.windows();
        layout.lights();
        layout.windscreen();
        layout.wings(WING_HALF_SPAN, WING_ROOT_CHORD, WING_TIP_CHORD, WING_ROOT_THICKNESS, WING_TIP_THICKNESS,
            AirframeShape::wingLeadingEdge, AirframeShape::wingY);
        layout.wings(STABILIZER_HALF_SPAN, STABILIZER_ROOT_CHORD, STABILIZER_TIP_CHORD, STABILIZER_ROOT_THICKNESS,
            STABILIZER_TIP_THICKNESS, x -> STABILIZER_ROOT_LEADING_EDGE + STABILIZER_SWEEP * x,
            x -> STABILIZER_Y + STABILIZER_DIHEDRAL * x);
        layout.fin();
        for (double x : ENGINE_X) {
            layout.engine(x);
            layout.engine(-x);
        }
        layout.controlJets();
        for (double z : PASSENGER_DOORS) {
            layout.door(1, z, layout.floorY + 1, layout.passengerDoorRows(), PlugDoorBlock.Hinge.RIGHT);
            layout.door(-1, z, layout.floorY + 1, layout.passengerDoorRows(), PlugDoorBlock.Hinge.LEFT);
        }
        if (layout.floorY - CARGO_DOOR_ROWS >= 1) {
            layout.door(1, CARGO_DOOR, layout.floorY - CARGO_DOOR_ROWS, CARGO_DOOR_ROWS, PlugDoorBlock.Hinge.TOP);
        }
        layout.fairings();
        layout.navLights();
        layout.flightDeck();
        layout.upperDeck = UpperDeck.lay(layout, furnished);
        if (furnished) {
            new CabinFitOut(layout).apply();
        }
        new CabinLining(layout).apply(furnished ? CabinFitOut::lockersFit : metres -> true, 0, (int) Math.ceil(LENGTH * layout.scale));
        if (layout.upperDeck != null) {
            layout.upperDeck.finish();
            if (furnished) {
                layout.upperDeck.furnish();
            }
        }
        if (furnished) {
            new WcSigns(layout).apply();
        }
        layout.skydiving();
        layout.slideControls();
        layout.seatbeltSigns();
        layout.dropBay();
        layout.holdHatch();
        if (furnished) {
            new HoldFitOut(layout).apply();
            new DuckHunt(layout).apply();
            new CabinPaintings(layout).apply();
        }
        layout.stairBay();
        layout.shell();
        layout.landingGear();
        layout.trimTail();
        layout.controlSurfaces();
        layout.panelFloors();
        new HullLining(layout).apply();
        layout.boardingStairs();
        layout.doorButtons();
        layout.assembler();
        layout.cabinControls();
        layout.wireGear();
        layout.laserTurret();
        return layout.lifted();
    }

    public Map<BlockPos, BlockState> cells() {
        return cells;
    }

    @Override
    public void inOrder(BiConsumer<BlockPos, BlockState> cell) {
        List<Map.Entry<BlockPos, BlockState>> sorted = new ArrayList<>(cells.entrySet());
        sorted.sort((a, b) -> a.getValue().isAir() != b.getValue().isAir()
            ? (a.getValue().isAir() ? -1 : 1)
            : Integer.compare(a.getKey().getY(), b.getKey().getY()));
        sorted.forEach(entry -> cell.accept(entry.getKey(), entry.getValue()));
    }

    @Override
    public int size() {
        return cells.size();
    }

    double scale() {
        return scale;
    }

    @Nullable
    BlockPos assemblerSpot() {
        return assemblerSpot;
    }

    int floorY() {
        return floorY;
    }

    int upperDeckY() {
        return floorY + (int) Math.round(UPPER_DECK * scale);
    }

    int flightDeckBack() {
        return flightDeckBack;
    }

    @Nullable
    UpperDeck upperDeck() {
        return upperDeck;
    }

    boolean onDeck(int x, int y, int z) {
        if (upperDeck == null || z <= flightDeckBack || y < upperDeckY()) {
            return false;
        }
        BlockState deck = stateAt(x, upperDeckY(), z);
        return deck.is(palette.floor().getBlock()) || deck.is(palette.light().getBlock());
    }

    AirframePalette palette() {
        return palette;
    }

    @Nullable
    BlockPos bay() {
        return bay;
    }

    boolean isOpen(int x, int y, int z) {
        BlockState state = cells.get(new BlockPos(x, y, z));
        return state != null && state.isAir();
    }

    boolean isCabinFloor(int x, int y, int z) {
        BlockState state = cells.get(new BlockPos(x, y, z));
        return state != null && state.is(palette.floor().getBlock());
    }

    boolean isPlainHull(int x, int y, int z) {
        return stateAt(x, y, z).is(palette.hull().getBlock());
    }

    void furnish(int x, int y, int z, BlockState state) {
        if (isOpen(x, y, z)) {
            set(x, y, z, state);
        }
    }

    boolean seat(int x, int y, int z, BlockState seat) {
        return !besideWindow(x, y + 1, z) && tall(x, y, z, seat);
    }

    boolean besideWindow(int x, int y, int z) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (CabinWindowBlock.isPane(stateAt(x + side.getStepX(), y, z + side.getStepZ()))) {
                return true;
            }
        }
        return false;
    }

    boolean tall(int x, int y, int z, BlockState lower) {
        if (!isOpen(x, y, z) || !isOpen(x, y + 1, z)) {
            return false;
        }
        set(x, y, z, lower);
        set(x, y + 1, z, lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        return true;
    }

    void refloor(int x, int y, int z, BlockState state) {
        if (isCabinFloor(x, y, z)) {
            set(x, y, z, state);
        }
    }

    void glaze(int x, int y, int z) {
        BlockState state = stateAt(x, y, z);
        if (state.is(palette.hull().getBlock()) || state.is(palette.light().getBlock())) {
            set(x, y, z, SkylinersRegistry.HULL_GLASS.get().defaultBlockState());
        }
    }

    int openHalfWidth(int y, int z) {
        int x = -1;
        while (isOpen(x + 1, y, z)) {
            x++;
        }
        return x;
    }

    int besideWall(int side, int y, int z) {
        int x = side * ((int) Math.ceil(WIDTH / 2 * scale) + 1);
        while (x != 0 && (!inFuselage(x, y, z) || inSkin(new BlockPos(x, y, z)))) {
            x -= side;
        }
        return x;
    }

    int ceiling(int x, int z) {
        int y = floorY + 1;
        while (isOpen(x, y + 1, z)) {
            y++;
        }
        return y;
    }

    void set(int x, int y, int z, BlockState state) {
        cells.put(new BlockPos(x, y, z), state);
        minY = Math.min(minY, y);
    }

    BlockState stateAt(int x, int y, int z) {
        return cells.getOrDefault(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
    }

    void joinAll() {
        List<BlockPos> joining = cells.entrySet().stream().filter(cell -> cell.getValue().getBlock() instanceof Joining).map(Map.Entry::getKey).toList();
        for (BlockPos pos : joining) {
            BlockState state = cells.get(pos);
            cells.put(pos, ((Joining) state.getBlock()).joined(state, way -> cells.getOrDefault(pos.relative(way), Blocks.AIR.defaultBlockState())));
        }
    }

    private boolean has(int x, int y, int z) {
        return cells.containsKey(new BlockPos(x, y, z));
    }

    boolean inFuselage(int x, int y, int z) {
        return AirframeShape.inFuselage(x / scale, (y + 0.5) / scale, (z + 0.5) / scale);
    }

    private boolean inFuselage(BlockPos pos) {
        return inFuselage(pos.getX(), pos.getY(), pos.getZ());
    }

    boolean inFuselageAt(double x, double y, double z) {
        return AirframeShape.inFuselage((x - 0.5) / scale, y / scale, z / scale);
    }

    int shapeAt(int x, int y, int z) {
        double cx = x / scale;
        double cy = (y + 0.5) / scale;
        double cz = (z + 0.5) / scale;
        double[] out = AirframeShape.outward(cx, cy, cz);
        double in = -SKIN_REACH;
        double beyond = SKIN_REACH;
        if (AirframeShape.inFuselage(cx + out[0] * beyond / scale, cy + out[1] * beyond / scale, cz + out[2] * beyond / scale)) {
            return ShellGeometry.WHOLE;
        }
        if (!AirframeShape.inFuselage(cx + out[0] * in / scale, cy + out[1] * in / scale, cz + out[2] * in / scale)) {
            return -1;
        }
        for (int k = 0; k < 24; k++) {
            double middle = (in + beyond) / 2;
            if (AirframeShape.inFuselage(cx + out[0] * middle / scale, cy + out[1] * middle / scale, cz + out[2] * middle / scale)) {
                in = middle;
            } else {
                beyond = middle;
            }
        }
        double skin = (in + beyond) / 2;
        return ShellGeometry.cut(out[0], out[1], out[2], 0.5 + out[0] * skin, 0.5 + out[1] * skin, 0.5 + out[2] * skin);
    }

    boolean inSkin(BlockPos pos) {
        if (!inFuselage(pos)) {
            return false;
        }
        for (Direction side : Direction.values()) {
            if (!inFuselage(pos.relative(side))) {
                return true;
            }
        }
        return false;
    }

    private void fuselage() {
        int halfWidth = (int) Math.ceil(WIDTH / 2 * scale) + 1;
        int height = (int) Math.ceil(HEIGHT * scale) + 1;
        int length = (int) Math.ceil(LENGTH * scale) + 1;
        for (int z = -1; z <= length; z++) {
            for (int y = -1; y <= height; y++) {
                for (int x = -halfWidth; x <= halfWidth; x++) {
                    fuselageCell(x, y, z);
                }
            }
        }
    }

    private void fuselageCell(int x, int y, int z) {
        if (!inFuselage(x, y, z)) {
            return;
        }
        boolean skin = !inFuselage(x + 1, y, z) || !inFuselage(x - 1, y, z)
            || !inFuselage(x, y + 1, z) || !inFuselage(x, y - 1, z)
            || !inFuselage(x, y, z + 1) || !inFuselage(x, y, z - 1);
        if (skin) {
            set(x, y, z, palette.hull());
        } else {
            set(x, y, z, y == floorY ? palette.floor() : Blocks.AIR.defaultBlockState());
        }
    }

    private void windows() {
        int mainRow = floorY + 2;
        int upperRow = upperDeckY() + 2;
        int first = (int) Math.ceil((NOSE_LENGTH + 1) * scale);
        int last = (int) Math.floor(TAIL_START * scale) - 1;
        if (Math.floorMod(first - LIGHT_SPACING / 2, 2) == 0) {
            first++;
        }
        for (int z = first; z <= last; z += 2) {
            if (doorAt(z)) {
                continue;
            }
            windowColumn(z, mainRow, upperRow);
        }
    }

    private void windowColumn(int z, int mainRow, int upperRow) {
        for (int bottom : new int[]{mainRow, upperRow}) {
            for (int y = bottom; y < bottom + WINDOW_HEIGHT; y++) {
                for (int side : new int[]{1, -1}) {
                    window(side, y, z);
                }
            }
        }
    }

    private void window(int side, int y, int z) {
        int open = openHalfWidth(y, z);
        if (open < 0) {
            return;
        }
        double[] out = AirframeShape.outward(side * (open + 1) / scale, (y + 0.5) / scale, (z + 0.5) / scale);
        if (Math.abs(out[0]) < WINDOW_FACING) {
            return;
        }
        for (int x = side * (open + 1); inFuselage(x, y, z) && stateAt(x, y, z).is(palette.hull().getBlock()); x += side) {
            set(x, y, z, palette.cabinWindow());
        }
    }

    boolean doorAt(int z) {
        for (double station : PASSENGER_DOORS) {
            int fore = (int) Math.round(station * scale);
            if (z >= fore - 1 && z <= fore + PlugDoorBlock.COLUMNS) {
                return true;
            }
        }
        return false;
    }

    int passengerDoorRows() {
        return Math.clamp(Math.round(PASSENGER_DOOR_HEIGHT * scale), STANDING_ROOM, PlugDoorBlock.MOST_ROWS);
    }

    List<HullDoor> hullDoors() {
        return hullDoors;
    }

    record HullDoor(int side, int fore, int bottom, int outer, int rows) {
        BlockPos controller() {
            return new BlockPos(outer, bottom, side > 0 ? fore + PlugDoorBlock.COLUMNS - 1 : fore);
        }

        Vec2 middle() {
            return new Vec2(outer + 0.5F, fore + PlugDoorBlock.COLUMNS / 2F);
        }
    }

    boolean seatbeltSignAt(int z) {
        for (double station : SEATBELT_SIGN_STATIONS) {
            if ((int) Math.round(station * scale) == z) {
                return true;
            }
        }
        return false;
    }

    private void lights() {
        int wallRow = floorY + 3;
        for (int z = 0; z < LENGTH * scale; z++) {
            if (Math.floorMod(z, LIGHT_SPACING) == 0 && isOpen(0, floorY + 1, z)) {
                light(0, ceiling(0, z) + 1, z);
            }
            if (Math.floorMod(z, LIGHT_SPACING) == LIGHT_SPACING / 2 && openHalfWidth(wallRow, z) >= 0) {
                int x = openHalfWidth(wallRow, z) + 1;
                light(x, wallRow, z);
                light(-x, wallRow, z);
            }
            if (Math.floorMod(z, LIGHT_SPACING) == 0 && isOpen(0, floorY - 1, z)) {
                int y = floorY - 1;
                while (isOpen(0, y - 1, z)) {
                    y--;
                }
                light(0, y - 1, z);
            }
        }
    }

    private void light(int x, int y, int z) {
        if (stateAt(x, y, z).is(palette.hull().getBlock()) && shapeAt(x, y, z) == ShellGeometry.WHOLE) {
            set(x, y, z, palette.light());
        }
    }

    private void wings(double halfSpan, double rootChord, double tipChord, double rootThickness, double tipThickness,
                       DoubleUnaryOperator leadingEdge, DoubleUnaryOperator centreY) {
        layWings(halfSpan, rootChord, tipChord, rootThickness, tipThickness, leadingEdge, centreY);
        closeSteps(halfSpan, rootChord, tipChord, leadingEdge, centreY);
    }

    private void closeSteps(double halfSpan, double rootChord, double tipChord, DoubleUnaryOperator leadingEdge,
                            DoubleUnaryOperator centreY) {
        int span = (int) Math.ceil(halfSpan * scale);
        for (int xb = 1; xb <= span; xb++) {
            int inner = (int) Math.floor(centreY.applyAsDouble((xb - 1) / scale) * scale);
            int outer = (int) Math.floor(centreY.applyAsDouble(xb / scale) * scale);
            if (inner == outer) {
                continue;
            }
            int[] innerChord = chordRows(xb - 1, halfSpan, rootChord, tipChord, leadingEdge);
            int[] outerChord = chordRows(xb, halfSpan, rootChord, tipChord, leadingEdge);
            for (int z = Math.max(innerChord[0], outerChord[0]); z <= Math.min(innerChord[1], outerChord[1]); z++) {
                closeStep(xb, Math.min(inner, outer), Math.max(inner, outer), z);
            }
        }
    }

    private int[] chordRows(int xb, double halfSpan, double rootChord, double tipChord,
                            DoubleUnaryOperator leadingEdge) {
        double x = xb / scale;
        double front = leadingEdge.applyAsDouble(x);
        double chord = lerp(rootChord, tipChord, x / halfSpan);
        return new int[]{(int) Math.ceil(front * scale - 0.5), (int) Math.floor((front + chord) * scale - 0.5)};
    }

    private void closeStep(int xb, int lower, int upper, int z) {
        BlockState skin = palette.hull();
        for (int cell = 0; cell < 4 * (upper - lower + 1); cell++) {
            int x = (cell % 2 == 0 ? xb : xb - 1) * (cell / 2 % 2 == 0 ? 1 : -1);
            int y = lower + cell / 4;
            if (!inFuselage(x, y, z) && !has(x, y, z)) {
                set(x, y, z, skin);
            }
        }
    }

    private void layWings(double halfSpan, double rootChord, double tipChord, double rootThickness, double tipThickness,
                          DoubleUnaryOperator leadingEdge, DoubleUnaryOperator centreY) {
        int span = (int) Math.ceil(halfSpan * scale);
        for (int xb = 0; xb <= span; xb++) {
            double x = xb / scale;
            double out = x / halfSpan;
            double front = leadingEdge.applyAsDouble(x);
            double chord = lerp(rootChord, tipChord, out);
            double thickness = lerp(rootThickness, tipThickness, out);
            double centre = centreY.applyAsDouble(x);
            int core = (int) Math.floor(centre * scale);
            for (int z = (int) Math.floor(front * scale); z <= Math.ceil((front + chord) * scale); z++) {
                double chordwise = ((z + 0.5) / scale - front) / chord;
                if (chordwise < 0 || chordwise > 1) {
                    continue;
                }
                double half = thickness * airfoil(chordwise) / 2;
                wingColumn(xb, z, centre, half, core);
            }
        }
    }

    private void wingColumn(int xb, int z, double centre, double half, int core) {
        for (int y = (int) Math.floor((centre - half) * scale) - 1; y <= Math.ceil((centre + half) * scale); y++) {
            if (y != core && Math.abs((y + 0.5) / scale - centre) > half) {
                continue;
            }
            BlockState state = y == core ? palette.lift(Direction.UP, palette.hull()) : palette.hull();
            for (int side : new int[]{1, -1}) {
                if (!inFuselage(side * xb, y, z) && !has(side * xb, y, z)) {
                    set(side * xb, y, z, state);
                }
            }
        }
    }

    private void fin() {
        int bottom = (int) Math.floor((HEIGHT - 2) * scale);
        int top = (int) Math.ceil((HEIGHT + FIN_HEIGHT) * scale);
        for (int y = bottom; y <= top; y++) {
            double up = Math.max(0, (y + 0.5) / scale - HEIGHT);
            if (up > FIN_HEIGHT) {
                continue;
            }
            double front = FIN_ROOT_LEADING_EDGE + FIN_SWEEP * up;
            double chord = lerp(FIN_ROOT_CHORD, FIN_TIP_CHORD, up / FIN_HEIGHT);
            double thickness = lerp(FIN_ROOT_THICKNESS, FIN_TIP_THICKNESS, up / FIN_HEIGHT);
            for (int z = (int) Math.floor(front * scale); z <= Math.ceil((front + chord) * scale); z++) {
                double chordwise = ((z + 0.5) / scale - front) / chord;
                if (chordwise < 0 || chordwise > 1) {
                    continue;
                }
                double half = thickness * airfoil(chordwise) / 2;
                finRow(y, z, half);
            }
        }
    }

    private void finRow(int y, int z, double half) {
        int reach = (int) Math.ceil(half * scale);
        for (int x = -reach; x <= reach; x++) {
            if (x != 0 && Math.abs(x / scale) > half || inFuselage(x, y, z) || has(x, y, z)) {
                continue;
            }
            Direction face = Math.floorMod(y + z, 2) == 0 ? Direction.EAST : Direction.WEST;
            set(x, y, z, x == 0 ? palette.lift(face, palette.livery()) : palette.livery());
        }
    }

    private void fairings() {
        BlockState fairing = SkylinersRegistry.AIRFRAME_FAIRING.get().defaultBlockState();
        Map<BlockPos, BlockState> cut = new HashMap<>();
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            if (!cell.getValue().is(palette.hull().getBlock()) || inFuselage(cell.getKey())) {
                continue;
            }
            BlockPos pos = cell.getKey();
            BlockState chosen = stepFairing(pos, fairing);
            if (chosen != null) {
                cut.put(pos, chosen);
            }
        }
        cells.putAll(cut);
    }

    @Nullable
    private BlockState stepFairing(BlockPos pos, BlockState fairing) {
        BlockState chosen = null;
        int found = 0;
        for (Direction out : Direction.Plane.HORIZONTAL) {
            for (Direction vertical : new Direction[]{Direction.UP, Direction.DOWN}) {
                Direction along = out.getClockWise();
                boolean step = !cells.containsKey(pos.relative(out)) && !cells.containsKey(pos.relative(vertical))
                    && !cells.containsKey(pos.relative(out).relative(vertical))
                    && cells.containsKey(pos.relative(out.getOpposite())) && cells.containsKey(pos.relative(vertical.getOpposite()))
                    && isSkin(pos.relative(along)) && isSkin(pos.relative(along.getOpposite()));
                if (step) {
                    found++;
                    chosen = fairing.setValue(FairingBlock.FACING, out)
                        .setValue(FairingBlock.HALF, vertical == Direction.UP ? Half.TOP : Half.BOTTOM);
                }
            }
        }
        return found == 1 ? chosen : null;
    }

    private boolean isSkin(BlockPos pos) {
        BlockState state = cells.get(pos);
        return state != null && (state.is(palette.hull().getBlock()) || state.is(SkylinersRegistry.AIRFRAME_FAIRING.get()));
    }

    private void navLights() {
        BlockState light = SkylinersRegistry.NAV_LIGHT.get().defaultBlockState();
        for (int side : new int[]{1, -1}) {
            Direction out = side > 0 ? Direction.EAST : Direction.WEST;
            BlockPos tip = outermost(side);
            if (tip != null) {
                NavLightBlock.Kind nav = side > 0 ? NavLightBlock.Kind.GREEN : NavLightBlock.Kind.RED;
                lamp(tip.relative(out), light.setValue(NavLightBlock.FACING, out).setValue(NavLightBlock.KIND, nav));
                lamp(tip.relative(out).south(), light.setValue(NavLightBlock.FACING, out).setValue(NavLightBlock.KIND, NavLightBlock.Kind.STROBE));
            }
        }
        int tail = -1;
        int tailY = 0;
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            BlockPos pos = cell.getKey();
            if (pos.getX() == 0 && !cell.getValue().isAir() && inFuselage(0, pos.getY(), pos.getZ()) && pos.getZ() > tail) {
                tail = pos.getZ();
                tailY = pos.getY();
            }
        }
        if (tail >= 0) {
            lamp(new BlockPos(0, tailY, tail + 1), light.setValue(NavLightBlock.FACING, Direction.SOUTH).setValue(NavLightBlock.KIND, NavLightBlock.Kind.WHITE));
        }
        int beaconZ = (int) Math.round(BEACON_STATION * scale);
        int top = Integer.MIN_VALUE;
        int bottom = Integer.MAX_VALUE;
        for (int y = -16; y < HEIGHT * scale + 16; y++) {
            if (has(0, y, beaconZ) && inFuselage(0, y, beaconZ)) {
                top = Math.max(top, y);
                bottom = Math.min(bottom, y);
            }
        }
        if (top != Integer.MIN_VALUE) {
            BlockState beacon = light.setValue(NavLightBlock.KIND, NavLightBlock.Kind.BEACON);
            lamp(new BlockPos(0, top + 1, beaconZ), beacon.setValue(NavLightBlock.FACING, Direction.UP));
            lamp(new BlockPos(0, bottom - 1, beaconZ), beacon.setValue(NavLightBlock.FACING, Direction.DOWN));
        }
    }

    private BlockPos outermost(int side) {
        BlockPos tip = null;
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            BlockPos pos = cell.getKey();
            boolean wing = pos.getY() < HEIGHT * scale && !cell.getValue().isAir() && !inFuselage(pos.getX(), pos.getY(), pos.getZ());
            if (wing && Integer.signum(pos.getX()) == side && (tip == null || Math.abs(pos.getX()) > Math.abs(tip.getX()))) {
                tip = pos;
            }
        }
        return tip;
    }

    private void lamp(BlockPos pos, BlockState state) {
        if (!has(pos.getX(), pos.getY(), pos.getZ())) {
            set(pos.getX(), pos.getY(), pos.getZ(), state);
        }
    }

    private void windscreen() {
        BlockState glass = SkylinersRegistry.COCKPIT_GLASS.get().defaultBlockState();
        int last = (int) Math.ceil(NOSE_LENGTH * scale);
        int halfWidth = (int) Math.ceil(WIDTH / 2 * scale) + 1;
        int eyes = (int) Math.floor(Windscreen.EYES * scale);
        for (int side : new int[]{1, -1}) {
            Map<Double, Integer> stations = new HashMap<>();
            postStations.put(side, stations);
            Map<Integer, List<BlockPos>> rows = new HashMap<>();
            for (int y = 0; y <= HEIGHT * scale; y++) {
                for (int z = 0; z <= last; z++) {
                    windscreenCells(side, y, z, halfWidth, rows);
                }
            }
            for (double post : Windscreen.SIDE_POSTS) {
                rows.getOrDefault(eyes, List.of()).stream()
                    .filter(pos -> Math.abs(facing(pos) - post) <= Windscreen.POST_TOLERANCE)
                    .min(Comparator.comparingDouble(pos -> Math.abs(facing(pos) - post)))
                    .ifPresent(pos -> stations.put(post, pos.getZ()));
            }
            glazeWindscreen(rows, glass);
        }
    }

    private void windscreenCells(int side, int y, int z, int halfWidth, Map<Integer, List<BlockPos>> rows) {
        for (int x = side > 0 ? 0 : -1; Math.abs(x) <= halfWidth; x += side) {
            BlockState state = stateAt(x, y, z);
            boolean skin = state.is(palette.hull().getBlock()) || state.is(palette.light().getBlock());
            if (skin && Windscreen.covers((y + 0.5) / scale, (z + 0.5) / scale)) {
                rows.computeIfAbsent(y, ignored -> new ArrayList<>()).add(new BlockPos(x, y, z));
            }
        }
    }

    private void glazeWindscreen(Map<Integer, List<BlockPos>> rows, BlockState glass) {
        for (List<BlockPos> row : rows.values()) {
            for (BlockPos pos : row) {
                if (windscreenAt(pos)) {
                    set(pos.getX(), pos.getY(), pos.getZ(), glass);
                }
            }
        }
    }

    boolean windscreenAt(BlockPos pos) {
        if (!Windscreen.covers((pos.getY() + 0.5) / scale, (pos.getZ() + 0.5) / scale)) {
            return false;
        }
        return !postStations.getOrDefault(pos.getX() >= 0 ? 1 : -1, Map.of()).containsValue(pos.getZ());
    }

    private double facing(BlockPos pos) {
        double[] out = AirframeShape.outward(pos.getX() / scale, (pos.getY() + 0.5) / scale, (pos.getZ() + 0.5) / scale);
        return Math.toDegrees(Math.atan2(Math.abs(out[0]), -out[2]));
    }

    private void skydiving() {
        List<BlockPos> relays = new ArrayList<>();
        for (int side : new int[]{1, -1}) {
            jumpDoor(side, PASSENGER_DOORS[PASSENGER_DOORS.length - 1], floorY + 1, relays);
        }
        if (floorY - CARGO_DOOR_ROWS >= 1) {
            jumpDoor(1, CARGO_DOOR, floorY - CARGO_DOOR_ROWS, relays);
        }
        if (jumpSwitch == null || relays.isEmpty()) {
            return;
        }
        BlockPos at = jumpSwitch;
        fittings.put(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof LinkedControlBlockEntity control) {
                control.configure(Map.of(JumpSwitchBlock.LIGHTS, offsets(at, relays, rotation)));
            }
        });
    }

    private void jumpDoor(int side, double station, int bottom, List<BlockPos> relays) {
        int z = (int) Math.round(station * scale) - 1;
        BlockState lamp = JumpLightBlock.facingInto(SkylinersRegistry.JUMP_LIGHT.get().defaultBlockState(), side > 0 ? Direction.WEST : Direction.EAST);
        BlockPos light = wallLamp(side, z, new int[]{bottom + 1, bottom, bottom + 2}, lamp, relays);
        if (light == null || !isOpen(light.getX() - side, bottom, z)) {
            return;
        }
        int y = bottom;
        while (isOpen(light.getX() - side, y - 1, z)) {
            y--;
        }
        set(light.getX() - side, y, z, SkylinersRegistry.PARACHUTE_RACK.get().defaultBlockState().setValue(ParachuteRackBlock.FACING, Direction.SOUTH));
    }

    private void slideControls() {
        HullDoor stairs = boardingDoor();
        for (HullDoor door : hullDoors) {
            if (door == stairs || door.bottom() != floorY + 1) {
                continue;
            }
            BlockPos control = slideControl(door);
            if (control != null) {
                BlockPos served = door.controller().subtract(control);
                fittings.put(control, (blockEntity, rotation) -> {
                    if (blockEntity instanceof SlideControlBlockEntity slide) {
                        slide.configure(served.rotate(rotation));
                    }
                });
            }
        }
    }

    @Nullable
    private BlockPos slideControl(HullDoor door) {
        int[] jambs = {door.fore() + PlugDoorBlock.COLUMNS, door.fore() - 1};
        BlockState control = SkylinersRegistry.SLIDE_CONTROL.get().defaultBlockState()
            .setValue(SlideControlBlock.FACING, door.side() > 0 ? Direction.WEST : Direction.EAST);
        for (int y : new int[]{door.bottom() + 1, door.bottom()}) {
            for (int z : jambs) {
                int inside = besideWall(door.side(), y, z);
                int wall = inside + door.side();
                if (inside != 0 && isOpen(inside, y, z) && isPlainHull(wall, y, z)) {
                    set(wall, y, z, control);
                    return new BlockPos(wall, y, z);
                }
            }
        }
        return null;
    }

    private void dropBay() {
        int station = (int) Math.round(DROP_BAY_STATION * scale);
        for (int dz : new int[]{0, 1, -1, 2, -2}) {
            int z = station + dz;
            for (int y = 0; y < floorY; y++) {
                if (stateAt(0, y, z).is(palette.hull().getBlock()) && isOpen(0, y + 1, z)) {
                    layDropBay(y, z);
                    return;
                }
            }
        }
    }

    private void layDropBay(int y, int z) {
        BlockPos laid = new BlockPos(0, y, z);
        bay = laid;
        set(0, y, z, SkylinersRegistry.DROP_BAY.get().defaultBlockState());
        if (dropRelease != null) {
            BlockPos at = dropRelease;
            fittings.put(at, (blockEntity, rotation) -> {
                if (blockEntity instanceof DropReleaseBlockEntity control) {
                    control.configure(laid.subtract(at).rotate(rotation));
                }
            });
        }
    }

    private void holdHatch() {
        int station = (int) Math.round(HOLD_HATCH_STATION * scale);
        for (int z = station; z >= station - HOLD_HATCH_SHIFT; z--) {
            if (!inDoorAisle(z - 1) && !inDoorAisle(z + 1) && holdHatch(z)) {
                return;
            }
        }
    }

    boolean inDoorAisle(int z) {
        for (double station : PASSENGER_DOORS) {
            int fore = (int) Math.round(station * scale);
            if (z >= fore - DOOR_AISLE && z <= fore + DOOR_AISLE) {
                return true;
            }
        }
        return false;
    }

    private boolean holdHatch(int z) {
        int bottom = 0;
        while (bottom < floorY && !isOpen(0, bottom, z)) {
            bottom++;
        }
        if (floorY - bottom < STANDING_ROOM) {
            return false;
        }
        int x = -openHalfWidth(bottom, z);
        boolean fits = isOpen(x, floorY + 1, z) && isOpen(x, floorY + 2, z) && wholeFloor(x, z);
        for (int y = bottom; y < floorY; y++) {
            fits &= isOpen(x, y, z) && isOpen(x, y, z - 1);
        }
        if (!fits) {
            return false;
        }
        set(x, floorY, z, SkylinersRegistry.FLOOR_HATCH.get().defaultBlockState()
            .setValue(TrapDoorBlock.FACING, Direction.SOUTH)
            .setValue(TrapDoorBlock.HALF, Half.TOP));
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = bottom; y < floorY; y++) {
            set(x, y, z - 1, palette.hull());
            set(x, y, z, ladder);
        }
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if ((dx != 0 || dz != 0) && wholeFloor(x + dx, z + dz)) {
                    furnish(x + dx, floorY + 1, z + dz, (Math.floorMod(dx + dz, 2) == 0 ? Blocks.YELLOW_CARPET : Blocks.BLACK_CARPET).defaultBlockState());
                }
            }
        }
        return true;
    }

    private boolean wholeFloor(int x, int z) {
        return stateAt(x, floorY, z).isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private void seatbeltSigns() {
        List<BlockPos> signs = new ArrayList<>();
        int head = floorY + 4;
        int[] upperRows = {upperDeckY() + 2};
        BlockState sign = SkylinersRegistry.SEATBELT_SIGN.get().defaultBlockState();
        for (double station : SEATBELT_SIGN_STATIONS) {
            int z = (int) Math.round(station * scale);
            for (int side : new int[]{1, -1}) {
                BlockState facingIn = SeatbeltSignBlock.plaque(sign, side > 0 ? Direction.WEST : Direction.EAST);
                wallSign(side, z, new int[]{head, head + 1, head - 1}, facingIn, signs);
                upperDeckSign(side, z, upperRows, facingIn, signs);
            }
        }
        if (seatbeltSwitch == null || signs.isEmpty()) {
            return;
        }
        BlockPos at = seatbeltSwitch;
        List<BlockPos> curtains = frontToBack(CurtainBlock::isCurtain);
        fittings.put(at, (blockEntity, rotation) -> fitSeatbeltSwitch(blockEntity, rotation, at, signs, curtains));
    }

    private void upperDeckSign(int side, int z, int[] upperRows, BlockState facingIn, List<BlockPos> signs) {
        for (int at : new int[]{z, z + 1, z - 1}) {
            if (upperDeck != null && upperDeck.walkwayBeside(side, at) && wallSign(side, at, upperRows, facingIn, signs) != null) {
                return;
            }
        }
    }

    private void fitSeatbeltSwitch(BlockEntity blockEntity, Rotation rotation, BlockPos at, List<BlockPos> signs,
                                   List<BlockPos> curtains) {
        if (blockEntity instanceof LinkedControlBlockEntity control) {
            control.configure(Map.of(SeatbeltSwitchBlock.SIGNS, offsets(at, signs, rotation)));
        }
        if (blockEntity instanceof SeatbeltSwitchBlockEntity seatbelts) {
            seatbelts.configureCurtains(offsets(at, curtains, rotation));
        }
    }

    @Nullable
    private BlockPos wallSign(int side, int z, int[] rows, BlockState sign, List<BlockPos> signs) {
        for (int y : rows) {
            int x = side * ((int) Math.ceil(WIDTH / 2 * scale) + 1);
            while (x != 0 && !inFuselage(x, y, z)) {
                x -= side;
            }
            if (stateAt(x, y, z).is(palette.hull().getBlock()) && stateAt(x - side, y, z).isAir()) {
                set(x - side, y, z, sign);
                signs.add(new BlockPos(x - side, y, z));
                return new BlockPos(x - side, y, z);
            }
        }
        return null;
    }

    @Nullable
    private BlockPos wallLamp(int side, int z, int[] rows, BlockState lamp, List<BlockPos> relays) {
        for (int y : rows) {
            int x = side * ((int) Math.ceil(WIDTH / 2 * scale) + 1);
            while (x != 0 && !inFuselage(x, y, z)) {
                x -= side;
            }
            BlockState face = stateAt(x - side, y, z);
            if (!stateAt(x, y, z).is(palette.hull().getBlock()) || !face.isAir() && !face.is(palette.hull().getBlock())) {
                continue;
            }
            int relayY = stateAt(x, y - 1, z).is(palette.hull().getBlock()) ? y - 1 : y + 1;
            if (!stateAt(x, relayY, z).is(palette.hull().getBlock())) {
                continue;
            }
            set(x, y, z, lamp);
            set(x, relayY, z, SkylinersRegistry.HULL_RELAY.get().defaultBlockState());
            relays.add(new BlockPos(x, relayY, z));
            return new BlockPos(x, y, z);
        }
        return null;
    }

    private void shell() {
        if (style == ShellStyle.SNAPPED) {
            new SnappedShell(this).apply();
        } else {
            fittedShell();
        }
        Function<BlockPos, BlockState> blocks = at -> stateAt(at.getX(), at.getY(), at.getZ());
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            if (CabinWindowBlock.isPane(cell.getValue())) {
                BlockPos pos = cell.getKey();
                cell.setValue(cell.getValue()
                    .setValue(CabinWindowBlock.UP, CabinWindowBlock.goesOn(blocks, pos, Direction.UP))
                    .setValue(CabinWindowBlock.DOWN, CabinWindowBlock.goesOn(blocks, pos, Direction.DOWN)));
            }
        }
    }

    private void fittedShell() {
        BlockState shell = SkylinersRegistry.AIRFRAME_SHELL.get().defaultBlockState();
        BlockState curvedPane = SkylinersRegistry.CABIN_WINDOW_SHELL.get().defaultBlockState();
        Map<BlockPos, BlockState> shaped = new HashMap<>();
        Set<BlockPos> outside = new HashSet<>();
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            BlockPos pos = cell.getKey();
            boolean glazed = cell.getValue().getBlock() instanceof CockpitGlassBlock;
            boolean pane = CabinWindowBlock.isPane(cell.getValue());
            if (!glazed && !pane && !cell.getValue().is(palette.hull().getBlock()) || !inSkin(pos)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                if (!cells.containsKey(pos.relative(side))) {
                    outside.add(pos.relative(side));
                }
            }
            int shape = shapeAt(pos.getX(), pos.getY(), pos.getZ());
            if (shape <= ShellGeometry.WHOLE || nextToFitting(pos, false) || nextToDoor(pos)) {
                continue;
            }
            shaped.put(pos, ShellBlock.withShape(glazed ? cell.getValue().getBlock().defaultBlockState() : pane ? curvedPane : shell, shape));
        }
        for (BlockPos pos : outside) {
            int shape = shapeAt(pos.getX(), pos.getY(), pos.getZ());
            if (inFuselage(pos) || shape <= ShellGeometry.WHOLE || nextToFitting(pos, true)) {
                continue;
            }
            BlockState in = inward(pos);
            BlockState outer = in.getBlock() instanceof CockpitGlassBlock ? in.getBlock().defaultBlockState() : CabinWindowBlock.isPane(in) ? curvedPane : shell;
            shaped.put(pos, ShellBlock.withShape(outer, shape));
        }
        cells.putAll(shaped);
    }

    boolean nextToDoor(BlockPos pos) {
        if (doorwayFloors.contains(pos)) {
            return true;
        }
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            BlockState state = stateAt(next.getX(), next.getY(), next.getZ());
            if (PlugDoorBlock.isDoor(state) || state.is(SkylinersRegistry.AIRLINER_DOOR.get())) {
                return true;
            }
        }
        return false;
    }

    private BlockState inward(BlockPos pos) {
        double[] out = AirframeShape.outward(pos.getX() / scale, (pos.getY() + 0.5) / scale, (pos.getZ() + 0.5) / scale);
        Direction in = Direction.getNearest(-out[0], -out[1], -out[2]);
        double straight = -(in.getStepX() * out[0] + in.getStepY() * out[1] + in.getStepZ() * out[2]);
        for (Direction side : Direction.values()) {
            double along = -(side.getStepX() * out[0] + side.getStepY() * out[1] + side.getStepZ() * out[2]);
            BlockState next = stateAt(pos.getX() + side.getStepX(), pos.getY() + side.getStepY(), pos.getZ() + side.getStepZ());
            if ((side == in || along > 0 && along >= straight - GLASS_TIE) && next.getBlock() instanceof CockpitGlassBlock) {
                return next;
            }
        }
        return stateAt(pos.getX() + in.getStepX(), pos.getY() + in.getStepY(), pos.getZ() + in.getStepZ());
    }

    boolean nextToFitting(BlockPos pos, boolean setIn) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            BlockState state = cells.get(next);
            if (state == null || state.isAir() || state.is(palette.hull().getBlock()) || state.is(palette.light().getBlock())
                || state.getBlock() instanceof CockpitGlassBlock || CabinWindowBlock.isPane(state) || flushInWall(next, state)) {
                continue;
            }
            if (!inFuselage(next) || setIn && inSkin(next)) {
                return true;
            }
        }
        return false;
    }

    private boolean flushInWall(BlockPos pos, BlockState state) {
        return inFuselage(pos) && (state.is(SkylinersRegistry.HULL_RELAY.get()) || state.getBlock() instanceof JumpLightBlock);
    }

    private void flightDeck() {
        int deck = Math.max(floorY + 1, Windscreen.deckRow(scale));
        int deckEnd = (int) Math.round(PASSENGER_DOORS[0] * scale) - 1 - STEPS_CLEARANCE - (deck - floorY);
        flightDeckBack = deckEnd;
        for (int z = 0; z <= deckEnd; z++) {
            int width = openHalfWidth(deck, z);
            for (int x = -width; x <= width; x++) {
                set(x, deck, z, palette.floor());
            }
        }
        for (int y = floorY + 1; y < deck; y++) {
            int width = openHalfWidth(y, deckEnd);
            for (int x = -width; x <= width; x++) {
                set(x, y, deckEnd, palette.hull());
            }
        }
        BlockState step = SkylinersRegistry.CABIN_STAIRS.get().defaultBlockState().setValue(CabinStairsBlock.FACING, Direction.NORTH);
        for (int k = 1; deck + 1 - k > floorY; k++) {
            for (int x = -STEPS_HALF_WIDTH; x <= STEPS_HALF_WIDTH; x++) {
                furnish(x, deck + 1 - k, deckEnd + k, step);
            }
        }

        int doorStation = (int) Math.round(COCKPIT_DOOR * scale);
        int screenZ = consoleStation(deck, doorStation - 1);
        boolean console = screenZ >= 0;
        int panelZ = console ? screenZ - 1 : panelStation(deck, deckEnd + 1);
        if (!console) {
            screenZ = panelZ;
        }
        int seatZ = screenZ + LEGROOM + 1;
        int bulkhead = Math.min(deckEnd, Math.max(doorStation, seatZ + 3));
        boolean walled = cockpitDoor(deck, bulkhead);
        if (walled) {
            new CrewRooms(this, deck, bulkhead + 1, deckEnd).apply();
        }
        if (panelZ < 0) {
            return;
        }
        BlockState panel = SkylinersRegistry.INSTRUMENT_PANEL.get().defaultBlockState()
            .setValue(InstrumentPanelBlock.FACING, Direction.SOUTH).setValue(InstrumentPanelBlock.BLANK, console);
        int panelWidth = openHalfWidth(deck + 1, panelZ);
        for (int z = 0; z <= panelZ; z++) {
            int width = z == panelZ ? panelWidth : openHalfWidth(deck + 1, z);
            for (int x = -width; x <= width; x++) {
                set(x, deck + 1, z, panel);
            }
        }
        int assemblerZ = seatZ + 2;
        assemblerSpot = new BlockPos(-openHalfWidth(deck + 1, assemblerZ), deck + 1, assemblerZ);
        int seatX = console ? SEAT_X : NARROW_SEAT_X;
        if (!console) {
            panelFlightDisplays(deck + 1, panelZ, panelWidth);
        }
        pilotSeat(-seatX, deck + 1, seatZ);
        pilotSeat(seatX, deck + 1, seatZ);
        BlockPos autopilot = console ? centreConsole(deck, screenZ, seatZ) : narrowControls(deck + 1, panelZ, seatZ);
        if (!console) {
            autopilotScreen(deck + 1, screenZ, autopilot);
        }
        if (!console && !cameraOnScreen(deck + 1, screenZ)) {
            tailCameraDisplay(deck, seatZ - 1);
        }
        if (!walled || !bulkheadPanels(deck, bulkhead, autopilot)) {
            announcementPanel(deck, seatZ, autopilot);
        }
        crewLocker(-seatX, deck + 1, seatZ);
        crewLocker(seatX, deck + 1, seatZ);
        if (walled && SkylinersConfig.SELF_DESTRUCT.get()) {
            selfDestructButton(deck, bulkhead, autopilot);
        }
    }

    private int consoleStation(int deck, int last) {
        int best = -1;
        double bestFit = 0;
        for (int z = 1; z + LEGROOM + 3 <= last; z++) {
            if (!consoleFits(deck, z)) {
                continue;
            }
            double fit = screenArc(deck, z).fit();
            if (fit > bestFit) {
                best = z;
                bestFit = fit;
            }
        }
        return best;
    }

    private ScreenArc screenArc(int deck, int screenZ) {
        Set<BlockPos> console = new HashSet<>();
        for (int z = screenZ + 1; z <= screenZ + LEGROOM; z++) {
            for (int x = -SEAT_X; x <= SEAT_X; x++) {
                console.add(new BlockPos(x, 0, z));
            }
        }
        return new ScreenArc(this, deck + 1, screenZ, LEGROOM + 1, console);
    }

    private boolean consoleFits(int deck, int z) {
        int seatZ = z + LEGROOM + 1;
        boolean fits = openHalfWidth(deck + 1, z - 1) >= 0 && openHalfWidth(deck + 1, seatZ) > SEAT_X && openHalfWidth(deck + 2, seatZ) >= SEAT_X
            && avionicsBay(deck, seatZ).size() >= BAY_SWITCHES;
        for (int k = 1; fits && k <= LEGROOM; k++) {
            fits = openHalfWidth(deck + 1, z + k) >= SEAT_X;
        }
        return fits;
    }

    private List<BlockPos> avionicsBay(int deck, int seatZ) {
        List<BlockPos> bay = new ArrayList<>();
        if (deck - 1 <= floorY) {
            return bay;
        }
        for (int z : new int[]{seatZ, seatZ + 1, seatZ - 1, seatZ + 2}) {
            bay.addAll(openAcross(deck - 1, z));
        }
        return bay;
    }

    private void encloseBay(int deck, int seatZ) {
        for (int y = deck - 1; y >= deck - 2 && y > floorY; y--) {
            for (int z : new int[]{seatZ, seatZ + 1, seatZ - 1, seatZ + 2}) {
                openAcross(y, z).forEach(open -> set(open.getX(), open.getY(), open.getZ(), palette.floor()));
            }
        }
    }

    private List<BlockPos> openAcross(int y, int z) {
        List<BlockPos> open = new ArrayList<>();
        for (int k = 0; k < BAY_SWITCHES; k++) {
            int x = (k + 1) / 2 * (k % 2 == 0 ? 1 : -1);
            if (isOpen(x, y, z)) {
                open.add(new BlockPos(x, y, z));
            }
        }
        return open;
    }

    private int panelStation(int deck, int last) {
        for (int z = 0; z + 4 <= last; z++) {
            if (openHalfWidth(deck + 1, z) >= NARROW_SEAT_X && openHalfWidth(deck + 1, z + 2) >= NARROW_SEAT_X) {
                return z;
            }
        }
        return -1;
    }

    private void panelFlightDisplays(int y, int panelZ, int panelWidth) {
        for (int side : new int[]{1, -1}) {
            int displayX = side * Math.min(NARROW_SEAT_X, panelWidth);
            if (stateAt(displayX, y, panelZ).getBlock() instanceof InstrumentPanelBlock) {
                set(displayX, y, panelZ, SkylinersRegistry.FLIGHT_DISPLAY.get().defaultBlockState().setValue(FlightDisplayBlock.FACING, Direction.SOUTH));
            }
        }
    }

    private void pilotSeat(int x, int y, int z) {
        if (!isOpen(x, y, z) || !isOpen(x, y + 1, z)) {
            return;
        }
        BlockState seat = SkylinersRegistry.PILOT_SEAT.get().defaultBlockState().setValue(PilotSeatBlock.FACING, Direction.NORTH)
            .setValue(PilotSeatBlock.STICK, x < 0 ? PilotSeatBlock.Stick.LEFT : PilotSeatBlock.Stick.RIGHT);
        set(x, y, z, seat);
        set(x, y + 1, z, seat.setValue(PilotSeatBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void crewLocker(int x, int y, int seatZ) {
        int z = seatZ + 1;
        if (!stateAt(x, y, seatZ).is(SkylinersRegistry.PILOT_SEAT.get()) || !isOpen(x, y, z) || !isCabinFloor(x, y - 1, z)) {
            return;
        }
        set(x, y, z, SkylinersRegistry.CREW_LOCKER.get().defaultBlockState().setValue(CrewLockerBlock.FACING, Direction.SOUTH));
        fittings.put(new BlockPos(x, y, z), (blockEntity, rotation) -> {
            if (blockEntity instanceof CrewLockerBlockEntity locker) {
                locker.setItem(0, new ItemStack(SkylinersRegistry.PILOT_HELMET.get()));
                locker.setItem(1, new ItemStack(SkylinersRegistry.PILOT_CAP.get()));
            }
        });
    }

    private BlockPos centreConsole(int deck, int screenZ, int seatZ) {
        int y = deck + 1;
        List<BlockPos> bay = avionicsBay(deck, seatZ);
        Map<Link, BlockPos> switches = new EnumMap<>(Link.class);
        BlockPos tiller = bay.get(0);
        BlockPos brake = bay.get(1);
        groundControls(tiller, brake);
        switches.put(Link.TILLER, tiller);
        switches.put(Link.BRAKE, brake);
        seatbeltSwitch = hidden(bay.get(2), SkylinersRegistry.SEATBELT_SWITCH.get(), Link.SEATBELTS, switches);
        jumpSwitch = hidden(bay.get(3), SkylinersRegistry.JUMP_SWITCH.get(), Link.JUMP_LIGHTS, switches);
        cabinLights = hidden(bay.get(4), SkylinersRegistry.CABIN_LIGHTS.get(), Link.CABIN_LIGHTS, switches);
        windowShades = hidden(bay.get(5), SkylinersRegistry.WINDOW_SHADES.get(), Link.SHADES, switches);
        dropRelease = hidden(bay.get(6), SkylinersRegistry.DROP_RELEASE.get(), Link.DROP, switches);
        if (retractableGear()) {
            gearLever = hidden(bay.get(7), SkylinersRegistry.GEAR_LEVER.get(), Link.GEAR, switches);
        }
        if (SkylinersConfig.LASER_PATH_CLEARER.get()) {
            laserSwitch = hidden(bay.get(8), SkylinersRegistry.LASER_SWITCH.get(), Link.LASER, switches);
        }
        encloseBay(deck, seatZ);
        BlockPos throttle = throttle(y, screenZ + 1);
        control(0, y, seatZ + 1, SkylinersRegistry.HANDSET.get(), Direction.SOUTH);
        transponder(control(0, y, seatZ + 2, SkylinersRegistry.TRANSPONDER.get(), Direction.SOUTH));
        BlockPos autopilot = new BlockPos(0, y, seatZ);
        autopilot(autopilot, List.of(throttle, tiller, brake));
        switches.put(Link.AUTOPILOT, autopilot);
        screenArc(deck, screenZ).apply(switches);
        return autopilot;
    }

    private BlockPos hidden(BlockPos at, Block block, Link link, Map<Link, BlockPos> switches) {
        set(at.getX(), at.getY(), at.getZ(), block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        switches.put(link, at);
        return at;
    }

    private BlockPos throttle(int y, int z) {
        BlockPos lever = new BlockPos(0, y, z);
        set(0, y, z, SkylinersRegistry.THRUST_LEVER.get().defaultBlockState().setValue(ThrustLeverBlock.FACING, Direction.NORTH)
            .setValue(ThrustLeverBlock.ALL_ENGINES, true));
        List<BlockPos> relays = Arrays.stream(ENGINE_STATIONS).boxed().flatMap(station -> engineRelays.getOrDefault(station, List.of()).stream()).toList();
        fittings.put(lever, (blockEntity, rotation) -> {
            if (blockEntity instanceof ThrustLeverBlockEntity thrustLever) {
                thrustLever.configure(offsets(lever, relays, rotation));
            }
        });
        return lever;
    }

    private BlockPos narrowControls(int y, int panelZ, int seatZ) {
        List<BlockPos> controls = new ArrayList<>(thrustLevers(y, seatZ));
        BlockPos tiller = new BlockPos(-NARROW_SEAT_X - 1, y, seatZ);
        BlockPos brake = new BlockPos(NARROW_SEAT_X + 1, y, seatZ);
        if (isOpen(tiller.getX(), tiller.getY(), tiller.getZ()) && isOpen(brake.getX(), brake.getY(), brake.getZ())) {
            groundControls(tiller, brake);
            controls.add(tiller);
            controls.add(brake);
        }
        windowShades = control(-NARROW_SEAT_X - 1, y, seatZ + 1, SkylinersRegistry.WINDOW_SHADES.get(), Direction.EAST);
        dropRelease = control(NARROW_SEAT_X + 1, y, seatZ + 1, SkylinersRegistry.DROP_RELEASE.get(), Direction.WEST);
        int beside = AutopilotScreenBlock.COLUMNS / 2 + 1;
        seatbeltSwitch = onPanel(-beside, y, panelZ, SkylinersRegistry.SEATBELT_SWITCH.get());
        onPanel(-beside - 1, y, panelZ, SkylinersRegistry.HANDSET.get());
        jumpSwitch = onPanel(beside, y, panelZ, SkylinersRegistry.JUMP_SWITCH.get());
        cabinLights = onPanel(beside + 1, y, panelZ, SkylinersRegistry.CABIN_LIGHTS.get());
        transponder(onPanel(-beside - 2, y, panelZ, SkylinersRegistry.TRANSPONDER.get()));
        if (retractableGear()) {
            gearLever = onPanel(beside + 2, y, panelZ, SkylinersRegistry.GEAR_LEVER.get());
        }
        if (SkylinersConfig.LASER_PATH_CLEARER.get()) {
            laserSwitch = onPanel(-beside - 3, y, panelZ, SkylinersRegistry.LASER_SWITCH.get());
        }
        BlockPos autopilot = new BlockPos(0, y, seatZ);
        autopilot(autopilot, controls);
        return autopilot;
    }

    private List<BlockPos> thrustLevers(int y, int z) {
        int[] leverX = {-2, -1, 1, 2};
        List<BlockPos> levers = new ArrayList<>();
        for (int i = 0; i < ENGINE_STATIONS.length; i++) {
            BlockPos lever = new BlockPos(leverX[i], y, z);
            levers.add(lever);
            set(lever.getX(), lever.getY(), lever.getZ(),
                SkylinersRegistry.THRUST_LEVER.get().defaultBlockState().setValue(ThrustLeverBlock.FACING, Direction.NORTH));
            List<BlockPos> relays = engineRelays.getOrDefault(ENGINE_STATIONS[i], List.of()).stream().map(relay -> relay.subtract(lever)).toList();
            fittings.put(lever, (blockEntity, rotation) -> {
                if (blockEntity instanceof ThrustLeverBlockEntity thrustLever) {
                    thrustLever.configure(relays.stream().map(offset -> offset.rotate(rotation)).toList());
                }
            });
        }
        return levers;
    }

    private void transponder(@Nullable BlockPos at) {
        if (at == null) {
            return;
        }
        fittings.put(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof TransponderBlockEntity transponder) {
                transponder.show(MarkerIcon.AIRLINER, MarkerColour.WHITE);
            }
        });
    }

    @Nullable
    private BlockPos control(int x, int y, int z, Block block, Direction facing) {
        if (!isOpen(x, y, z)) {
            return null;
        }
        set(x, y, z, block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
        return new BlockPos(x, y, z);
    }

    @Nullable
    private BlockPos onPanel(int x, int y, int panelZ, Block block) {
        if (!(stateAt(x, y, panelZ).getBlock() instanceof InstrumentPanelBlock)) {
            return null;
        }
        return control(x, y + 1, panelZ, block, Direction.SOUTH);
    }

    private boolean cockpitDoor(int deck, int z) {
        if (!isOpen(0, deck + 1, z) || !isOpen(0, deck + 2, z)) {
            return false;
        }
        int rows = cockpitDoorRows(deck, z);
        int top = deck + 1 + (rows > 0 ? rows : 2);
        boolean lit = isOpen(0, top, z);
        for (int y = deck + 1; isOpen(0, y, z); y++) {
            int width = openHalfWidth(y, z);
            for (int x = -width; x <= width; x++) {
                set(x, y, z, palette.hull());
            }
        }
        if (rows > 0) {
            BlockState door = SkylinersRegistry.COCKPIT_DOOR.get().defaultBlockState()
                .setValue(CockpitDoorBlock.FACING, Direction.SOUTH)
                .setValue(CockpitDoorBlock.HINGE, CockpitDoorBlock.Hinge.LEFT)
                .setValue(CockpitDoorBlock.FRAMED, true);
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < CockpitDoorBlock.COLUMNS; column++) {
                    set(COCKPIT_DOOR_LEFT + column, deck + 1 + row, z,
                        door.setValue(CockpitDoorBlock.COLUMN, column).setValue(CockpitDoorBlock.ROW, row));
                }
            }
        } else {
            BlockState door = SkylinersRegistry.AIRLINER_DOOR.get().defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
            set(0, deck + 1, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(0, deck + 2, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }
        if (lit) {
            set(0, top, z, palette.light());
        }
        return true;
    }

    private int cockpitDoorRows(int deck, int z) {
        for (int rows = CockpitDoorBlock.MOST_ROWS; rows >= CockpitDoorBlock.MOST_ROWS - 1; rows--) {
            if (cockpitDoorFits(deck, z, rows)) {
                return rows;
            }
        }
        return 0;
    }

    private boolean cockpitDoorFits(int deck, int z, int rows) {
        boolean fits = true;
        for (int y = deck + 1; y <= deck + rows && fits; y++) {
            for (int x = COCKPIT_DOOR_LEFT; x < COCKPIT_DOOR_LEFT + CockpitDoorBlock.COLUMNS && fits; x++) {
                for (int behind = 0; behind <= CockpitDoorBlock.PANEL_WIDTH && fits; behind++) {
                    fits = isOpen(x, y, z + behind);
                }
            }
        }
        return fits;
    }

    private void autopilotScreen(int bottom, int z, BlockPos autopilot) {
        int left = -(AutopilotScreenBlock.COLUMNS / 2);
        if (!fits(left, bottom + 1, z, AutopilotScreenBlock.COLUMNS, AutopilotScreenBlock.ROWS - 1)) {
            return;
        }
        BlockState screen = SkylinersRegistry.AUTOPILOT_SCREEN.get().defaultBlockState().setValue(AutopilotScreenBlock.FACING, Direction.SOUTH);
        for (int row = 0; row < AutopilotScreenBlock.ROWS; row++) {
            for (int column = 0; column < AutopilotScreenBlock.COLUMNS; column++) {
                set(left + column, bottom + row, z, screen.setValue(AutopilotScreenBlock.PART, row * AutopilotScreenBlock.COLUMNS + column));
            }
        }
        BlockPos origin = new BlockPos(left, bottom, z);
        fittings.put(origin, (blockEntity, rotation) -> {
            if (blockEntity instanceof AutopilotScreenBlockEntity linked) {
                linked.configure(autopilot.subtract(origin).rotate(rotation));
            }
        });
    }

    private boolean cameraOnScreen(int bottom, int z) {
        int left = -(TailCameraDisplayBlock.COLUMNS / 2);
        int top = bottom + AutopilotScreenBlock.ROWS;
        if (!stateAt(left, bottom, z).is(SkylinersRegistry.AUTOPILOT_SCREEN.get()) || !fits(left, top, z, TailCameraDisplayBlock.COLUMNS, TailCameraDisplayBlock.ROWS)) {
            return false;
        }
        BlockState display = SkylinersRegistry.TAIL_CAMERA_DISPLAY.get().defaultBlockState().setValue(TailCameraDisplayBlock.FACING, Direction.SOUTH);
        for (int column = 0; column < TailCameraDisplayBlock.COLUMNS; column++) {
            set(left + column, top, z, display.setValue(TailCameraDisplayBlock.PART, column));
        }
        return true;
    }

    private void tailCameraDisplay(int deck, int z) {
        int under = deck + 1;
        while (isOpen(0, under + 1, z)) {
            under++;
        }
        int crown = under + 1;
        int left = -(TailCameraDisplayBlock.COLUMNS / 2);
        if (under - (deck + 1) < TAIL_CAMERA_DISPLAY_HEADROOM || !fits(left, under, z, TailCameraDisplayBlock.COLUMNS, 1)) {
            return;
        }
        for (int column = 0; column < TailCameraDisplayBlock.COLUMNS; column++) {
            BlockState skin = stateAt(left + column, crown, z);
            if (!skin.is(palette.hull().getBlock()) && !skin.is(palette.light().getBlock()) && !(skin.getBlock() instanceof CockpitGlassBlock)) {
                return;
            }
        }
        BlockState display = SkylinersRegistry.TAIL_CAMERA_DISPLAY.get().defaultBlockState()
            .setValue(TailCameraDisplayBlock.FACING, Direction.SOUTH)
            .setValue(TailCameraDisplayBlock.TILTED, true);
        for (int column = 0; column < TailCameraDisplayBlock.COLUMNS; column++) {
            set(left + column, under, z, display.setValue(TailCameraDisplayBlock.PART, column));
        }
    }

    private void announcementPanel(int deck, int seatZ, BlockPos autopilot) {
        for (int headroom = ANNOUNCEMENT_PANEL_HEADROOM; headroom >= ANNOUNCEMENT_PANEL_LOW_HEADROOM; headroom--) {
            if (announcementPanelAt(deck + 1 + headroom, seatZ, autopilot)) {
                return;
            }
        }
    }

    private boolean bulkheadPanels(int deck, int z, BlockPos autopilot) {
        int top = deck + BULKHEAD_PANEL_RAISE + TiledPanelBlock.ROWS;
        int panelLeft = COCKPIT_DOOR_LEFT + CockpitDoorBlock.COLUMNS + TiledPanelBlock.COLUMNS - 1;
        int mapLeft = COCKPIT_DOOR_LEFT - 1;
        if (!onBulkhead(panelLeft, top, z) || !onBulkhead(mapLeft, top, z)) {
            return false;
        }
        BlockState panel = SkylinersRegistry.ANNOUNCEMENT_PANEL.get().defaultBlockState().setValue(AnnouncementPanelBlock.FACING, Direction.SOUTH)
            .setValue(AnnouncementPanelBlock.WALL, true);
        BlockState map = SkylinersRegistry.FLIGHT_MAP.get().defaultBlockState().setValue(FlightMapBlock.FACING, Direction.SOUTH);
        for (int part = 0; part < TiledPanelBlock.COLUMNS * TiledPanelBlock.ROWS; part++) {
            int column = part % TiledPanelBlock.COLUMNS;
            int y = top - part / TiledPanelBlock.COLUMNS;
            set(panelLeft - column, y, z - 1, panel.setValue(TiledPanelBlock.PART, part));
            set(mapLeft - column, y, z - 1, map.setValue(TiledPanelBlock.PART, part));
        }
        linkAnnouncementPanel(new BlockPos(panelLeft, top, z - 1), autopilot);
        return true;
    }

    private boolean onBulkhead(int left, int top, int z) {
        for (int row = 0; row < TiledPanelBlock.ROWS; row++) {
            if (!openBeforeBulkhead(left, top - row, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean openBeforeBulkhead(int left, int y, int z) {
        for (int column = 0; column < TiledPanelBlock.COLUMNS; column++) {
            if (!isOpen(left - column, y, z - 1) || !isPlainHull(left - column, y, z)) {
                return false;
            }
        }
        return true;
    }

    private void selfDestructButton(int deck, int z, BlockPos autopilot) {
        int y = deck + 1 + SELF_DESTRUCT_RAISE;
        for (int side : new int[]{1, -1}) {
            BlockPos at = onSideWall(y, z, side);
            if (at != null) {
                selfDestructButtonAt(at, side > 0 ? Direction.EAST : Direction.WEST, autopilot);
                return;
            }
        }
        BlockPos at = besideDoor(y, z, 1);
        if (at == null) {
            at = besideDoor(y, z, -1);
        }
        if (at != null) {
            selfDestructButtonAt(at, Direction.SOUTH, autopilot);
        }
    }

    private void selfDestructButtonAt(BlockPos at, Direction facing, BlockPos autopilot) {
        set(at.getX(), at.getY(), at.getZ(), SelfDestructFitting.button(Mount.WALL, facing));
        fittings.put(at, SelfDestructFitting.linkedTo(at, autopilot));
    }

    @Nullable
    private BlockPos onSideWall(int y, int z, int side) {
        int hull = (int) Math.ceil(WIDTH / 2 * scale) + 1;
        for (int row : new int[]{z - 2, z - 3}) {
            BlockPos spot = againstSide(y, row, side, hull);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    @Nullable
    private BlockPos againstSide(int y, int row, int side, int hull) {
        for (int x = side; Math.abs(x) < hull && isOpen(x, y, row); x += side) {
            if (isPlainHull(x + side, y, row)) {
                return new BlockPos(x, y, row);
            }
        }
        return null;
    }

    @Nullable
    private BlockPos besideDoor(int y, int z, int side) {
        int hull = (int) Math.ceil(WIDTH / 2 * scale) + 1;
        int from = side > 0 ? COCKPIT_DOOR_LEFT + CockpitDoorBlock.COLUMNS : COCKPIT_DOOR_LEFT - 1;
        for (int x = from; Math.abs(x) <= hull; x += side) {
            if (isOpen(x, y, z - 1) && isPlainHull(x, y, z)) {
                return new BlockPos(x, y, z - 1);
            }
        }
        return null;
    }

    private boolean announcementPanelAt(int y, int seatZ, BlockPos autopilot) {
        for (int back = seatZ; back < seatZ + AnnouncementPanelBlock.ROWS; back++) {
            if (announcementPanelFits(y, back)) {
                hangAnnouncementPanel(y, back, back > seatZ, autopilot);
                return true;
            }
        }
        return false;
    }

    private boolean announcementPanelFits(int y, int back) {
        int left = -(AnnouncementPanelBlock.COLUMNS / 2);
        int front = back - AnnouncementPanelBlock.ROWS + 1;
        if (!fitsOver(left, y, front, AnnouncementPanelBlock.COLUMNS, AnnouncementPanelBlock.ROWS)) {
            return false;
        }
        for (int z = front; z <= back; z++) {
            if (mount(left, y + 1, z, AnnouncementPanelBlock.COLUMNS) > ANNOUNCEMENT_PANEL_MOUNT) {
                return false;
            }
        }
        return true;
    }

    private void hangAnnouncementPanel(int y, int back, boolean reversed, BlockPos autopilot) {
        int left = -(AnnouncementPanelBlock.COLUMNS / 2);
        int front = back - AnnouncementPanelBlock.ROWS + 1;
        for (int z = front; z <= back; z++) {
            for (int x = left; x < left + AnnouncementPanelBlock.COLUMNS; x++) {
                boxIn(x, y + 1, z);
            }
        }
        BlockState panel = SkylinersRegistry.ANNOUNCEMENT_PANEL.get().defaultBlockState().setValue(AnnouncementPanelBlock.FACING, Direction.NORTH)
            .setValue(AnnouncementPanelBlock.REVERSED, reversed);
        for (int part = 0; part < AnnouncementPanelBlock.COLUMNS * AnnouncementPanelBlock.ROWS; part++) {
            set(left + part % AnnouncementPanelBlock.COLUMNS, y, back - part / AnnouncementPanelBlock.COLUMNS, panel.setValue(AnnouncementPanelBlock.PART, part));
        }
        linkAnnouncementPanel(new BlockPos(left, y, back), autopilot);
    }

    private void linkAnnouncementPanel(BlockPos origin, BlockPos autopilot) {
        fittings.put(origin, (blockEntity, rotation) -> {
            if (blockEntity instanceof AnnouncementPanelBlockEntity linked) {
                linked.configure(autopilot.subtract(origin).rotate(rotation));
            }
        });
    }

    private boolean fitsOver(int left, int y, int z, int columns, int rows) {
        for (int row = 0; row < rows; row++) {
            if (!fits(left, y, z + row, columns, 1)) {
                return false;
            }
        }
        return true;
    }

    private int mount(int left, int y, int z, int columns) {
        int most = 0;
        for (int x = left; x < left + columns; x++) {
            int rows = 0;
            while (isOpen(x, y + rows, z)) {
                rows++;
            }
            most = Math.max(most, rows);
        }
        return most;
    }

    private void boxIn(int x, int y, int z) {
        for (int up = y; isOpen(x, up, z); up++) {
            set(x, up, z, palette.hull());
        }
    }

    private boolean fits(int left, int bottom, int z, int columns, int rows) {
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                if (!isOpen(left + column, bottom + row, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void autopilot(BlockPos at, List<BlockPos> controls) {
        set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.AUTOPILOT.get().defaultBlockState().setValue(AutopilotBlock.FACING, Direction.NORTH));
        AutopilotBlockEntity.Channel[] engineChannels = {
            AutopilotBlockEntity.Channel.ENGINE_1, AutopilotBlockEntity.Channel.ENGINE_2,
            AutopilotBlockEntity.Channel.ENGINE_3, AutopilotBlockEntity.Channel.ENGINE_4
        };
        fittings.put(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof AutopilotBlockEntity autopilot) {
                Map<AutopilotBlockEntity.Channel, List<BlockPos>> channels = new EnumMap<>(AutopilotBlockEntity.Channel.class);
                for (int i = 0; i < ENGINE_STATIONS.length; i++) {
                    channels.put(engineChannels[i], engineRelays.getOrDefault(ENGINE_STATIONS[i], List.of()));
                }
                channels.putAll(jetRelays);
                channels.put(AutopilotBlockEntity.Channel.STEER_LEFT, steerRelays.getOrDefault(TillerBlock.LEFT, List.of()));
                channels.put(AutopilotBlockEntity.Channel.STEER_RIGHT, steerRelays.getOrDefault(TillerBlock.RIGHT, List.of()));
                channels.put(AutopilotBlockEntity.Channel.BRAKES, brakeRelays);
                Map<AutopilotBlockEntity.Channel, List<BlockPos>> turned = new EnumMap<>(AutopilotBlockEntity.Channel.class);
                channels.forEach((channel, relays) -> turned.put(channel, offsets(at, relays, rotation)));
                autopilot.configure(turned, offsets(at, controls, rotation), at.getY() - ground);
                autopilot.wireGear(gearLever == null ? null : gearLever.subtract(at).rotate(rotation));
                autopilot.wireAssembler(assemblerAt == null ? null : assemblerAt.subtract(at).rotate(rotation));
                List<BlockPos> frame = offsets(at, frameCorners(), rotation);
                autopilot.frame(frame.get(0), frame.get(1));
                Map<AutopilotBlockEntity.Channel, List<BlockPos>> turnedSurfaces = new EnumMap<>(AutopilotBlockEntity.Channel.class);
                surfaces.forEach((channel, blocks) -> turnedSurfaces.put(channel, offsets(at, blocks, rotation)));
                autopilot.wireSurfaces(turnedSurfaces, surfacePanels(at));
            }
        });
    }

    private List<BlockPos> frameCorners() {
        BlockPos min = null;
        BlockPos max = null;
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            if (!cell.getValue().isAir()) {
                min = min == null ? cell.getKey() : BlockPos.min(min, cell.getKey());
                max = max == null ? cell.getKey() : BlockPos.max(max, cell.getKey());
            }
        }
        return min == null ? List.of(BlockPos.ZERO, BlockPos.ZERO) : List.of(min, max);
    }

    private static List<BlockPos> offsets(BlockPos from, List<BlockPos> positions, Rotation rotation) {
        return positions.stream().map(pos -> pos.subtract(from).rotate(rotation)).toList();
    }

    private void groundControls(BlockPos tiller, BlockPos brake) {
        set(tiller.getX(), tiller.getY(), tiller.getZ(), SkylinersRegistry.TILLER.get().defaultBlockState().setValue(TillerBlock.FACING, Direction.NORTH));
        fittings.put(tiller, (blockEntity, rotation) -> {
            if (blockEntity instanceof LinkedControlBlockEntity control) {
                control.configure(Map.of(
                    TillerBlock.LEFT, offsets(tiller, steerRelays.getOrDefault(TillerBlock.LEFT, List.of()), rotation),
                    TillerBlock.RIGHT, offsets(tiller, steerRelays.getOrDefault(TillerBlock.RIGHT, List.of()), rotation)
                ));
            }
        });
        set(brake.getX(), brake.getY(), brake.getZ(), SkylinersRegistry.PARKING_BRAKE.get().defaultBlockState().setValue(ParkingBrakeBlock.FACING, Direction.NORTH));
        fittings.put(brake, (blockEntity, rotation) -> {
            if (blockEntity instanceof LinkedControlBlockEntity control) {
                control.configure(Map.of(ParkingBrakeBlock.BRAKES, offsets(brake, brakeRelays, rotation)));
            }
        });
    }

    private void controlJets() {
        if (palette.engine().isEmpty()) {
            return;
        }
        BlockState down = AirframePalette.with(palette.engine().get(), "facing", "down");
        BlockState up = AirframePalette.with(palette.engine().get(), "facing", "up");
        for (int side : new int[]{1, -1}) {
            for (double station : TAIL_JET_STATIONS) {
                double tailX = station * STABILIZER_HALF_SPAN;
                double tailChord = lerp(STABILIZER_ROOT_CHORD, STABILIZER_TIP_CHORD, station);
                int x = side * (int) Math.round(tailX * scale);
                int z = (int) Math.round((STABILIZER_ROOT_LEADING_EDGE + STABILIZER_SWEEP * tailX + tailChord / 2) * scale);
                jetPair(x, z, down, up, AutopilotBlockEntity.Channel.PITCH_UP, AutopilotBlockEntity.Channel.PITCH_DOWN);
            }
            for (double station : WING_JET_STATIONS) {
                double wingX = station * WING_HALF_SPAN;
                double wingChord = lerp(WING_ROOT_CHORD, WING_TIP_CHORD, station);
                int x = side * (int) Math.round(wingX * scale);
                int z = (int) Math.round((wingLeadingEdge(wingX) + wingChord / 2) * scale);
                jetPair(x, z, down, up,
                    side > 0 ? AutopilotBlockEntity.Channel.ROLL_RIGHT : AutopilotBlockEntity.Channel.ROLL_LEFT,
                    side > 0 ? AutopilotBlockEntity.Channel.ROLL_LEFT : AutopilotBlockEntity.Channel.ROLL_RIGHT);
            }
        }
    }

    private void jetPair(int x, int z, BlockState down, BlockState up, AutopilotBlockEntity.Channel downChannel,
                         AutopilotBlockEntity.Channel upChannel) {
        IntSummaryStatistics rows = IntStream.range(-1, JET_POD_LENGTH - 1).flatMap(along -> rowsAt(x, z + along)).summaryStatistics();
        int top = rows.getMax();
        int bottom = rows.getMin();
        if (rows.getCount() == 0 || !podRoom(x, top + 1, z) || !podRoom(x, bottom - 1, z)) {
            return;
        }
        for (int along = -1; along < JET_POD_LENGTH - 1; along++) {
            for (int y = bottom; y <= top; y++) {
                set(x, y, z + along, palette.hull());
            }
        }
        podRow(x, top + 1, z, Half.TOP);
        podRow(x, bottom - 1, z, Half.BOTTOM);
        jet(new BlockPos(x, top + 1, z), down, new BlockPos(x, top, z), downChannel);
        jet(new BlockPos(x, bottom - 1, z + 1), up, new BlockPos(x, bottom, z + 1), upChannel);
    }

    private IntStream rowsAt(int x, int z) {
        return IntStream.range(-64, (int) (64 * scale)).filter(y -> has(x, y, z));
    }

    private boolean podRoom(int x, int y, int z) {
        return IntStream.range(-1, JET_POD_LENGTH - 1).noneMatch(along -> has(x, y, z + along));
    }

    private void podRow(int x, int y, int z, Half half) {
        BlockState fairing = SkylinersRegistry.AIRFRAME_FAIRING.get().defaultBlockState().setValue(FairingBlock.HALF, half);
        set(x, y, z - 1, fairing.setValue(FairingBlock.FACING, Direction.NORTH));
        for (int along = 0; along < JET_POD_LENGTH - 2; along++) {
            set(x, y, z + along, palette.hull());
        }
        set(x, y, z + JET_POD_LENGTH - 2, fairing.setValue(FairingBlock.FACING, Direction.SOUTH));
    }

    private void jet(BlockPos at, BlockState thruster, BlockPos relay, AutopilotBlockEntity.Channel channel) {
        set(at.getX(), at.getY(), at.getZ(), thruster);
        fullThrust(at, EngineFlames.NONE);
        set(relay.getX(), relay.getY(), relay.getZ(), SkylinersRegistry.HULL_RELAY.get().defaultBlockState());
        jetRelays.computeIfAbsent(channel, ignored -> new ArrayList<>()).add(relay);
    }

    private void engine(double x) {
        double front = nacelleFront(Math.abs(x));
        double centreY = nacelleY(Math.abs(x));
        int reach = (int) Math.ceil(NACELLE_RADIUS * scale) + 1;
        int centreX = (int) Math.round(x * scale);
        int centreYb = (int) Math.floor(centreY * scale);
        int firstZ = (int) Math.floor(front * scale);
        int lastZ = (int) Math.ceil((front + NACELLE_LENGTH) * scale);
        for (int z = firstZ; z <= lastZ; z++) {
            for (int y = centreYb - reach; y <= centreYb + reach; y++) {
                for (int xb = centreX - reach; xb <= centreX + reach; xb++) {
                    nacelleCell(x, centreY, front, xb, y, z);
                }
            }
        }
        engineRelays.getOrDefault(x, List.of()).stream()
            .min(Comparator.comparingDouble(relay -> Math.hypot(relay.getX() - x * scale, relay.getY() - centreY * scale)))
            .ifPresent(core -> layEngineCore(core, x, centreY, front));
        int pylonFrom = (int) Math.floor((front + 1.5) * scale);
        int pylonTo = (int) Math.floor((front + NACELLE_LENGTH - 1) * scale);
        int pylonTop = (int) Math.ceil(wingY(Math.abs(x)) * scale);
        for (int z = pylonFrom; z <= pylonTo; z++) {
            int y = centreYb;
            while (has(centreX, y, z)) {
                y++;
            }
            for (; y < pylonTop && !has(centreX, y, z); y++) {
                set(centreX, y, z, palette.hull());
            }
        }
        roundNacelle(x, centreY, front);
    }

    private void nacelleCell(double x, double centreY, double front, int xb, int y, int z) {
        if (!inNacelle(x, centreY, front, xb, y, z)) {
            return;
        }
        BlockState state = palette.hull();
        if (!inNacelle(x, centreY, front, xb, y, z - 1)) {
            if (inMouth(x, centreY, front, xb, y, z)) {
                state = palette.intake();
            }
        } else if (!inNacelle(x, centreY, front, xb, y, z + 1)) {
            double radius = nacelleRadius((z + 0.5) / scale - front);
            double off = Math.hypot(xb / scale - x, (y + 0.5) / scale - centreY);
            if (off <= Math.max(0.85 * radius, 0.5 / scale)) {
                state = palette.engine().orElse(palette.intake());
                if (palette.engine().isPresent()) {
                    fullThrust(new BlockPos(xb, y, z), SkylinersConfig.ENGINE_FLAMES.get());
                    set(xb, y, z - 1, SkylinersRegistry.THRUST_RELAY.get().defaultBlockState());
                    engineRelays.computeIfAbsent(x, ignored -> new ArrayList<>()).add(new BlockPos(xb, y, z - 1));
                }
            }
        }
        set(xb, y, z, state);
    }

    private void layEngineCore(BlockPos core, double x, double centreY, double front) {
        set(core.getX(), core.getY(), core.getZ(),
            SkylinersRegistry.ENGINE_CORE.get().defaultBlockState().setValue(EngineCoreBlock.FACING, Direction.NORTH));
        fitIntake(core, x, centreY, front);
    }

    private void fitIntake(BlockPos core, double x, double centreY, double front) {
        int face = (int) Math.ceil(front * scale - 0.5);
        EngineCoreBlockEntity.Intake intake = new EngineCoreBlockEntity.Intake(
            (float) (core.getZ() + 0.5 - face),
            (float) (x * scale - core.getX()),
            (float) (centreY * scale - core.getY() - 0.5),
            (float) (NACELLE_RADIUS * scale),
            (float) (INTAKE_MOUTH * NACELLE_RADIUS * scale)
        );
        fittings.put(core, (blockEntity, rotation) -> {
            if (blockEntity instanceof EngineCoreBlockEntity engine) {
                engine.configure(intake);
            }
        });
    }

    private void roundNacelle(double x, double centreY, double front) {
        BlockState shell = SkylinersRegistry.AIRFRAME_SHELL.get().defaultBlockState();
        int reach = (int) Math.ceil(NACELLE_RADIUS * scale) + 2;
        int centreX = (int) Math.round(x * scale);
        int centreYb = (int) Math.floor(centreY * scale);
        Map<BlockPos, BlockState> shaped = new HashMap<>();
        for (int z = (int) Math.floor(front * scale); z <= Math.ceil((front + NACELLE_LENGTH) * scale); z++) {
            double along = (z + 0.5) / scale - front;
            if (along < 0 || along > NACELLE_LENGTH) {
                continue;
            }
            for (int y = centreYb - reach; y <= centreYb + reach; y++) {
                for (int xb = centreX - reach; xb <= centreX + reach; xb++) {
                    shapeNacelleCell(x, centreY, front, new BlockPos(xb, y, z), shell, shaped);
                }
            }
        }
        shaped.forEach((pos, state) -> set(pos.getX(), pos.getY(), pos.getZ(), state));
    }

    private void shapeNacelleCell(double x, double centreY, double front, BlockPos pos, BlockState shell,
                                  Map<BlockPos, BlockState> shaped) {
        int xb = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        int shape = nacelleShape(x, centreY, front, xb, y, z);
        boolean surface = inNacelle(x, centreY, front, xb, y, z)
            ? stateAt(xb, y, z).is(palette.hull().getBlock()) && openSurface(x, centreY, front, pos)
            : shape > ShellGeometry.WHOLE && !has(xb, y, z)
                && (inNacelle(x, centreY, front, xb - 1, y, z) || inNacelle(x, centreY, front, xb + 1, y, z));
        if (surface) {
            shaped.put(pos, ShellBlock.withShape(shell, Math.max(shape, ShellGeometry.WHOLE)));
        }
    }

    private boolean openSurface(double x, double centreY, double front, BlockPos pos) {
        boolean open = false;
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!inNacelle(x, centreY, front, next.getX(), next.getY(), next.getZ())) {
                if (has(next.getX(), next.getY(), next.getZ())) {
                    return false;
                }
                open = true;
            }
        }
        return open;
    }

    private int nacelleShape(double x, double centreY, double front, int xb, int y, int z) {
        double along = (z + 0.5) / scale - front;
        double dx = xb / scale - x;
        double dy = (y + 0.5) / scale - centreY;
        double off = Math.hypot(dx, dy);
        if (off < 1e-9) {
            return ShellGeometry.WHOLE;
        }
        double taper = nacelleTaper(along);
        double length = Math.sqrt(1 + taper * taper);
        double nx = dx / off / length;
        double ny = dy / off / length;
        double nz = taper / length;
        double skin = (nacelleRadius(along) - off) / length * scale;
        return ShellGeometry.cut(nx, ny, nz, 0.5 + nx * skin, 0.5 + ny * skin, 0.5 + nz * skin);
    }

    private void fullThrust(BlockPos thruster, EngineFlames flames) {
        fittings.put(thruster, Thrusters.fullThrust(flames));
    }

    private boolean inMouth(double x, double centreY, double front, int xb, int y, int z) {
        return Math.hypot(xb / scale - x, (y + 0.5) / scale - centreY) <= INTAKE_MOUTH * NACELLE_RADIUS
            && inNacelle(x, centreY, front, xb - 1, y, z) && inNacelle(x, centreY, front, xb + 1, y, z)
            && inNacelle(x, centreY, front, xb, y - 1, z) && inNacelle(x, centreY, front, xb, y + 1, z);
    }

    private boolean inNacelle(double x, double centreY, double front, int xb, int y, int z) {
        double radius = nacelleRadius((z + 0.5) / scale - front);
        double dx = xb / scale - x;
        double dy = (y + 0.5) / scale - centreY;
        return radius > 0 && dx * dx + dy * dy <= radius * radius;
    }

    private void door(int side, double station, int bottom, int rows, PlugDoorBlock.Hinge hinge) {
        int fore = (int) Math.round(station * scale);
        Direction out = side > 0 ? Direction.EAST : Direction.WEST;
        int outer = 0;
        for (int z = fore; z < fore + PlugDoorBlock.COLUMNS; z++) {
            for (int y = bottom; y < bottom + rows; y++) {
                int x = side * ((int) Math.ceil(WIDTH / 2 * scale) + 1);
                while (x != 0 && !inFuselage(x, y, z)) {
                    x -= side;
                }
                if (Math.abs(x) > Math.abs(outer)) {
                    outer = x;
                }
            }
        }
        HullDoor door = new HullDoor(side, fore, bottom, outer, rows);
        hullDoors.add(door);
        Direction right = out.getCounterClockWise();
        BlockState part = SkylinersRegistry.PLUG_DOOR.get().defaultBlockState()
            .setValue(PlugDoorBlock.FACING, out)
            .setValue(PlugDoorBlock.HINGE, hinge);
        for (int column = 0; column < PlugDoorBlock.COLUMNS; column++) {
            BlockPos foot = door.controller().relative(right, column);
            int z = foot.getZ();
            doorwayFloors.add(new BlockPos(outer, bottom - 1, z));
            for (int row = 0; row < rows; row++) {
                int y = bottom + row;
                cutDoorway(side, outer, y, z, row == 0);
                for (int x = outer; row == 0 && x != 0 && !has(x, y - 1, z); x -= side) {
                    set(x, y - 1, z, palette.hull());
                }
                set(outer, y, z, part.setValue(PlugDoorBlock.COLUMN, column).setValue(PlugDoorBlock.ROW, row));
            }
        }
        for (int y = bottom; y <= bottom + rows; y++) {
            for (int z = fore - 1; z <= fore + PlugDoorBlock.COLUMNS; z++) {
                boolean frame = y == bottom + rows || z == fore - 1 || z == fore + PlugDoorBlock.COLUMNS;
                if (frame && !has(outer, y, z)) {
                    set(outer, y, z, palette.hull());
                }
            }
        }
    }

    private void cutDoorway(int side, int outer, int y, int z, boolean bottomRow) {
        for (int x = outer - side; x != 0 && has(x, y, z) && !isOpen(x, y, z); x -= side) {
            set(x, y, z, Blocks.AIR.defaultBlockState());
            if (bottomRow) {
                doorwayFloors.add(new BlockPos(x, y - 1, z));
            }
        }
    }

    private void landingGear() {
        ground = groundRow();
        double balance = centreOfMassZ();
        strut(0, (int) Math.round(NOSE_GEAR_Z * scale), ground, true);
        for (double[] gear : MAIN_GEAR) {
            int x = (int) Math.round(gear[0] * scale);
            int z = (int) Math.round(balance + gear[1] * scale);
            strut(x, z, ground, false);
            strut(-x, z, ground, false);
        }
        minY = Math.min(minY, ground);
    }

    private int groundRow() {
        return minY - Math.max(2, (int) Math.round(GROUND_CLEARANCE * scale));
    }

    @Nullable
    private HullDoor boardingDoor() {
        int fore = (int) Math.round(PASSENGER_DOORS[0] * scale);
        return hullDoors.stream()
            .filter(door -> door.side() < 0 && door.fore() == fore && door.bottom() == floorY + 1)
            .findFirst()
            .orElse(null);
    }

    private record StairBay(int start, int length) {
    }

    private void stairBay() {
        HullDoor served = boardingDoor();
        if (served == null) {
            return;
        }
        int rise = floorY + 1 - groundRow();
        Direction out = served.side() > 0 ? Direction.EAST : Direction.WEST;
        BlockPos[] rows = stairRows(served);
        int start = 0;
        for (BlockPos row : rows) {
            int in = 0;
            while (in < STAIR_MOUTH_SEARCH && !isOpen(row.relative(out, -in))) {
                in++;
            }
            start = Math.max(start, in);
        }
        int room = 0;
        while (open(rows, out, start + room)) {
            room++;
        }
        int sections = AirstairFlight.sectionsFor(rise, room);
        if (start >= STAIR_MOUTH_SEARCH || sections == 0) {
            return;
        }
        int length = (int) Math.ceil(AirstairFlight.bayLength(rise, sections));
        Direction right = out.getCounterClockWise();
        for (int in = start; in <= start + length; in++) {
            for (int column = -1; column <= AirstairFlight.WIDTH; column++) {
                BlockPos at = rows[0].relative(right, column).relative(out, -in);
                boolean channel = in < start + length && column >= 0 && column < AirstairFlight.WIDTH;
                wall(channel ? at.below() : at);
            }
        }
        stairBay = new StairBay(start, length);
    }

    private BlockPos[] stairRows(HullDoor served) {
        Direction right = (served.side() > 0 ? Direction.EAST : Direction.WEST).getCounterClockWise();
        BlockPos door = served.controller();
        BlockPos row = new BlockPos(door.getX(), floorY - 1, door.getZ());
        return new BlockPos[]{row, row.relative(right)};
    }

    private boolean open(BlockPos[] rows, Direction out, int in) {
        for (BlockPos row : rows) {
            if (!isOpen(row.relative(out, -in))) {
                return false;
            }
        }
        return true;
    }

    private boolean isOpen(BlockPos pos) {
        return isOpen(pos.getX(), pos.getY(), pos.getZ());
    }

    private void wall(BlockPos pos) {
        if (isOpen(pos)) {
            set(pos.getX(), pos.getY(), pos.getZ(), palette.hull());
        }
    }

    private void boardingStairs() {
        HullDoor served = boardingDoor();
        if (served == null) {
            return;
        }
        int row = floorY + 2;
        int panelZ = served.fore() + PlugDoorBlock.COLUMNS;
        int panelX = served.outer();
        if (!has(panelX, row, panelZ)) {
            return;
        }
        set(panelX, row, panelZ, SkylinersRegistry.AIRSTAIR_CONTROLLER.get().defaultBlockState());
        BlockState button = SkylinersRegistry.AIRSTAIR_BUTTON.get().defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL);
        if (isOpen(panelX + 1, row, panelZ)) {
            set(panelX + 1, row, panelZ, button.setValue(ButtonBlock.FACING, Direction.EAST));
        }
        if (!has(panelX - 1, row, panelZ)) {
            set(panelX - 1, row, panelZ, button.setValue(ButtonBlock.FACING, Direction.WEST));
        }
        BlockPos controller = new BlockPos(panelX, row, panelZ);
        int rise = floorY + 1 - ground;
        int fitting = stairBay == null ? 0 : AirstairFlight.sectionsFor(rise, stairBay.length());
        int sections = fitting == 0 ? AirstairFlight.FEWEST_SECTIONS : fitting;
        List<AirstairControllerBlockEntity.Step> hatch = stairHatch(served, controller);
        int length = laidStairs(served, rise);
        if (length < AirstairFlight.shortest(rise, sections)) {
            length = 0;
        }
        for (AirstairControllerBlockEntity.Step part : length > 0 ? hatch : List.<AirstairControllerBlockEntity.Step>of()) {
            BlockPos at = controller.offset(part.offset());
            set(at.getX(), at.getY(), at.getZ(), Blocks.AIR.defaultBlockState());
        }
        layStairs(served, length);
        float inset = hatchInset(served);
        BlockPos servedDoor = served.controller().subtract(controller);
        int laid = length;
        fittings.put(controller, (blockEntity, rotation) -> {
            if (blockEntity instanceof AirstairBlockEntity airstairs) {
                airstairs.configure(servedDoor.rotate(rotation), rise, laid, sections, inset,
                    hatch.stream().map(part -> turnedStep(part, blockEntity, rotation)).toList());
            }
        });

        int noseZ = (int) Math.round(NOSE_GEAR_Z * scale);
        int callY = ground + 2;
        if (stateAt(0, callY, noseZ).is(palette.gear().getBlock()) && !has(0, callY, noseZ - 1)) {
            set(0, callY, noseZ - 1, SkylinersRegistry.AIRSTAIR_CALL_BUTTON.get().defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH));
            callButton = new BlockPos(0, callY, noseZ - 1);
        }
    }

    private static AirstairControllerBlockEntity.Step turnedStep(AirstairControllerBlockEntity.Step part,
                                                                 BlockEntity blockEntity, Rotation rotation) {
        BlockPos offset = part.offset().rotate(rotation);
        BlockState turned = part.state().rotate(blockEntity.getLevel(), blockEntity.getBlockPos().offset(offset), rotation);
        return new AirstairControllerBlockEntity.Step(offset, turned);
    }

    private List<AirstairControllerBlockEntity.Step> stairHatch(HullDoor served, BlockPos controller) {
        if (stairBay == null) {
            return List.of();
        }
        Direction out = served.side() > 0 ? Direction.EAST : Direction.WEST;
        List<AirstairControllerBlockEntity.Step> hatch = new ArrayList<>();
        for (BlockPos row : stairRows(served)) {
            for (int in = -1; in < stairBay.start(); in++) {
                BlockPos at = row.relative(out, -in);
                BlockState skin = cells.get(at);
                if (skin != null && !skin.isAir()) {
                    hatch.add(new AirstairControllerBlockEntity.Step(at.subtract(controller), skin));
                }
            }
        }
        return List.copyOf(hatch);
    }

    private int laidStairs(HullDoor served, int rise) {
        for (int down = 1; down < rise; down++) {
            for (int column = 0; column < AirstairFlight.WIDTH; column++) {
                BlockPos step = stairStep(served, down, column);
                if (has(step.getX(), step.getY(), step.getZ()) || has(step.getX(), step.getY() + 1, step.getZ())) {
                    return down - 1;
                }
            }
        }
        return rise - 1;
    }

    private void layStairs(HullDoor served, int length) {
        Direction up = served.side() > 0 ? Direction.WEST : Direction.EAST;
        BlockState block = SkylinersRegistry.AIRSTAIR_STEP.get().defaultBlockState();
        for (int down = 1; down <= length; down++) {
            for (int column = 0; column < AirstairFlight.WIDTH; column++) {
                BlockPos step = stairStep(served, down, column);
                AirstairStepBlock.Edge edge = column == 0 ? AirstairStepBlock.Edge.LEFT : AirstairStepBlock.Edge.RIGHT;
                set(step.getX(), step.getY(), step.getZ(), AirstairStepBlock.step(block, up));
                set(step.getX(), step.getY() + 1, step.getZ(), AirstairStepBlock.guard(block, up, edge));
            }
        }
    }

    private BlockPos stairStep(HullDoor served, int down, int column) {
        Direction out = served.side() > 0 ? Direction.EAST : Direction.WEST;
        return served.controller().relative(out.getCounterClockWise(), column).relative(out, down).below(down);
    }

    private float hatchInset(HullDoor served) {
        double y = (floorY - 0.5) / scale;
        double z = (served.fore() + PlugDoorBlock.COLUMNS / 2.0) / scale;
        double inside = 0;
        double outside = WIDTH;
        for (int halving = 0; halving < 24; halving++) {
            double middle = (inside + outside) / 2;
            if (AirframeShape.inFuselage(middle, y, z)) {
                inside = middle;
            } else {
                outside = middle;
            }
        }
        double face = Math.abs(served.outer()) + 0.5;
        return (float) Math.max(0, face - inside * scale);
    }

    private void doorButtons() {
        BlockState button = SkylinersRegistry.DOOR_BUTTON.get().defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL);
        for (HullDoor door : hullDoors) {
            BlockPos spot = doorButtonSpot(door);
            if (spot != null) {
                set(spot.getX(), spot.getY(), spot.getZ(), button.setValue(ButtonBlock.FACING, door.side() > 0 ? Direction.WEST : Direction.EAST));
            }
        }
    }

    @Nullable
    private BlockPos doorButtonSpot(HullDoor door) {
        for (int y : new int[]{door.bottom() + 1, door.bottom()}) {
            BlockPos spot = doorButtonSpot(door, y);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    @Nullable
    private BlockPos doorButtonSpot(HullDoor door, int y) {
        for (int z : new int[]{door.fore() - 1, door.fore() + PlugDoorBlock.COLUMNS}) {
            int inside = besideWall(door.side(), y, z);
            if (inside != 0 && isOpen(inside, y, z) && isOpen(inside - door.side(), y, z) && isPlainHull(inside + door.side(), y, z)) {
                return new BlockPos(inside, y, z);
            }
        }
        return null;
    }


    @Override
    public Map<BlockPos, Fitting> fittings() {
        return fittings;
    }

    void fit(BlockPos at, Fitting fitting) {
        fittings.put(at, fitting);
    }

    List<WcSigns.Wc> wcs() {
        return wcs;
    }

    private double centreOfMassZ() {
        double mass = 0;
        double moment = 0;
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            double weight = sableMass(cell.getValue());
            mass += weight;
            moment += weight * (cell.getKey().getZ() + 0.5);
        }
        return mass > 0 ? moment / mass : LENGTH * scale / 2;
    }

    private void trimTail() {
        double balance = centreOfMassZ();
        double tailStart = STABILIZER_ROOT_LEADING_EDGE * scale;
        BlockState up = palette.lift(Direction.UP, palette.hull());
        double moment = 0;
        List<BlockPos> tail = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            if (!palette.isLift(cell.getValue()) || !cell.getValue().equals(up)) {
                continue;
            }
            BlockPos pos = cell.getKey();
            moment += pos.getZ() + 0.5 - balance;
            if (pos.getZ() >= tailStart && pos.getX() >= 0) {
                tail.add(pos);
            }
        }
        tail.sort(Comparator.comparingInt((BlockPos pos) -> pos.getZ()).reversed());
        BlockState down = palette.lift(Direction.DOWN, palette.hull());
        for (BlockPos pos : tail) {
            BlockPos mirror = new BlockPos(-pos.getX(), pos.getY(), pos.getZ());
            boolean pair = pos.getX() != 0 && palette.isLift(stateAt(mirror.getX(), mirror.getY(), mirror.getZ()));
            double change = 2 * (pos.getZ() + 0.5 - balance) * (pair ? 2 : 1);
            if (Math.abs(moment - change) >= Math.abs(moment)) {
                continue;
            }
            moment -= change;
            set(pos.getX(), pos.getY(), pos.getZ(), down);
            if (pair) {
                set(mirror.getX(), mirror.getY(), mirror.getZ(), down);
            }
        }
    }

    private void controlSurfaces() {
        Map<AutopilotBlockEntity.Channel, List<BlockPos>> starboard = new EnumMap<>(AutopilotBlockEntity.Channel.class);
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            AutopilotBlockEntity.Channel channel = surface(cell.getKey(), cell.getValue());
            if (channel != null) {
                starboard.computeIfAbsent(channel, ignored -> new ArrayList<>()).add(cell.getKey());
            }
        }
        List<BlockPos> ailerons = starboard.getOrDefault(AutopilotBlockEntity.Channel.ROLL_RIGHT, new ArrayList<>());
        ailerons.sort(Comparator.comparingInt((BlockPos pos) -> pos.getX()).thenComparingInt(BlockPos::getZ).reversed());
        surfaces.put(AutopilotBlockEntity.Channel.ROLL_RIGHT, ailerons);
        surfaces.put(AutopilotBlockEntity.Channel.ROLL_LEFT, ailerons.stream().map(AirframeLayout::mirror).toList());
        for (AutopilotBlockEntity.Channel pitch : ELEVATOR) {
            List<BlockPos> tail = starboard.getOrDefault(pitch, new ArrayList<>());
            tail.sort(Comparator.comparingInt((BlockPos pos) -> pos.getZ()).thenComparingInt(BlockPos::getX).reversed());
            surfaces.put(pitch, tail.stream().flatMap(pos -> Stream.of(pos, mirror(pos))).toList());
        }
    }

    @Nullable
    private AutopilotBlockEntity.Channel surface(BlockPos pos, BlockState state) {
        if (pos.getX() <= 0 || !palette.isLift(state) || !state.equals(stateAt(-pos.getX(), pos.getY(), pos.getZ()))) {
            return null;
        }
        boolean tail = pos.getZ() >= STABILIZER_ROOT_LEADING_EDGE * scale;
        if (!tail && !aileron(pos)) {
            return null;
        }
        for (AutopilotBlockEntity.Channel channel : tail ? ELEVATOR : AILERON) {
            if (state.equals(palette.lift(ControlSurfaces.rest(channel), palette.hull()))) {
                return channel;
            }
        }
        return null;
    }

    private boolean aileron(BlockPos pos) {
        double x = pos.getX() / scale;
        double out = x / WING_HALF_SPAN;
        if (out < AILERON_INBOARD || out > AILERON_OUTBOARD) {
            return false;
        }
        double chordwise = ((pos.getZ() + 0.5) / scale - wingLeadingEdge(x)) / lerp(WING_ROOT_CHORD, WING_TIP_CHORD, out);
        return chordwise >= AILERON_HINGE;
    }

    private List<ControlSurfaces.Panel> surfacePanels(BlockPos at) {
        return panelRuns().stream().map(run -> panel(at, run)).toList();
    }

    private List<PanelRun> panelRuns() {
        List<PanelRun> runs = new ArrayList<>();
        if (surfaces.values().stream().allMatch(List::isEmpty)) {
            return runs;
        }
        Wing wing = new Wing(WING_HALF_SPAN, WING_ROOT_CHORD, WING_TIP_CHORD, AirframeShape::wingLeadingEdge, AirframeShape::wingY);
        Wing tailplane = new Wing(STABILIZER_HALF_SPAN, STABILIZER_ROOT_CHORD, STABILIZER_TIP_CHORD,
            x -> STABILIZER_ROOT_LEADING_EDGE + STABILIZER_SWEEP * x, x -> STABILIZER_Y + STABILIZER_DIHEDRAL * x);
        for (int side : new int[]{1, -1}) {
            runs.addAll(panelRuns(ControlSurfaces.Axis.ROLL, side, side, AILERON_PANEL_FROM, AILERON_PANEL_TO, wing));
            runs.addAll(panelRuns(ControlSurfaces.Axis.PITCH, 1, side, ELEVATOR_PANEL_FROM, ELEVATOR_PANEL_TO, tailplane));
        }
        return runs;
    }

    private record Wing(double halfSpan, double rootChord, double tipChord, DoubleUnaryOperator leadingEdge, DoubleUnaryOperator centreY) {
    }

    private record PanelRun(ControlSurfaces.Axis axis, int way, int side, int from, int to, Wing wing) {
    }

    private List<PanelRun> panelRuns(ControlSurfaces.Axis axis, int way, int side, double from, double to, Wing wing) {
        List<PanelRun> runs = new ArrayList<>();
        int first = (int) Math.ceil(from * wing.halfSpan() * scale);
        int last = (int) Math.floor(to * wing.halfSpan() * scale);
        int widest = Math.max(1, (int) Math.round(MOST_PANEL_SPAN * scale));
        int start = first;
        for (int xb = first + 1; xb <= last + 1; xb++) {
            if (xb > last || xb - start >= widest || trailingBlock(wing, xb) != trailingBlock(wing, start)) {
                runs.add(new PanelRun(axis, way, side, start, xb - 1, wing));
                start = xb;
            }
        }
        return runs;
    }

    private long trailingBlock(Wing wing, int xb) {
        double x = xb / scale;
        double chord = lerp(wing.rootChord(), wing.tipChord(), x / wing.halfSpan());
        int back = (int) Math.floor((wing.leadingEdge().applyAsDouble(x) + chord) * scale - 0.5);
        int row = (int) Math.floor(wing.centreY().applyAsDouble(x) * scale);
        return BlockPos.asLong(0, row, back);
    }

    private ControlSurfaces.Panel panel(BlockPos at, PanelRun run) {
        BlockPos edge = BlockPos.of(trailingBlock(run.wing(), run.from()));
        double up = edge.getY() + 0.5 - (at.getY() + 0.5);
        double ahead = at.getZ() + 0.5 - (edge.getZ() + 1);
        double inner = run.side() * (run.from() - 0.5) - at.getX();
        double outer = run.side() * (run.to() + 0.5) - at.getX();
        return new ControlSurfaces.Panel(run.axis(), run.way(), new Vec3(inner, up, ahead), new Vec3(outer, up, ahead), rows(run),
            palette.lift(Direction.UP, palette.hull()));
    }

    private int rows(PanelRun run) {
        double middle = (run.from() + run.to()) / 2.0 / scale / run.wing().halfSpan();
        return Math.max(1, (int) Math.round(PANEL_CHORD * lerp(run.wing().rootChord(), run.wing().tipChord(), middle) * scale));
    }

    private void panelFloors() {
        BlockState floor = SurfacePanelBlock.toward(SkylinersRegistry.SURFACE_PANEL.get().defaultBlockState(), Direction.NORTH);
        for (PanelRun run : panelRuns()) {
            BlockPos edge = BlockPos.of(trailingBlock(run.wing(), run.from()));
            int rows = rows(run);
            for (int xb = run.from(); xb <= run.to(); xb++) {
                floorRow(new BlockPos(run.side() * xb, edge.getY(), edge.getZ()), rows, floor);
            }
        }
    }

    private void floorRow(BlockPos edge, int rows, BlockState floor) {
        for (int row = 1; row <= rows; row++) {
            BlockPos pos = edge.south(row);
            if (!has(pos.getX(), pos.getY(), pos.getZ())) {
                set(pos.getX(), pos.getY(), pos.getZ(), floor);
            }
        }
    }

    private static BlockPos mirror(BlockPos pos) {
        return new BlockPos(-pos.getX(), pos.getY(), pos.getZ());
    }

    private static double sableMass(BlockState state) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) {
            return 0;
        }
        if (state.is(SABLE_WEIGHTLESS)) {
            return 0;
        }
        if (state.is(SABLE_SUPER_LIGHT)) {
            return 0.25;
        }
        if (state.is(SABLE_SUPER_HEAVY)) {
            return 4;
        }
        if (state.is(SABLE_HEAVY)) {
            return 2;
        }
        return state.is(SABLE_LIGHT) ? 0.5 : 1;
    }

    private static TagKey<Block> sableTag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("sable", name));
    }

    private void strut(int x, int z, int ground, boolean steers) {
        int axle = ground + 1;
        if (palette.wheelMount().isPresent() && palette.tireItem().isPresent()) {
            List<BlockPos> parts = new ArrayList<>();
            for (Direction out : new Direction[]{Direction.EAST, Direction.WEST}) {
                BlockPos at = new BlockPos(x + out.getStepX(), axle, z);
                set(at.getX(), at.getY(), at.getZ(), AirframePalette.with(palette.wheelMount().get(), "facing", out.getSerializedName()));
                parts.add(at);
                Item tire = palette.tireItem().get();
                fittings.put(at, (blockEntity, rotation) -> fitWheel(blockEntity, tire));
                if (steers) {
                    relay(at.relative(out.getClockWise()), steerRelays.computeIfAbsent(TillerBlock.LEFT, ignored -> new ArrayList<>()), parts);
                    relay(at.relative(out.getCounterClockWise()), steerRelays.computeIfAbsent(TillerBlock.RIGHT, ignored -> new ArrayList<>()), parts);
                } else {
                    relay(at.above(), brakeRelays, parts);
                }
            }
            set(x, axle, z, palette.gear());
            parts.add(new BlockPos(x, axle, z));
            int top = leg(x, axle + 1, z, parts);
            if (gearLever != null && top > axle) {
                gearBay(new BlockPos(x, top, z), steers ? Direction.NORTH : x > 0 ? Direction.WEST : Direction.EAST, parts);
            }
            return;
        }
        int tireHalfWidth = (int) Math.round(0.45 * scale);
        int tireHalfLength = (int) Math.round(0.5 * scale);
        int tireHeight = Math.max(1, (int) Math.round(1.1 * scale));
        for (int y = ground; y < ground + tireHeight; y++) {
            for (int dx = -tireHalfWidth; dx <= tireHalfWidth; dx++) {
                for (int dz = -tireHalfLength; dz <= tireHalfLength; dz++) {
                    set(x + dx, y, z + dz, palette.tire());
                }
            }
        }
        leg(x, ground + tireHeight, z, new ArrayList<>());
    }

    private int leg(int x, int y, int z, List<BlockPos> parts) {
        int top = y + 64;
        int last = y - 1;
        for (; y < top && !has(x, y, z); y++) {
            set(x, y, z, palette.gear());
            parts.add(new BlockPos(x, y, z));
            last = y;
        }
        for (; y < top && stateAt(x, y, z).is(SkylinersRegistry.AIRFRAME_SHELL.get()); y++) {
            set(x, y, z, palette.gear());
            parts.add(new BlockPos(x, y, z));
            last = y;
        }
        return last;
    }

    private void relay(BlockPos pos, List<BlockPos> group, List<BlockPos> parts) {
        if (!has(pos.getX(), pos.getY(), pos.getZ())) {
            set(pos.getX(), pos.getY(), pos.getZ(), SkylinersRegistry.THRUST_RELAY.get().defaultBlockState());
            group.add(pos);
            parts.add(pos);
        }
    }

    private void gearBay(BlockPos at, Direction swing, List<BlockPos> parts) {
        set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.GEAR_BAY.get().defaultBlockState().setValue(GearBayBlock.FACING, swing));
        parts.remove(at);
        gearLegs.add(new GearLeg(at, parts));
    }

    private boolean retractableGear() {
        return SkylinersConfig.RETRACTABLE_GEAR.get() && palette.wheelMount().isPresent() && palette.tireItem().isPresent();
    }

    private void wireGear() {
        for (GearLeg leg : gearLegs) {
            List<BlockPos> parts = new ArrayList<>(leg.parts());
            if (callButton != null && callButton.getX() == leg.bay().getX() && Math.abs(callButton.getZ() - leg.bay().getZ()) == 1) {
                parts.add(callButton);
            }
            fittings.put(leg.bay(), (blockEntity, rotation) -> {
                if (blockEntity instanceof GearBayBlockEntity bay) {
                    bay.configure(offsets(leg.bay(), parts, rotation));
                }
            });
        }
        if (gearLever == null) {
            return;
        }
        BlockPos lever = gearLever;
        List<BlockPos> bays = gearLegs.stream().map(GearLeg::bay).toList();
        fittings.put(lever, (blockEntity, rotation) -> {
            if (blockEntity instanceof GearLeverBlockEntity gear) {
                gear.configure(offsets(lever, bays, rotation));
            }
        });
    }

    private void laserTurret() {
        BlockPos nose = lowestBlock(0, (int) Math.round(LASER_TURRET_Z * scale));
        if (laserSwitch == null || nose == null) {
            return;
        }
        List<BlockPos> turrets = new ArrayList<>(List.of(nose));
        for (double station : LASER_TURRET_BELLY_Z) {
            underSkin(0, (int) Math.round(station * scale), 1, turrets);
        }
        for (double out : LASER_TURRET_WING_X) {
            double chord = lerp(WING_ROOT_CHORD, WING_TIP_CHORD, out / WING_HALF_SPAN);
            int z = (int) Math.round((wingLeadingEdge(out) + chord / 2) * scale);
            for (int side : new int[]{1, -1}) {
                underSkin(side * (int) Math.round(out * scale), z, side, turrets);
            }
        }
        BlockState turret = SkylinersRegistry.LASER_TURRET.get().defaultBlockState().setValue(LaserTurretBlock.FACING, Direction.NORTH);
        turrets.forEach(at -> set(at.getX(), at.getY(), at.getZ(), turret));
        BlockPos button = laserSwitch;
        fittings.put(button, (blockEntity, rotation) -> {
            if (blockEntity instanceof LaserSwitchBlockEntity laser) {
                laser.configure(offsets(button, turrets, rotation));
            }
        });
    }

    private void underSkin(int x, int z, int side, List<BlockPos> turrets) {
        IntStream.rangeClosed(0, TURRET_WIGGLE).boxed()
            .flatMap(reach -> Stream.of(new int[]{x, z + reach}, new int[]{x, z - reach}, new int[]{x - side * reach, z}, new int[]{x + side * reach, z}))
            .map(spot -> skinUnder(spot[0], spot[1]))
            .filter(Objects::nonNull)
            .findFirst()
            .ifPresent(turrets::add);
    }

    @Nullable
    private BlockPos skinUnder(int x, int z) {
        BlockPos at = lowestBlock(x, z);
        return at != null && stateAt(at.getX(), at.getY(), at.getZ()).is(palette.hull().getBlock()) ? at : null;
    }

    @Nullable
    private BlockPos lowestBlock(int x, int z) {
        for (int y = minY; y < minY + COLUMN_SEARCH; y++) {
            if (has(x, y, z)) {
                return new BlockPos(x, y, z);
            }
        }
        return null;
    }

    private record GearLeg(BlockPos bay, List<BlockPos> parts) {
    }

    private static void fitWheel(BlockEntity mount, Item tire) {
        if (mount.getLevel() == null) {
            return;
        }
        HolderLookup.Provider registries = mount.getLevel().registryAccess();
        CompoundTag data = mount.saveWithoutMetadata(registries);
        data.put("CurrentStack", new ItemStack(tire).save(registries));
        data.putInt("ScrollValue", SUSPENSION_STRENGTH);
        mount.loadWithComponents(data, registries);
    }

    private void assembler() {
        palette.assembler().ifPresent(this::placeAssembler);
    }

    private void placeAssembler(BlockState state) {
        if (assemblerSpot != null && isOpen(assemblerSpot.getX(), assemblerSpot.getY(), assemblerSpot.getZ())) {
            set(assemblerSpot.getX(), assemblerSpot.getY(), assemblerSpot.getZ(), state);
            assemblerAt = assemblerSpot;
            return;
        }
        for (int z = (int) Math.round(0.7 * NOSE_LENGTH * scale); z < LENGTH * scale; z++) {
            if (isOpen(0, floorY + 1, z) && isCabinFloor(0, floorY, z)) {
                set(0, floorY + 1, z, state);
                assemblerAt = new BlockPos(0, floorY + 1, z);
                return;
            }
        }
    }

    private void cabinControls() {
        wire(cabinLights, state -> state.hasProperty(Brightness.PROPERTY) && !(state.getBlock() instanceof CabinControlBlock));
        wire(windowShades, CabinWindowBlock::isPane);
    }

    private void wire(@Nullable BlockPos control, Predicate<BlockState> works) {
        if (control == null) {
            return;
        }
        List<BlockPos> targets = frontToBack(works);
        fittings.put(control, (blockEntity, rotation) -> {
            if (blockEntity instanceof CabinControlBlockEntity cabinControl) {
                cabinControl.configure(offsets(control, targets, rotation));
            }
        });
    }

    private List<BlockPos> frontToBack(Predicate<BlockState> test) {
        return cells.entrySet().stream()
            .filter(cell -> test.test(cell.getValue()))
            .map(Map.Entry::getKey)
            .sorted(Comparator.comparingInt((BlockPos pos) -> pos.getZ()).thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX))
            .toList();
    }

    private AirframeLayout lifted() {
        Map<BlockPos, BlockState> moved = new HashMap<>(cells.size() * 2);
        cells.forEach((pos, state) -> moved.put(pos.below(minY), state));
        cells.clear();
        cells.putAll(moved);
        Map<BlockPos, Fitting> movedFittings = new HashMap<>();
        fittings.forEach((pos, fitting) -> movedFittings.put(pos.below(minY), fitting));
        fittings.clear();
        fittings.putAll(movedFittings);
        return this;
    }
}
