package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BulkheadSignBlock;
import dev.skyliners.block.CabinArchBlock;
import dev.skyliners.block.CabinLightBlock;
import dev.skyliners.block.CurtainBlock;
import dev.skyliners.block.ExitSignBlock;
import dev.skyliners.block.LavatoryBasinBlock;
import dev.skyliners.block.VacuumToiletBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class CabinDividers {
    private static final int AISLE = 1;
    private static final double ARCH_REACH = 0.5;
    private static final double ARCH_HEIGHT = 1.5;
    private static final int LEAST_ARCH = 2;
    static final int SNAP = 2;
    private static final int HEADROOM = 3;

    private final AirframeLayout layout;
    private final int floor;
    private final int arch;
    private final int span;
    private final BlockState partition = SkylinersRegistry.CABIN_PARTITION.get().defaultBlockState();
    private final BlockState archPiece = SkylinersRegistry.CABIN_ARCH.get().defaultBlockState();
    private final List<BlockPos> curtains = new ArrayList<>();

    CabinDividers(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
        this.arch = Math.max(LEAST_ARCH, (int) Math.round(ARCH_HEIGHT * layout.scale()));
        this.span = Math.max(AISLE, (int) Math.round(ARCH_REACH * layout.scale()));
    }

    static boolean standsAt(AirframeLayout layout, int z) {
        return CurtainBlock.isCurtain(layout.stateAt(0, layout.floorY() + 1, z));
    }

    private record Section(int z, int bottom, List<int[]> reach) {
        boolean contains(int x, int y) {
            int row = y - bottom;
            return row >= 0 && row < reach.size() && x >= reach.get(row)[0] && x <= reach.get(row)[1];
        }

        int top() {
            return bottom + reach.size() - 1;
        }
    }

    void apply() {
        if (furnished(CabinFitOut.BUSINESS)) {
            if (divide(CabinFitOut.BUSINESS[0] - CabinFitOut.BULKHEAD_AHEAD, DyeColor.BLUE, BulkheadSignBlock.Picture.SEAT, true) == null) {
                Section front = near(CabinFitOut.BUSINESS[0] - CabinFitOut.BULKHEAD_AHEAD, this::curtainFits);
                if (front != null) {
                    aisleCurtain(front, DyeColor.BLUE);
                }
            }
            divide((CabinFitOut.BUSINESS[1] + CabinFitOut.POOL[0]) / 2, DyeColor.BLUE, BulkheadSignBlock.Picture.SEAT, false);
        }
        if (furnished(CabinFitOut.POOL)) {
            divide(CabinFitOut.POOL[1] + 0.5, DyeColor.CYAN, BulkheadSignBlock.Picture.DROP, false);
        }
        if (furnished(CabinFitOut.GYM)) {
            int first = (int) Math.ceil(CabinFitOut.GYM[0] * layout.scale());
            int last = (int) Math.floor(CabinFitOut.GYM[1] * layout.scale());
            Section entrance = divide(CabinFitOut.GYM[0] - 1, DyeColor.LIME, BulkheadSignBlock.Picture.BALL, true);
            if (entrance != null) {
                lavatories(entrance, first);
                mountHoop(entrance.z(), first);
            }
            Section exit = divide(CabinFitOut.GYM[1] + 1, DyeColor.LIME, BulkheadSignBlock.Picture.BALL, false);
            if (exit != null) {
                mountHoop(exit.z(), last);
            }
            Section middle = near((CabinFitOut.GYM[0] + CabinFitOut.GYM[1]) / 2, this::acrossFits);
            if (middle != null) {
                across(middle, DyeColor.LIME);
            }
        }
        if (furnished(CabinFitOut.LOUNGE)) {
            divide(CabinFitOut.LOUNGE[0] - 0.5, DyeColor.RED, BulkheadSignBlock.Picture.CUP, true);
        }
        joinCurtains();
        exitSigns();
    }

    private void exitSigns() {
        int y = floor + 1 + layout.passengerDoorRows();
        for (double station : AirframeShape.PASSENGER_DOORS) {
            int z = (int) Math.round(station * layout.scale());
            for (int side : new int[]{1, -1}) {
                int x = layout.besideWall(side, y, z);
                if (x != 0) {
                    layout.furnish(x, y, z, SkylinersRegistry.EXIT_SIGN.get().defaultBlockState()
                        .setValue(ExitSignBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST));
                }
            }
        }
    }

    private void mountHoop(int wall, int hoop) {
        if (!layout.stateAt(0, floor + 1, hoop).is(Blocks.IRON_BARS)) {
            return;
        }
        int board = floor + 1;
        while (layout.stateAt(0, board, hoop).is(Blocks.IRON_BARS)) {
            board++;
        }
        if (layout.isOpen(0, board, hoop)) {
            return;
        }
        int crown = section(hoop).top();
        int top = board;
        while (top < crown && !layout.isOpen(0, top + 1, hoop)) {
            top++;
        }
        List<BlockPos> bracket = new ArrayList<>();
        int step = Integer.signum(wall - hoop);
        for (int z = hoop + step; z != wall; z += step) {
            for (int y = board; y <= top; y++) {
                if (!bracketRow(y, z, bracket)) {
                    return;
                }
            }
        }
        bracket.forEach(at -> layout.set(at.getX(), at.getY(), at.getZ(), partition));
        for (int y = floor + 1; y < board; y++) {
            layout.set(0, y, hoop, Blocks.AIR.defaultBlockState());
        }
    }

    private boolean bracketRow(int y, int z, List<BlockPos> bracket) {
        for (int x = -AISLE; x <= AISLE; x++) {
            if (!layout.isOpen(x, y, z)) {
                return false;
            }
            bracket.add(new BlockPos(x, y, z));
        }
        return true;
    }

    private boolean furnished(double[] room) {
        for (int z = (int) Math.ceil(room[0] * layout.scale()); z <= room[1] * layout.scale(); z++) {
            if (!layout.isCabinFloor(0, floor, z) || !layout.isOpen(0, floor + 1, z)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private Section divide(double metres, DyeColor color, BulkheadSignBlock.Picture picture, boolean seenFromAhead) {
        Section wall = near(metres, this::wallFits);
        if (wall == null) {
            return null;
        }
        for (int y = wall.bottom(); y <= wall.top(); y++) {
            for (int x = wall.reach().get(y - wall.bottom())[0]; x <= wall.reach().get(y - wall.bottom())[1]; x++) {
                if (inArch(x, y)) {
                    hang(x, y, wall.z(), color);
                } else if (!inCrown(x, y) && fillable(x, y, wall.z())) {
                    layout.set(x, y, wall.z(), frame(x, y));
                }
            }
        }
        sign(wall.z(), 0, archTop() + 1, picture, seenFromAhead);
        return wall;
    }

    private void aisleCurtain(Section section, DyeColor color) {
        for (int y = section.bottom(); y <= section.top(); y++) {
            for (int x = -AISLE; x <= AISLE; x++) {
                if (section.contains(x, y)) {
                    hang(x, y, section.z(), color);
                }
            }
        }
    }

    private void across(Section section, DyeColor color) {
        for (int y = section.bottom(); y <= section.top(); y++) {
            for (int x = section.reach().get(y - section.bottom())[0]; x <= section.reach().get(y - section.bottom())[1]; x++) {
                if (fillable(x, y, section.z()) && !layout.onDeck(x, y, section.z())) {
                    hang(x, y, section.z(), color);
                }
            }
        }
    }

    private boolean acrossFits(Section section) {
        int z = section.z();
        if (!clearOfDoorsAndSigns(z) || section.top() < floor + arch) {
            return false;
        }
        for (int y = section.bottom(); y <= section.top(); y++) {
            int[] reach = section.reach().get(y - section.bottom());
            if (isLight(reach[0] - 1, y, z) || isLight(reach[1] + 1, y, z)) {
                return false;
            }
            for (int x = reach[0] + 1; x < reach[1]; x++) {
                if (!fillable(x, y, z) && !layout.onDeck(x, y, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    private Section near(double metres, Predicate<Section> fits) {
        int at = (int) Math.floor(metres * layout.scale());
        for (int off = 0; off <= SNAP; off++) {
            for (int z : off == 0 ? new int[]{at} : new int[]{at - off, at + off}) {
                Section section = section(z);
                if (fits.test(section)) {
                    return section;
                }
            }
        }
        return null;
    }

    private Section section(int z) {
        List<int[]> reach = new ArrayList<>();
        for (int y = floor + 1; ; y++) {
            int port = layout.besideWall(-1, y, z);
            int starboard = layout.besideWall(1, y, z);
            if (port == 0 && starboard == 0 && !layout.isOpen(0, y, z) || layout.onDeck(0, y, z)) {
                return new Section(z, floor + 1, reach);
            }
            reach.add(new int[]{port, starboard});
        }
    }

    private boolean wallFits(Section section) {
        int z = section.z();
        if (!clearOfDoorsAndSigns(z) || section.top() < archTop()) {
            return false;
        }
        for (int y = section.bottom(); y <= section.top(); y++) {
            for (int x = section.reach().get(y - section.bottom())[0]; x <= section.reach().get(y - section.bottom())[1]; x++) {
                boolean passable = fillable(x, y, z) && !layout.stateAt(x, floor, z).is(Blocks.WATER);
                if (inArch(x, y) || inCrown(x, y) ? !passable : !fillable(x, y, z) && (!whole(x, y, z) || archPart(x, y) != null)) {
                    return false;
                }
                if (!plainAround(section, x, y)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean curtainFits(Section section) {
        int z = section.z();
        if (!clearOfDoorsAndSigns(z) || section.top() < floor + arch) {
            return false;
        }
        for (int y = section.bottom(); y <= section.top(); y++) {
            for (int x = -AISLE; x <= AISLE; x++) {
                if (section.contains(x, y) && (!fillable(x, y, z) || !section.contains(x, y + 1) && !closedOver(x, y + 1, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean clearOfDoorsAndSigns(int z) {
        return !layout.doorAt(z) && !layout.doorAt(z + 1) && !layout.seatbeltSignAt(z);
    }

    private boolean plainAround(Section section, int x, int y) {
        int[][] around = {{x - 1, y}, {x + 1, y}, {x, y - 1}, {x, y + 1}};
        for (int[] at : around) {
            if (at[1] > floor && !section.contains(at[0], at[1]) && !closedOver(at[0], at[1], section.z())) {
                return false;
            }
        }
        return true;
    }

    private boolean closedOver(int x, int y, int z) {
        return layout.isPlainHull(x, y, z) || layout.onDeck(x, y, z);
    }

    private boolean isLight(int x, int y, int z) {
        return layout.stateAt(x, y, z).is(layout.palette().light().getBlock());
    }

    private boolean inArch(int x, int y) {
        return Math.abs(x) <= span && y <= floor + arch;
    }

    private int archTop() {
        return floor + arch + CabinArchBlock.rows(span);
    }

    private boolean inCrown(int x, int y) {
        return CabinArchBlock.openAt(span, Math.abs(x), y - floor - arch);
    }

    @Nullable
    private CabinArchBlock.Part archPart(int x, int y) {
        return CabinArchBlock.pieceAt(span, Math.abs(x), y - floor - arch);
    }

    private BlockState frame(int x, int y) {
        CabinArchBlock.Part part = archPart(x, y);
        return part == null ? partition
            : archPiece.setValue(CabinArchBlock.PART, part).setValue(CabinArchBlock.FACING, x < 0 ? Direction.WEST : Direction.EAST);
    }

    private boolean fillable(int x, int y, int z) {
        return layout.isOpen(x, y, z) || layout.stateAt(x, y, z).getBlock() instanceof CarpetBlock;
    }

    private boolean whole(int x, int y, int z) {
        return layout.stateAt(x, y, z).isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private void hang(int x, int y, int z, DyeColor color) {
        layout.set(x, y, z, SkylinersRegistry.CABIN_CURTAIN.get().defaultBlockState()
            .setValue(CurtainBlock.FACING, Direction.NORTH).setValue(CurtainBlock.OPEN, true).setValue(CurtainBlock.COLOR, color));
        curtains.add(new BlockPos(x, y, z));
    }

    private void sign(int z, int x, int y, BulkheadSignBlock.Picture picture, boolean seenFromAhead) {
        if (layout.stateAt(x, y, z).is(partition.getBlock())) {
            layout.set(x, y, z, SkylinersRegistry.BULKHEAD_SIGN.get().defaultBlockState()
                .setValue(BulkheadSignBlock.FACING, seenFromAhead ? Direction.NORTH : Direction.SOUTH)
                .setValue(BulkheadSignBlock.PICTURE, picture));
        }
    }

    private void lavatories(Section wall, int gym) {
        int front = wall.z();
        int ceiling = floor + HEADROOM + 1;
        int inner = span + 1;
        int basin = inner + 1;
        int door = basin + 1;
        if (gym - front < 2) {
            return;
        }
        for (int side : new int[]{1, -1}) {
            int outer = Integer.MAX_VALUE;
            for (int z = front + 1; z <= gym; z++) {
                for (int y = floor + 1; y <= ceiling; y++) {
                    outer = Math.min(outer, Math.abs(layout.besideWall(side, y, z)));
                }
            }
            if (outer <= door || !clear(side, inner, front + 1, gym, ceiling)) {
                continue;
            }
            for (int z = front + 1; z < gym; z++) {
                for (int y = floor + 1; y <= ceiling; y++) {
                    layout.set(side * inner, y, z, partition);
                }
            }
            for (int y = floor + 1; y <= ceiling; y++) {
                for (int x = inner + 1; x <= Math.abs(layout.besideWall(side, y, gym)); x++) {
                    layout.set(side * x, y, gym, partition);
                }
            }
            for (int z = front + 1; z < gym; z++) {
                for (int x = basin; x <= Math.abs(layout.besideWall(side, ceiling, z)); x++) {
                    layout.set(side * x, ceiling, z, partition);
                }
            }
            layout.set(side * (basin + outer) / 2, ceiling, (front + gym) / 2, CabinLightBlock.keptOn(layout.palette().light()));
            layout.set(side * outer, floor + 1, front + 1,
                SkylinersRegistry.VACUUM_TOILET.get().defaultBlockState().setValue(VacuumToiletBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST));
            layout.tall(side * basin, floor + 1, front + 1, SkylinersRegistry.LAVATORY_BASIN.get().defaultBlockState()
                .setValue(LavatoryBasinBlock.FACING, side > 0 ? Direction.EAST : Direction.WEST));
            BlockState leaf = Blocks.BIRCH_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HINGE, side > 0 ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
            layout.set(side * door, floor + 1, front, leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            layout.set(side * door, floor + 2, front, leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            if (layout.stateAt(side * door, floor + 3, front).is(partition.getBlock())) {
                WcSigns.overDoor(layout, new BlockPos(side * door, floor + 3, front), Direction.NORTH,
                    new BlockPos(side * basin, floor + 1, front + 1), new BlockPos(side * outer, ceiling - 1, gym - 1));
            }
        }
    }

    private boolean clear(int side, int inner, int fromZ, int toZ, int top) {
        for (int z = fromZ; z <= toZ; z++) {
            for (int y = floor + 1; y <= top; y++) {
                if (!clearToWall(side, z == toZ ? inner + 1 : inner, y, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean clearToWall(int side, int inner, int y, int z) {
        for (int x = inner; x <= Math.abs(layout.besideWall(side, y, z)); x++) {
            if (!layout.isOpen(side * x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private void joinCurtains() {
        for (BlockPos pos : curtains) {
            BlockState piece = layout.stateAt(pos.getX(), pos.getY(), pos.getZ());
            BlockPos left = pos.relative(CurtainBlock.leftOf(piece.getValue(CurtainBlock.FACING)));
            BlockPos right = pos.relative(CurtainBlock.leftOf(piece.getValue(CurtainBlock.FACING)).getOpposite());
            layout.set(pos.getX(), pos.getY(), pos.getZ(), CurtainBlock.joinedTo(piece,
                layout.stateAt(left.getX(), left.getY(), left.getZ()), layout.stateAt(right.getX(), right.getY(), right.getZ()),
                layout.stateAt(pos.getX(), pos.getY() + 1, pos.getZ()), layout.stateAt(pos.getX(), pos.getY() - 1, pos.getZ())));
        }
    }
}
