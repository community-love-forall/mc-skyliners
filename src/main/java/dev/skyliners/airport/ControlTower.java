package dev.skyliners.airport;

import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlockEntity;
import com.simibubi.create.content.contraptions.elevator.ElevatorPulleyBlockEntity;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.AirframePalette;
import dev.skyliners.block.CabinRailBlock;
import dev.skyliners.block.LiftPanelBlock;
import dev.skyliners.block.LightStripBlock;
import dev.skyliners.block.MotionSensorBlock;
import dev.skyliners.block.NavLightBlock;
import dev.skyliners.block.PilotSeatBlock;
import dev.skyliners.block.TransponderBlockEntity;
import dev.skyliners.block.WideScreenBlock;
import dev.skyliners.radar.MarkerColour;
import dev.skyliners.radar.MarkerIcon;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;

public final class ControlTower {
    private static final int SHAFT = 6;
    private static final int INSIDE = 4;
    private static final int OPS_FLOOR = 40;
    private static final int OPS = 7;
    private static final int CAB_FLOOR = OPS_FLOOR + 5;
    private static final int CAB = 7;
    private static final int WALKWAY = 9;
    private static final int KNEE = CAB_FLOOR + 1;
    private static final int LEAN = CAB_FLOOR + 4;
    private static final int ROOF = CAB_FLOOR + 6;
    private static final int DOME = 4;
    private static final int DOME_MIDDLE = ROOF + 6;
    private static final int MAST_X = 5;
    private static final int MAST_Z = 4;
    private static final int MAST_HEIGHT = 5;
    private static final int WIND_SOCK_Y = ROOF + 3;
    private static final int LIFT_X = -2;
    private static final int PULLEY_Y = OPS_FLOOR + 4;
    private static final int LANE_A = 1;
    private static final int LANE_B = 3;
    private static final int FLIGHT = 5;
    private static final int STRIP_FROM = 4;
    private static final int LIGHT_EVERY = 8;
    private static final int FIRST_LIGHT = 3;
    private static final int BAND_EVERY = 8;
    private static final int ENTRANCE_LEFT = -2;
    private static final int FOUNDATION_DEPTH = 16;
    private static final int LIFT_RPM = 64;
    private static final int ASSEMBLE_AFTER = 40;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final BlockState WALL = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState TRIM = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState MULLION = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState FLOOR = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState CORE_GLASS = Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState();
    private static final BlockState CONSOLE = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState STEP = Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState();
    private static final BlockState DOME_SHELL = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState RAILING = Blocks.IRON_BARS.defaultBlockState();
    private static final BlockState FOUNDATION = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState CANOPY = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final Map<ServerLevel, List<PendingLift>> PENDING = new IdentityHashMap<>();

    private final Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
    private BlockPos transponder = BlockPos.ZERO;
    private final List<Landing> landings = new ArrayList<>();
    private final List<BlockPos> steps = new ArrayList<>();

    private ControlTower() {
    }

    public static ControlTower layout() {
        ControlTower tower = new ControlTower();
        tower.shaft();
        tower.entrance();
        tower.lift();
        tower.stairs();
        tower.equipmentFloor();
        tower.cab();
        tower.roof();
        tower.consoles();
        tower.lighting();
        tower.walkwayDoor();
        tower.instruments();
        tower.headRoom();
        tower.joinRailings();
        return tower;
    }

    private void set(int x, int y, int z, BlockState state) {
        cells.put(new BlockPos(x, y, z), state);
    }

    private static boolean inOctagon(int x, int z, int radius) {
        return Math.abs(x) <= radius && Math.abs(z) <= radius && Math.abs(x) + Math.abs(z) <= radius + radius / 2;
    }

    private static boolean onOctagon(int x, int z, int radius) {
        return inOctagon(x, z, radius) && !inOctagon(x, z, radius - 1);
    }

    private static boolean octagonCorner(int x, int z, int radius) {
        int cut = radius / 2;
        return Math.abs(x) == radius && Math.abs(z) == cut || Math.abs(z) == radius && Math.abs(x) == cut;
    }

    private static List<int[]> octagon(int radius) {
        List<int[]> columns = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            addOctagonRow(columns, x, radius);
        }
        return columns;
    }

    private static void addOctagonRow(List<int[]> columns, int x, int radius) {
        for (int z = -radius; z <= radius; z++) {
            if (inOctagon(x, z, radius)) {
                columns.add(new int[]{x, z});
            }
        }
    }

    private void shaft() {
        for (int[] column : octagon(SHAFT)) {
            set(column[0], 0, column[1], FLOOR);
            for (int y = 1; y < OPS_FLOOR; y++) {
                set(column[0], y, column[1], inside(column[0], column[1]) ? AIR : shaftWall(column[0], y, column[1]));
            }
        }
    }

    private static boolean shaftLight(int x, int y, int z) {
        return Math.abs(x) == INSIDE + 1 && Math.abs(z) == 3 && y >= FIRST_LIGHT && (y - FIRST_LIGHT) % LIGHT_EVERY == 0;
    }

    private static boolean inside(int x, int z) {
        return Math.abs(x) <= INSIDE && Math.abs(z) <= INSIDE;
    }

    private static BlockState shaftWall(int x, int y, int z) {
        if (octagonCorner(x, z, SHAFT)) {
            return TRIM;
        }
        if (shaftLight(x, y, z)) {
            return light();
        }
        boolean strip = Math.abs(z) <= 1 && Math.abs(x) > INSIDE && y >= STRIP_FROM && y < OPS_FLOOR - STRIP_FROM;
        if (strip) {
            return glass();
        }
        return y % BAND_EVERY == 0 && onOctagon(x, z, SHAFT) ? TRIM : WALL;
    }

    private void entrance() {
        int front = -INSIDE - 1;
        for (int x = ENTRANCE_LEFT; x <= ENTRANCE_LEFT + 3; x++) {
            for (int y = 1; y <= 3; y++) {
                set(x, y, front - 1, AIR);
                set(x, y, front, glass());
            }
            set(x, 4, front - 2, CANOPY);
            set(x, 4, front - 3, CANOPY);
        }
        BlockState door = slidingDoor();
        for (int x : new int[]{ENTRANCE_LEFT + 1, ENTRANCE_LEFT + 2}) {
            BlockState leaf = door.setValue(DoorBlock.HINGE, x == ENTRANCE_LEFT + 2 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
            set(x, 1, front, leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(x, 2, front, leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }
        set(ENTRANCE_LEFT + 1, 3, front, TRIM);
        set(ENTRANCE_LEFT + 2, 3, front, TRIM);
        BlockState sensor = SkylinersRegistry.MOTION_SENSOR.get().defaultBlockState()
            .setValue(MotionSensorBlock.FACING, Direction.NORTH).setValue(MotionSensorBlock.SHIFTED, true);
        set(ENTRANCE_LEFT + 2, 3, front - 1, sensor);
    }

    private static BlockState slidingDoor() {
        BlockState glass = create("framed_glass_door");
        BlockState door = glass != null ? glass : Blocks.IRON_DOOR.defaultBlockState();
        return door.setValue(DoorBlock.FACING, Direction.SOUTH);
    }

    private static BlockState ironDoor(DoorHingeSide hinge) {
        return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HINGE, hinge);
    }

    private static BlockState button(Direction facing) {
        return Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, facing);
    }

    private void lift() {
        for (int x = LIFT_X - 2; x <= LIFT_X + 2; x++) {
            liftCoreColumn(x);
        }
        liftLanding(0, "G", "Lobby");
        liftLanding(OPS_FLOOR, "1", "Equipment");
        liftMachinery();
        liftCabin();
    }

    private void liftCoreColumn(int x) {
        for (int z = -2; z <= 2; z++) {
            boolean wall = Math.abs(x - LIFT_X) == 2 || Math.abs(z) == 2;
            for (int y = 1; y < PULLEY_Y; y++) {
                set(x, y, z, wall ? CORE_GLASS : AIR);
            }
            set(x, PULLEY_Y, z, WALL);
        }
    }

    private void liftLanding(int floor, String shortName, String longName) {
        BlockState iron = ironDoor(DoorHingeSide.RIGHT);
        set(LIFT_X, floor + 1, -2, iron.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(LIFT_X, floor + 2, -2, iron.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        set(LIFT_X, floor + 3, -2, AIR);
        BlockState contact = create("elevator_contact");
        if (contact == null) {
            set(LIFT_X - 1, floor + 2, -3, button(Direction.NORTH));
            return;
        }
        set(LIFT_X - 1, floor + 2, -2, AirframePalette.with(contact, "facing", "south"));
        set(LIFT_X - 1, floor + 2, -3, liftPanel(Direction.NORTH));
        landings.add(new Landing(new BlockPos(LIFT_X - 1, floor + 2, -2), shortName, longName));
    }

    private static BlockState liftPanel(Direction facing) {
        return SkylinersRegistry.LIFT_PANEL.get().defaultBlockState().setValue(LiftPanelBlock.FACING, facing);
    }

    public record Landing(BlockPos contact, String shortName, String longName) {
        Landing placed(BlockPos middle, Rotation rotation) {
            return new Landing(middle.offset(contact.rotate(rotation)), shortName, longName);
        }
    }

    private void liftMachinery() {
        BlockState pulley = create("elevator_pulley");
        BlockState motor = create("creative_motor");
        if (pulley == null || motor == null) {
            return;
        }
        set(LIFT_X, PULLEY_Y, 0, AirframePalette.with(pulley, "facing", "north"));
        set(LIFT_X + 1, PULLEY_Y, 0, AirframePalette.with(motor, "facing", "west"));
    }

    private void liftCabin() {
        for (int x = LIFT_X - 1; x <= LIFT_X + 1; x++) {
            for (int z = -1; z <= 1; z++) {
                set(x, 0, z, Blocks.SMOOTH_STONE.defaultBlockState());
                set(x, 3, z, x == LIFT_X && z == 0 ? light() : FLOOR);
            }
        }
        for (int x : new int[]{LIFT_X - 1, LIFT_X + 1}) {
            set(x, 1, 1, RAILING);
            set(x, 2, 1, RAILING);
        }
        BlockState contact = create("redstone_contact");
        if (contact != null) {
            set(LIFT_X - 1, 2, -1, AirframePalette.with(contact, "facing", "north"));
        }
        BlockState controls = create("contraption_controls");
        if (controls != null) {
            set(LIFT_X + 1, 1, 0, AirframePalette.with(controls, "facing", "west"));
            set(LIFT_X + 1, 2, 0, liftPanel(Direction.WEST));
        }
    }

    private static BlockState glass() {
        return SkylinersRegistry.COCKPIT_WINDOW.get().defaultBlockState();
    }

    private static BlockState light() {
        return SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState();
    }

    @Nullable
    private static BlockState create(String name) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", name));
        return block == Blocks.AIR ? null : block.defaultBlockState();
    }

    private void stairs() {
        int y = 0;
        for (int flight = 0; y < CAB_FLOOR; flight++) {
            boolean south = flight % 2 == 0;
            flight(south ? LANE_A : LANE_B, y, south);
            y += FLIGHT;
            landing(y, south ? INSIDE - 1 : -INSIDE + 1);
        }
    }

    private void flight(int lane, int from, boolean south) {
        Direction up = south ? Direction.SOUTH : Direction.NORTH;
        for (int step = 0; step < FLIGHT; step++) {
            int z = south ? -2 + step : 2 - step;
            int y = from + 1 + step;
            for (int x = lane; x <= lane + 1; x++) {
                set(x, y, z, STEP.setValue(StairBlock.FACING, up));
                if (step > 0) {
                    set(x, y - 1, z, STEP.setValue(StairBlock.FACING, up.getOpposite()).setValue(StairBlock.HALF, Half.TOP));
                }
                steps.add(new BlockPos(x, y, z));
            }
        }
    }

    private void headRoom() {
        for (BlockPos step : steps) {
            for (int over = 1; over <= 3; over++) {
                BlockPos above = step.above(over);
                BlockState there = cells.get(above);
                if (there != null && (there.is(FLOOR.getBlock()) || there.is(WALL.getBlock()))) {
                    cells.put(above, AIR);
                }
            }
        }
    }

    private void landing(int y, int z) {
        for (int x = LANE_A; x <= LANE_B + 1; x++) {
            set(x, y, z, FLOOR);
        }
    }

    private void equipmentFloor() {
        for (int[] column : octagon(OPS)) {
            int x = column[0];
            int z = column[1];
            keepOrSet(x, OPS_FLOOR, z, FLOOR);
            boolean edge = onOctagon(x, z, OPS);
            for (int y = OPS_FLOOR + 1; y < CAB_FLOOR; y++) {
                if (edge) {
                    set(x, y, z, opsWall(x, y, z));
                } else {
                    keepOrSet(x, y, z, AIR);
                }
            }
        }
        for (int[] light : new int[][]{{-5, -3}, {-5, 3}, {4, -5}}) {
            set(light[0], CAB_FLOOR, light[1], light());
        }
    }

    private void keepOrSet(int x, int y, int z, BlockState state) {
        cells.putIfAbsent(new BlockPos(x, y, z), state);
    }

    private static BlockState opsWall(int x, int y, int z) {
        if (y == OPS_FLOOR + 1) {
            return TRIM;
        }
        if (y == CAB_FLOOR - 1) {
            return WALL;
        }
        return octagonCorner(x, z, OPS) ? WALL : glass();
    }

    private void cab() {
        for (int[] column : octagon(WALKWAY)) {
            int x = column[0];
            int z = column[1];
            keepOrSet(x, CAB_FLOOR, z, FLOOR);
            if (onOctagon(x, z, WALKWAY)) {
                set(x, KNEE, z, walkwayRail(x, z));
            }
            cabColumn(x, z);
        }
    }

    private static BlockState walkwayRail(int x, int z) {
        BlockState rail = SkylinersRegistry.CABIN_RAIL.get().defaultBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            rail = rail.setValue(CabinRailBlock.EDGES.get(side), !inOctagon(x + side.getStepX(), z + side.getStepZ(), WALKWAY));
        }
        return rail;
    }

    private void walkwayDoor() {
        BlockState door = slidingDoor().setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        set(0, KNEE, CAB, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(0, KNEE + 1, CAB, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void cabColumn(int x, int z) {
        for (int y = KNEE; y < ROOF; y++) {
            boolean upper = y >= LEAN;
            int radius = upper ? CAB + 1 : CAB;
            if (onOctagon(x, z, radius)) {
                set(x, y, z, y == KNEE ? TRIM : octagonCorner(x, z, radius) ? MULLION : glass());
            } else if (inOctagon(x, z, radius)) {
                keepOrSet(x, y, z, AIR);
            }
        }
    }

    private void roof() {
        for (int[] column : octagon(WALKWAY)) {
            set(column[0], ROOF, column[1], onOctagon(column[0], column[1], WALKWAY) ? TRIM : WALL);
        }
        for (int[] light : new int[][]{{0, 0}, {-4, -4}, {4, -4}, {-4, 4}, {4, 4}, {0, -5}}) {
            set(light[0], ROOF, light[1], light());
        }
        for (int y = ROOF + 1; y < DOME_MIDDLE - DOME + 1; y++) {
            set(0, y, 0, TRIM);
        }
        dome();
        for (int[] antenna : new int[][]{{-5, -4}, {-5, 4}, {5, -4}}) {
            for (int y = ROOF + 1; y <= ROOF + 3; y++) {
                set(antenna[0], y, antenna[1], Blocks.LIGHTNING_ROD.defaultBlockState());
            }
            set(antenna[0], ROOF + 4, antenna[1], obstructionLight());
        }
        for (int[] column : octagon(WALKWAY)) {
            if (octagonCorner(column[0], column[1], WALKWAY)) {
                set(column[0], ROOF + 1, column[1], obstructionLight());
            }
        }
        set(0, DOME_MIDDLE + DOME + 1, 0, obstructionLight());
        for (int y = ROOF + 1; y <= ROOF + MAST_HEIGHT; y++) {
            set(MAST_X, y, MAST_Z, Blocks.LIGHTNING_ROD.defaultBlockState());
        }
        set(MAST_X, ROOF + MAST_HEIGHT + 1, MAST_Z, SkylinersRegistry.NAV_LIGHT.get().defaultBlockState()
            .setValue(NavLightBlock.FACING, Direction.UP).setValue(NavLightBlock.KIND, NavLightBlock.Kind.BEACON));
    }

    private static BlockState obstructionLight() {
        return SkylinersRegistry.NAV_LIGHT.get().defaultBlockState().setValue(NavLightBlock.FACING, Direction.UP).setValue(NavLightBlock.KIND, NavLightBlock.Kind.RED);
    }

    private void dome() {
        for (int dx = -DOME; dx <= DOME; dx++) {
            for (int dz = -DOME; dz <= DOME; dz++) {
                domeColumn(dx, dz);
            }
        }
    }

    private void domeColumn(int dx, int dz) {
        for (int dy = -DOME; dy <= DOME; dy++) {
            double r = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (r <= DOME + 0.4 && r > DOME - 0.8) {
                set(dx, DOME_MIDDLE + dy, dz, DOME_SHELL);
            }
        }
    }

    private void consoles() {
        for (int[] column : octagon(CAB - 1)) {
            if (consoleAt(column[0], column[1])) {
                set(column[0], KNEE, column[1], CONSOLE);
            }
        }
        int front = -(CAB - 1);
        int top = KNEE + 1;
        set(-2, top, front, facing(SkylinersRegistry.TOWER_RADIO.get(), Direction.SOUTH));
        set(0, top, front, facing(SkylinersRegistry.TOWER_RADAR.get(), Direction.SOUTH));
        set(2, top, front, facing(SkylinersRegistry.TRANSPONDER.get(), Direction.SOUTH));
        transponder = new BlockPos(2, top, front);
        set(-(CAB - 1), top, 0, facing(SkylinersRegistry.TOWER_RADAR.get(), Direction.EAST));
        BlockState seat = SkylinersRegistry.PILOT_SEAT.get().defaultBlockState().setValue(PilotSeatBlock.FACING, Direction.NORTH);
        for (int x : new int[]{-1, 1}) {
            set(x, KNEE, front + 1, seat.setValue(PilotSeatBlock.HALF, DoubleBlockHalf.LOWER));
            set(x, KNEE + 1, front + 1, seat.setValue(PilotSeatBlock.HALF, DoubleBlockHalf.UPPER));
        }
    }

    private static boolean consoleAt(int x, int z) {
        boolean stairs = x >= LANE_A && z > 0;
        boolean door = x == 0 && z == CAB - 1;
        return onOctagon(x, z, CAB - 1) && !stairs && !door;
    }

    private void lighting() {
        for (int[] column : octagon(CAB)) {
            ledStrip(column[0], ROOF - 1, column[1], CAB);
        }
        for (int[] column : octagon(OPS - 1)) {
            ledStrip(column[0], CAB_FLOOR - 1, column[1], OPS - 1);
        }
        for (int[] column : octagon(CAB + 1)) {
            if (onOctagon(column[0], column[1], CAB + 1)) {
                set(column[0], LEAN - 1, column[1], CANOPY);
            }
        }
    }

    private void ledStrip(int x, int y, int z, int radius) {
        if (!onOctagon(x, z, radius) || cells.get(new BlockPos(x, y, z)) != AIR) {
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!inOctagon(x + side.getStepX(), z + side.getStepZ(), radius)) {
                set(x, y, z, SkylinersRegistry.LIGHT_STRIP.get().defaultBlockState().setValue(LightStripBlock.FACING, side));
                return;
            }
        }
    }

    private void instruments() {
        for (int[] column : octagon(CAB - 1)) {
            if (octagonCorner(column[0], column[1], CAB - 1) && freeConsole(column[0], column[1])) {
                set(column[0], KNEE + 1, column[1], facing(SkylinersRegistry.INSTRUMENT_PANEL.get(), inward(column[0], column[1])));
            }
        }
        BlockState board = facing(SkylinersRegistry.FLIGHT_STRIP_BOARD.get(), Direction.SOUTH).setValue(WideScreenBlock.TILTED, true);
        for (int part = 0; part < WideScreenBlock.COLUMNS; part++) {
            set(part - WideScreenBlock.COLUMNS / 2, ROOF - 1, -(CAB - 1), board.setValue(WideScreenBlock.PART, part));
        }
        set(CAB - 1, KNEE + 1, 0, facing(SkylinersRegistry.ATIS_SCREEN.get(), Direction.WEST));
        for (int y = ROOF + 1; y < WIND_SOCK_Y; y++) {
            set(-WALKWAY, y, 0, Blocks.LIGHTNING_ROD.defaultBlockState());
        }
        set(-WALKWAY, WIND_SOCK_Y, 0, SkylinersRegistry.WIND_SOCK.get().defaultBlockState());
    }

    private boolean freeConsole(int x, int z) {
        BlockState over = cells.get(new BlockPos(x, KNEE + 1, z));
        return consoleAt(x, z) && (over == null || over.isAir());
    }

    private static Direction inward(int x, int z) {
        if (Math.abs(x) == CAB - 1) {
            return x < 0 ? Direction.EAST : Direction.WEST;
        }
        return z < 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static BlockState facing(Block block, Direction facing) {
        return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
    }

    private void joinRailings() {
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            if (cell.getValue().is(Blocks.IRON_BARS)) {
                cell.setValue(joined(cell.getKey(), cell.getValue()));
            }
        }
    }

    private BlockState joined(BlockPos pos, BlockState bars) {
        BlockState state = bars;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState next = cells.get(pos.relative(side));
            boolean joins = next != null && (next.is(Blocks.IRON_BARS) || next.isSolid());
            state = state.setValue(sideOf(side), joins);
        }
        return state;
    }

    private static BooleanProperty sideOf(Direction side) {
        return switch (side) {
            case NORTH -> CrossCollisionBlock.NORTH;
            case SOUTH -> CrossCollisionBlock.SOUTH;
            case EAST -> CrossCollisionBlock.EAST;
            default -> CrossCollisionBlock.WEST;
        };
    }

    public record Placement(
        List<BlockPos> positions, List<BlockState> states, List<BlockPos> floor, BlockPos transponder, BlockPos pulley, BlockPos motor, AABB cabin,
        List<Landing> landings, int blocked, @Nullable BlockPos firstBlocked, int top
    ) {
    }

    public Placement place(ServerLevel level, BlockPos middle, Direction along) {
        Rotation rotation = switch (along) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        List<BlockPos> positions = new ArrayList<>(cells.size());
        List<BlockState> states = new ArrayList<>(cells.size());
        List<BlockPos> floor = new ArrayList<>();
        int blocked = 0;
        BlockPos firstBlocked = null;
        int top = Integer.MIN_VALUE;
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            BlockPos pos = middle.offset(cell.getKey().rotate(rotation));
            positions.add(pos);
            states.add(cell.getValue().rotate(level, pos, rotation));
            top = Math.max(top, pos.getY());
            if (cell.getKey().getY() == 0) {
                floor.add(pos);
            } else if (inTheWay(level, pos)) {
                blocked++;
                firstBlocked = firstBlocked == null ? pos : firstBlocked;
            }
        }
        BlockPos pulley = middle.offset(new BlockPos(LIFT_X, PULLEY_Y, 0).rotate(rotation));
        BlockPos motor = middle.offset(new BlockPos(LIFT_X + 1, PULLEY_Y, 0).rotate(rotation));
        AABB cabin = AABB.encapsulatingFullBlocks(middle.offset(new BlockPos(LIFT_X - 1, 0, -1).rotate(rotation)),
            middle.offset(new BlockPos(LIFT_X + 1, 3, 1).rotate(rotation)));
        List<Landing> placedLandings = landings.stream().map(landing -> landing.placed(middle, rotation)).toList();
        return new Placement(positions, states, floor, middle.offset(transponder.rotate(rotation)), pulley, motor, cabin, placedLandings,
            blocked, firstBlocked, top);
    }

    public static int middleAhead() {
        return SHAFT + 3;
    }

    private static boolean inTheWay(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos)) {
            return false;
        }
        BlockState there = level.getBlockState(pos);
        return !there.isAir() && !there.canBeReplaced();
    }

    public static void build(ServerLevel level, Placement placement) {
        placement.floor().forEach(pos -> underpin(level, pos.below()));
        for (int i = 0; i < placement.positions().size(); i++) {
            BlockPos pos = placement.positions().get(i);
            if (level.isInWorldBounds(pos)) {
                level.setBlock(pos, placement.states().get(i), FLAGS);
            }
        }
        if (level.getBlockEntity(placement.transponder()) instanceof TransponderBlockEntity transponder) {
            transponder.show(MarkerIcon.TOWER, MarkerColour.ORANGE);
        }
        if (level.getBlockEntity(placement.motor()) instanceof CreativeMotorBlockEntity motor) {
            motor.generatedSpeed.setValue(LIFT_RPM);
        }
        for (Landing landing : placement.landings()) {
            if (level.getBlockEntity(landing.contact()) instanceof ElevatorContactBlockEntity contact) {
                contact.updateName(landing.shortName(), landing.longName());
            }
        }
        level.addFreshEntity(new SuperGlueEntity(level, placement.cabin()));
        PENDING.computeIfAbsent(level, ignored -> new ArrayList<>()).add(new PendingLift(placement.pulley(), level.getGameTime() + ASSEMBLE_AFTER));
    }

    private record PendingLift(BlockPos pulley, long at) {
    }

    public static void tick(ServerLevel level) {
        List<PendingLift> lifts = PENDING.get(level);
        if (lifts == null) {
            return;
        }
        lifts.removeIf(lift -> assembleIfDue(level, lift));
    }

    private static boolean assembleIfDue(ServerLevel level, PendingLift lift) {
        if (level.getGameTime() < lift.at()) {
            return false;
        }
        if (level.isLoaded(lift.pulley()) && level.getBlockEntity(lift.pulley()) instanceof ElevatorPulleyBlockEntity pulley) {
            pulley.clicked();
        }
        return true;
    }

    public static void drop(ServerLevel level) {
        PENDING.remove(level);
    }

    private static void underpin(ServerLevel level, BlockPos below) {
        BlockPos.MutableBlockPos pos = below.mutable();
        for (int depth = 0; depth < FOUNDATION_DEPTH && level.isInWorldBounds(pos); depth++, pos.move(Direction.DOWN)) {
            BlockState there = level.getBlockState(pos);
            if (!there.isAir() && !there.canBeReplaced()) {
                return;
            }
            level.setBlock(pos, FOUNDATION, FLAGS);
        }
    }
}
