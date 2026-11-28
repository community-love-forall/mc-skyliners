package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.SunLoungerBlock;
import dev.skyliners.block.TropicalPieceBlock;
import dev.skyliners.floorwindow.FloorWindowBlock;
import dev.skyliners.floorwindow.FloorWindowBlockEntity;
import dev.skyliners.floorwindow.FloorWindowPanelBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterChillout {
    private static final int LOUNGE = 90;
    private static final double WINDOW_BEARING = 120;
    private static final double WINDOW_OUT = 13.9;
    private static final int NUDGE = 2;
    private static final double BEACH = 2.6;
    private static final int PARTITION_ASTERN = 5;
    private static final int PARTITION_REACH = 14;
    private static final int PARTITION_DOORWAY = 2;
    private static final int PARTITION_DOOR_ROWS = 3;
    private static final double BELLY_MARGIN = 1.5;
    private static final double LOUNGER_OUT = FloorWindowBlock.RADIUS + 1.6;
    private static final int[] LOUNGER_ANGLES = {0, 35, -35, 70, -70, 105, -105};
    private static final int LOUNGERS = 3;
    private static final double PALM_OUT = FloorWindowBlock.RADIUS + 1;
    private static final int[] PALM_ANGLES = {50, -50, 140, -140, 95, -95, 20, -20, -65, 115, -165};
    private static final int PALMS = 4;
    private static final double TORCH_OUT = FloorWindowBlock.RADIUS + 2.1;
    private static final int[] TORCH_ANGLES = {75, -75, 160, -160, 120, -120};
    private static final int TORCHES = 3;
    private static final double PANEL_OUT = FloorWindowBlock.RADIUS + 1.3;
    private static final int[] PANEL_ANGLES = {120, -120, 105, -105, 135, -135, 90, -90, 150, -150, 75, -75, 60, -60, 165, -165};

    private final HullLayout layout;
    private final int deck;
    private final BlockPos middle;
    private final double outward;

    private FreighterChillout(HullLayout layout, int deck, BlockPos middle) {
        this.layout = layout;
        this.deck = deck;
        this.middle = middle;
        this.outward = Math.toDegrees(Math.atan2(middle.getX(), -middle.getZ()));
    }

    static void build(HullLayout layout, int deck) {
        if (!SkylinersConfig.FREIGHTER_BEACH.get()) {
            return;
        }
        BlockPos middle = windowMiddle(layout, deck);
        if (middle == null) {
            return;
        }
        FreighterChillout beach = new FreighterChillout(layout, deck, middle);
        beach.partition();
        beach.sand();
        beach.window();
        beach.belly();
        BlockPos shaded = beach.around(LOUNGER_OUT, LOUNGER_ANGLES, LOUNGERS, 1, at -> true,
            facing -> SkylinersRegistry.SUN_LOUNGER.get().defaultBlockState().setValue(SunLoungerBlock.FACING, facing));
        beach.parasolBeside(shaded);
        beach.around(PALM_OUT, PALM_ANGLES, PALMS, 2, beach::crownClear,
            facing -> SkylinersRegistry.POTTED_PALM.get().defaultBlockState().setValue(TropicalPieceBlock.FACING, facing));
        beach.around(TORCH_OUT, TORCH_ANGLES, TORCHES, 2, at -> true, facing -> SkylinersRegistry.TIKI_TORCH.get().defaultBlockState());
        beach.panel();
    }

    @Nullable
    private static BlockPos windowMiddle(HullLayout layout, int deck) {
        double turn = Math.toRadians(WINDOW_BEARING);
        BlockPos meant = new BlockPos((int) Math.round(Math.sin(turn) * WINDOW_OUT), deck, (int) Math.round(-Math.cos(turn) * WINDOW_OUT));
        BlockPos best = null;
        for (BlockPos near : BlockPos.betweenClosed(meant.offset(-NUDGE, 0, -NUDGE), meant.offset(NUDGE, 0, NUDGE))) {
            boolean nearer = best == null || near.distSqr(meant) < best.distSqr(meant);
            if (nearer && windowFits(layout, deck, near)) {
                best = near.immutable();
            }
        }
        return best;
    }

    private static boolean windowFits(HullLayout layout, int deck, BlockPos middle) {
        for (BlockPos offset : FloorWindowBlock.footprint()) {
            BlockPos at = middle.offset(offset);
            boolean floor = floor(layout.stateAt(at.getX(), deck, at.getZ())) && layout.isOpen(at.getX(), deck + 1, at.getZ());
            if (!floor || !inLounge(at) || !clearToBelly(layout, deck, at)) {
                return false;
            }
        }
        return true;
    }

    private static boolean floor(BlockState state) {
        return state.is(SkylinersRegistry.CABIN_FLOOR.get()) || FreighterFloors.isRoomFloor(state) || state.is(SkylinersRegistry.BEACH_SAND.get());
    }

    private static boolean clearToBelly(HullLayout layout, int deck, BlockPos at) {
        for (int y = deck - 1; y >= 0; y--) {
            BlockState there = layout.stateAt(at.getX(), y, at.getZ());
            if (HullLayout.skin(there)) {
                return true;
            }
            if (!there.isAir()) {
                return false;
            }
        }
        return false;
    }

    private static boolean inLounge(BlockPos at) {
        return FreighterFurnishings.inRoom(LOUNGE, at);
    }

    private void partition() {
        int z = middle.getZ() + PARTITION_ASTERN;
        List<Integer> run = new ArrayList<>();
        for (int x = middle.getX() - PARTITION_REACH; x <= middle.getX() + PARTITION_REACH; x++) {
            if (partitionFits(x, z)) {
                run.add(x);
            }
        }
        for (int place = 0; place < run.size(); place++) {
            boolean doorway = place >= run.size() - PARTITION_DOORWAY;
            wallUp(run.get(place), z, doorway ? deck + 1 + PARTITION_DOOR_ROWS : deck + 1);
        }
    }

    private void wallUp(int x, int z, int from) {
        BlockState wall = SkylinersRegistry.PADDED_BULKHEAD.get().defaultBlockState();
        for (int y = from; layout.inside(x, y, z); y++) {
            if (layout.isOpen(x, y, z)) {
                layout.set(x, y, z, wall);
            }
        }
    }

    private boolean partitionFits(int x, int z) {
        if (!inLounge(new BlockPos(x, deck + 1, z)) || !floor(layout.stateAt(x, deck, z))) {
            return false;
        }
        for (int row = 1; row <= PARTITION_DOOR_ROWS; row++) {
            if (!layout.isOpen(x, deck + row, z)) {
                return false;
            }
        }
        return true;
    }

    private void sand() {
        int reach = (int) Math.ceil(FloorWindowBlock.RADIUS + BEACH);
        BlockState sand = SkylinersRegistry.BEACH_SAND.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-reach, 0, -reach), middle.offset(reach, 0, reach))) {
            boolean near = Math.hypot(at.getX() - middle.getX(), at.getZ() - middle.getZ()) <= FloorWindowBlock.RADIUS + BEACH
                && at.getZ() < middle.getZ() + PARTITION_ASTERN;
            if (near && inLounge(at) && floor(layout.stateAt(at.getX(), deck, at.getZ()))) {
                layout.set(at.getX(), deck, at.getZ(), sand);
            }
        }
    }

    private void window() {
        BlockState sand = SkylinersRegistry.BEACH_SAND.get().defaultBlockState();
        BlockState block = SkylinersRegistry.FLOOR_WINDOW.get().defaultBlockState();
        int shaft = shaftDepth();
        for (BlockPos offset : FloorWindowBlock.footprint()) {
            BlockPos at = middle.offset(offset);
            BlockPos toMiddle = BlockPos.ZERO.subtract(offset);
            layout.set(at.getX(), deck, at.getZ(), block);
            layout.keepClear(at.getX(), deck + 1, at.getZ());
            layout.fit(at, (blockEntity, rotation) -> configure(blockEntity, toMiddle.rotate(rotation), sand.rotate(rotation), shaft));
        }
    }

    private static void configure(BlockEntity blockEntity, BlockPos toMiddle, BlockState sand, int shaft) {
        if (blockEntity instanceof FloorWindowBlockEntity window) {
            window.configure(toMiddle, sand, sand, shaft);
        }
    }

    private int shaftDepth() {
        int highest = 0;
        for (BlockPos offset : FloorWindowBlock.footprint()) {
            highest = Math.max(highest, bellyTop(middle.offset(offset)));
        }
        return Math.max(0, deck - highest - 1);
    }

    private int bellyTop(BlockPos at) {
        for (int y = deck - 1; y >= 0; y--) {
            if (HullLayout.skin(layout.stateAt(at.getX(), y, at.getZ()))) {
                return y;
            }
        }
        return 0;
    }

    private void belly() {
        BlockState glass = SkylinersRegistry.SMOKED_GLASS.get().defaultBlockState();
        int reach = (int) Math.ceil(FloorWindowBlock.RADIUS + BELLY_MARGIN);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-reach, 0, -reach), middle.offset(reach, 0, reach))) {
            boolean near = Math.hypot(at.getX() - middle.getX(), at.getZ() - middle.getZ()) <= FloorWindowBlock.RADIUS + BELLY_MARGIN;
            if (near && clearToBelly(layout, deck, at)) {
                glazeColumn(at, glass);
            }
        }
    }

    private void glazeColumn(BlockPos at, BlockState glass) {
        for (int y = deck - 1; y >= 0; y--) {
            if (HullLayout.skin(layout.stateAt(at.getX(), y, at.getZ()))) {
                layout.glaze(at.getX(), y, at.getZ(), glass);
            }
        }
    }

    @Nullable
    private BlockPos around(double out, int[] angles, int most, int rows, Predicate<BlockPos> clear, Function<Direction, BlockState> piece) {
        BlockPos first = null;
        int laid = 0;
        for (int angle = 0; angle < angles.length && laid < most; angle++) {
            BlockPos at = roundWindow(out, angles[angle]);
            if (hasRoom(at, rows) && clear.test(at)) {
                layout.set(at.getX(), at.getY(), at.getZ(), piece.apply(towardWindow(at)));
                first = first == null ? at : first;
                laid++;
            }
        }
        return first;
    }

    private void panel() {
        for (int angle : PANEL_ANGLES) {
            BlockPos at = roundWindow(PANEL_OUT, angle);
            Direction face = towardWindow(at).getOpposite();
            if (hasRoom(at, 1) && canStand(at.relative(face))) {
                layout.set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.FLOOR_WINDOW_PANEL.get().defaultBlockState()
                    .setValue(FloorWindowPanelBlock.FACING, face));
                return;
            }
        }
    }

    private boolean canStand(BlockPos at) {
        boolean open = layout.isOpen(at.getX(), at.getY(), at.getZ()) && layout.isOpen(at.getX(), at.getY() + 1, at.getZ());
        return open && floor(layout.stateAt(at.getX(), deck, at.getZ())) && inLounge(at);
    }

    private void parasolBeside(@Nullable BlockPos lounger) {
        if (lounger == null) {
            return;
        }
        Direction facing = towardWindow(lounger);
        for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
            BlockPos at = lounger.relative(side);
            if (hasRoom(at, 2)) {
                BlockState parasol = SkylinersRegistry.PARASOL.get().defaultBlockState().setValue(TropicalPieceBlock.FACING, facing);
                layout.set(at.getX(), at.getY(), at.getZ(), parasol);
                return;
            }
        }
    }

    private BlockPos roundWindow(double out, double angle) {
        double turn = Math.toRadians(outward + angle);
        int right = (int) Math.round(Math.sin(turn) * out);
        int astern = (int) Math.round(-Math.cos(turn) * out);
        return new BlockPos(middle.getX() + right, deck + 1, middle.getZ() + astern);
    }

    private boolean hasRoom(BlockPos at, int rows) {
        boolean onSand = layout.stateAt(at.getX(), deck, at.getZ()).is(SkylinersRegistry.BEACH_SAND.get());
        if (!onSand || !inLounge(at) || FreighterFurnishings.inDoorway(at)) {
            return false;
        }
        for (int row = 0; row < rows; row++) {
            if (!layout.isOpen(at.getX(), at.getY() + row, at.getZ())) {
                return false;
            }
        }
        return true;
    }

    private boolean crownClear(BlockPos at) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = at.above().relative(side);
            if (!layout.isOpen(beside.getX(), beside.getY(), beside.getZ())) {
                return false;
            }
        }
        return BlockPos.betweenClosedStream(at.offset(-1, 0, -1), at.offset(1, 0, 1))
            .noneMatch(near -> layout.stateAt(near.getX(), near.getY(), near.getZ()).is(SkylinersRegistry.PARASOL.get()));
    }

    private Direction towardWindow(BlockPos at) {
        return Direction.getNearest(middle.getX() - at.getX(), 0, middle.getZ() - at.getZ());
    }
}
