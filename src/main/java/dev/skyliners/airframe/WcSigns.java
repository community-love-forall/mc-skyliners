package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BulkheadSignBlock;
import dev.skyliners.block.CabinRailBlock;
import dev.skyliners.block.OverheadWcSignBlock;
import dev.skyliners.block.OverheadWcSignBlockEntity;
import dev.skyliners.block.WcSignBlock;
import dev.skyliners.block.WcSignBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.BlockState;

final class WcSigns {
    private static final int CLEAR_UNDER = 2;
    private static final int BESIDE_ARCH = 4;
    private static final int BESIDE_STEPS = 2;
    private static final int BESIDE_STAIRS = 3;

    record Wc(BlockPos sign, Direction facing, BlockPos from, BlockPos to) {
    }

    private final AirframeLayout layout;

    WcSigns(AirframeLayout layout) {
        this.layout = layout;
    }

    static void overDoor(AirframeLayout layout, BlockPos sign, Direction facing, BlockPos from, BlockPos to) {
        layout.set(sign.getX(), sign.getY(), sign.getZ(), SkylinersRegistry.WC_SIGN.get().defaultBlockState().setValue(WcSignBlock.FACING, facing));
        layout.fit(sign, (blockEntity, rotation) -> {
            if (blockEntity instanceof WcSignBlockEntity wc) {
                wc.watch(from.subtract(sign).rotate(rotation), to.subtract(sign).rotate(rotation));
            }
        });
        layout.wcs().add(new Wc(sign, facing, from, to));
    }

    void apply() {
        List<Wc> wcs = layout.wcs();
        if (wcs.isEmpty()) {
            return;
        }
        UpperDeck upper = layout.upperDeck();
        List<int[]> stairHeads = upper == null ? List.of() : upper.stairHeads();
        bulkheads(wcs, stairHeads);
        for (Wc wc : wcs) {
            backOf(wc);
        }
        steps(wcs);
        for (int[] head : stairHeads) {
            stairHead(head[0], head[1], wcs);
        }
    }

    private void bulkheads(List<Wc> wcs, List<int[]> stairHeads) {
        List<BlockPos> bulkheadSigns = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> cell : layout.cells().entrySet()) {
            if (cell.getKey().getX() == 0 && cell.getValue().getBlock() instanceof BulkheadSignBlock) {
                bulkheadSigns.add(cell.getKey());
            }
        }
        for (BlockPos sign : bulkheadSigns) {
            Direction through = layout.stateAt(sign.getX(), sign.getY(), sign.getZ()).getValue(BulkheadSignBlock.FACING);
            Direction facing = through.getOpposite();
            int z = sign.getZ();
            int room = z + facing.getStepZ();
            List<Wc> nearest = nearest(wcs, z);
            if (ahead(nearest.getFirst().sign().getZ(), z, through)) {
                high(room, sign.getY(), layout.floorY(), Integer.signum(nearest.getFirst().sign().getX()), facing, nearest);
            }
            int deck = layout.upperDeckY();
            int[] stairs = stairHeads.stream().min(Comparator.comparingInt((int[] head) -> Math.abs(head[0] - z))).orElse(null);
            if (stairs != null && layout.isCabinFloor(0, deck, room) && ahead(stairs[0], z, through)) {
                int overHead = deck + 1 + CLEAR_UNDER;
                high(room, overHead, overHead - 1, stairs[1], facing, nearest(wcs, stairs[0]));
            }
        }
    }

    private static boolean ahead(int station, int z, Direction through) {
        return (station - z) * through.getStepZ() > 0;
    }

    private void high(int z, int top, int bottom, int side, Direction facing, List<Wc> shown) {
        for (int y = top; y > bottom; y--) {
            for (int x : outwards(side, BESIDE_ARCH)) {
                BlockPos at = new BlockPos(x, y, z);
                if (fits(at, facing)) {
                    put(at, facing, OverheadWcSignBlock.Arrow.AHEAD, shown);
                    return;
                }
            }
        }
    }

    private void backOf(Wc wc) {
        Direction back = wc.facing().getOpposite();
        Direction.Axis axis = back.getAxis();
        int far = back.getAxisDirection() == Direction.AxisDirection.POSITIVE
            ? Math.max(wc.from().get(axis), wc.to().get(axis)) : Math.min(wc.from().get(axis), wc.to().get(axis));
        BlockPos beyond = wc.sign().relative(back, Math.abs(far - wc.sign().get(axis)) + 2);
        int top = Math.max(wc.from().getY(), wc.to().getY());
        for (int y = top + 1; y >= top; y--) {
            BlockPos at = beyond.atY(y);
            if (fits(at, back)) {
                put(at, back, OverheadWcSignBlock.Arrow.AHEAD, List.of(wc));
                return;
            }
        }
    }

    private void steps(List<Wc> wcs) {
        int back = layout.flightDeckBack();
        List<Wc> shown = wcs.stream().filter(wc -> wc.sign().getZ() <= back).toList();
        if (shown.isEmpty()) {
            return;
        }
        int side = Integer.signum(shown.getFirst().sign().getX());
        int top = shown.stream().mapToInt(wc -> wc.sign().getY()).max().orElseThrow();
        for (int y = top; y > layout.floorY(); y--) {
            for (int out = 1; out <= BESIDE_STEPS; out++) {
                if (besideSteps(y, out, side, back, shown)) {
                    return;
                }
            }
        }
    }

    private boolean besideSteps(int y, int out, int side, int back, List<Wc> shown) {
        for (int x : new int[]{side * (AirframeLayout.STEPS_HALF_WIDTH + out), -side * (AirframeLayout.STEPS_HALF_WIDTH + out)}) {
            BlockPos at = new BlockPos(x, y, back + 1);
            if (fits(at, Direction.SOUTH)) {
                put(at, Direction.SOUTH, OverheadWcSignBlock.Arrow.AHEAD, shown);
                return true;
            }
        }
        return false;
    }

    private void stairHead(int station, int side, List<Wc> wcs) {
        int y = layout.upperDeckY() + 1 + CLEAR_UNDER;
        Direction facing = side > 0 ? Direction.WEST : Direction.EAST;
        for (int along = 1; along <= BESIDE_STAIRS; along++) {
            for (int z : new int[]{station + along, station - along}) {
                int x = layout.besideWall(side, y, z);
                BlockPos at = new BlockPos(x, y, z);
                if (x != 0 && fits(at, facing)) {
                    put(at, facing, OverheadWcSignBlock.Arrow.DOWN, nearest(wcs, station));
                    return;
                }
            }
        }
    }

    private static List<Wc> nearest(List<Wc> wcs, int z) {
        Wc nearest = wcs.stream().min(Comparator.comparingInt((Wc wc) -> Math.abs(wc.sign().getZ() - z))).orElseThrow();
        return wcs.stream().filter(wc -> wc.sign().getZ() == nearest.sign().getZ()).toList();
    }

    private static List<Integer> outwards(int side, int reach) {
        int first = side == 0 ? 1 : side;
        List<Integer> columns = new ArrayList<>(List.of(0));
        for (int out = 1; out <= reach; out++) {
            columns.add(first * out);
            columns.add(-first * out);
        }
        return columns;
    }

    private boolean fits(BlockPos at, Direction facing) {
        BlockPos wall = at.relative(facing.getOpposite());
        BlockPos left = at.relative(facing.getCounterClockWise());
        BlockPos right = at.relative(facing.getClockWise());
        boolean upstairs = layout.upperDeck() != null && at.getY() > layout.upperDeckY();
        return isOpen(at) && flat(wall) && isOpen(at.relative(facing)) && isOpen(left) && isOpen(right)
            && overHeads(at) && overHeads(left) && overHeads(right)
            && (upstairs || !layout.inDoorAisle(at.getZ())) && !layout.besideWindow(at.getX(), at.getY(), at.getZ());
    }

    private boolean isOpen(BlockPos pos) {
        return layout.isOpen(pos.getX(), pos.getY(), pos.getZ());
    }

    private boolean flat(BlockPos pos) {
        BlockState state = layout.stateAt(pos.getX(), pos.getY(), pos.getZ());
        return state.is(SkylinersRegistry.CABIN_PARTITION.get()) || state.getBlock() instanceof BulkheadSignBlock
            || layout.isPlainHull(pos.getX(), pos.getY(), pos.getZ());
    }

    private boolean overHeads(BlockPos at) {
        for (int down = 1; down <= CLEAR_UNDER; down++) {
            BlockPos under = at.below(down);
            Block block = layout.stateAt(under.getX(), under.getY(), under.getZ()).getBlock();
            boolean underfoot = down == CLEAR_UNDER && (block instanceof CarpetBlock || block instanceof CabinRailBlock);
            if (!isOpen(under) && !underfoot) {
                return false;
            }
        }
        return true;
    }

    private void put(BlockPos at, Direction facing, OverheadWcSignBlock.Arrow arrow, List<Wc> shown) {
        layout.set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.OVERHEAD_WC_SIGN.get().defaultBlockState()
            .setValue(OverheadWcSignBlock.FACING, facing).setValue(OverheadWcSignBlock.ARROW, arrow));
        List<BlockPos> signs = shown.stream().map(Wc::sign).toList();
        layout.fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof OverheadWcSignBlockEntity sign) {
                sign.configure(signs.stream().map(wc -> wc.subtract(at).rotate(rotation)).toList());
            }
        });
    }
}
