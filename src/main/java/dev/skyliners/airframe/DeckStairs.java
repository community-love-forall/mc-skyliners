package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CabinRailBlock;
import dev.skyliners.block.CabinStairsBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

final class DeckStairs {
    private static final int HEADROOM = 2;

    private record Tread(int x, int z, int row, @Nullable Direction climb) {
        double top() {
            return row + 1;
        }

        double first() {
            return climb == null ? row + 1 : row + 0.5;
        }
    }

    private final AirframeLayout layout;
    private final int floor;
    private final int deck;
    private final int[] entry;
    private final int[] exit;
    private final List<Tread> treads;
    private final List<int[]> newel;
    private final boolean soffits;

    private DeckStairs(AirframeLayout layout, int[] entry, List<Tread> treads, int[] exit, List<int[]> newel, boolean soffits) {
        this.layout = layout;
        this.floor = layout.floorY();
        this.deck = layout.upperDeckY();
        this.entry = entry;
        this.treads = treads;
        this.exit = exit;
        this.newel = newel;
        this.soffits = soffits;
    }

    static DeckStairs round(AirframeLayout layout, int east, int north, int across, int along) {
        int west = east - across + 1;
        int south = north + along - 1;
        List<int[]> ring = new ArrayList<>();
        for (int z = south; z > north; z--) {
            ring.add(new int[]{east, z});
        }
        for (int x = east; x > west; x--) {
            ring.add(new int[]{x, north});
        }
        for (int z = north; z < south; z++) {
            ring.add(new int[]{west, z});
        }
        for (int x = west; x < east; x++) {
            ring.add(new int[]{x, south});
        }
        List<Tread> treads = new ArrayList<>();
        int row = layout.floorY();
        int k = 0;
        while (row < layout.upperDeckY()) {
            k++;
            int[] at = ring.get(k % ring.size());
            if ((at[0] == east || at[0] == west) && (at[1] == north || at[1] == south)) {
                treads.add(new Tread(at[0], at[1], row, null));
            } else {
                int[] next = ring.get((k + 1) % ring.size());
                row++;
                treads.add(new Tread(at[0], at[1], row, Direction.fromDelta(next[0] - at[0], 0, next[1] - at[1])));
            }
        }
        List<int[]> newel = new ArrayList<>();
        for (int x = west + 1; x < east; x++) {
            for (int z = north + 1; z < south; z++) {
                newel.add(new int[]{x, z});
            }
        }
        return new DeckStairs(layout, ring.getFirst(), treads, ring.get((k + 1) % ring.size()), newel, false);
    }

    static DeckStairs straight(AirframeLayout layout, int x, int z, Direction climb) {
        int rise = layout.upperDeckY() - layout.floorY();
        List<Tread> treads = new ArrayList<>();
        for (int k = 0; k < rise; k++) {
            treads.add(new Tread(x + k * climb.getStepX(), z + k * climb.getStepZ(), layout.floorY() + 1 + k, climb));
        }
        int[] entry = {x - climb.getStepX(), z - climb.getStepZ()};
        int[] exit = {x + rise * climb.getStepX(), z + rise * climb.getStepZ()};
        return new DeckStairs(layout, entry, treads, exit, List.of(), true);
    }

    int exitStation() {
        return exit[1];
    }

    private double reach(int i) {
        return Math.max(treads.get(i).top(), i + 1 < treads.size() ? treads.get(i + 1).first() : deck + 1);
    }

    boolean fits() {
        Set<BlockPos> laid = new HashSet<>();
        for (Tread tread : treads) {
            laid.add(new BlockPos(tread.x(), tread.row(), tread.z()));
        }
        for (int[] at : newel) {
            for (int y = floor + 1; y < deck; y++) {
                laid.add(new BlockPos(at[0], y, at[1]));
            }
        }
        for (BlockPos pos : laid) {
            if (!openable(pos.getX(), pos.getY(), pos.getZ()) || pos.getY() <= floor + HEADROOM && layout.inDoorAisle(pos.getZ())) {
                return false;
            }
        }
        for (int i = 0; i < treads.size(); i++) {
            Tread tread = treads.get(i);
            for (int y = tread.row() + 1; y < reach(i) + HEADROOM; y++) {
                if (laid.contains(new BlockPos(tread.x(), y, tread.z())) || !openable(tread.x(), y, tread.z())) {
                    return false;
                }
            }
        }
        return clear(entry, floor + 1, floor + HEADROOM) && openable(exit[0], deck, exit[1]) && clear(exit, deck + 1, deck + HEADROOM);
    }

    private boolean openable(int x, int y, int z) {
        return layout.isOpen(x, y, z) || y == deck && layout.isCabinFloor(x, y, z);
    }

    private boolean clear(int[] at, int from, int to) {
        for (int y = from; y <= to; y++) {
            if (!layout.isOpen(at[0], y, at[1])) {
                return false;
            }
        }
        return true;
    }

    void lay() {
        BlockState landing = SkylinersRegistry.CABIN_LANDING.get().defaultBlockState();
        BlockState stair = SkylinersRegistry.CABIN_STAIRS.get().defaultBlockState();
        for (int[] at : newel) {
            for (int y = floor + 1; y < deck; y++) {
                layout.set(at[0], y, at[1], landing);
            }
        }
        for (Tread tread : treads) {
            if (tread.climb() == null) {
                layout.set(tread.x(), tread.row(), tread.z(), landing);
                continue;
            }
            layout.set(tread.x(), tread.row(), tread.z(), stair.setValue(CabinStairsBlock.FACING, tread.climb()));
            if (soffits && layout.isOpen(tread.x(), tread.row() - 1, tread.z())) {
                layout.set(tread.x(), tread.row() - 1, tread.z(),
                    stair.setValue(CabinStairsBlock.FACING, tread.climb().getOpposite()).setValue(CabinStairsBlock.HALF, Half.TOP));
            }
        }
        if (layout.isOpen(exit[0], deck, exit[1])) {
            layout.set(exit[0], deck, exit[1], landing);
        }
        for (int i = 0; i < treads.size(); i++) {
            Tread tread = treads.get(i);
            if (tread.row() < deck && reach(i) + HEADROOM > deck && layout.isCabinFloor(tread.x(), deck, tread.z())) {
                layout.set(tread.x(), deck, tread.z(), Blocks.AIR.defaultBlockState());
            }
        }
        for (int i = 0; i < treads.size(); i++) {
            railOpenSides(at(i), treads.get(i).row(), i == 0 ? entry : at(i - 1), i + 1 < treads.size() ? at(i + 1) : exit);
        }
        railOpenSides(exit, deck, at(treads.size() - 1), exit);
    }

    private int[] at(int i) {
        return new int[]{treads.get(i).x(), treads.get(i).z()};
    }

    private void railOpenSides(int[] at, int row, int[] from, int[] to) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int x = at[0] + side.getStepX();
            int z = at[1] + side.getStepZ();
            if (!(x == from[0] && z == from[1]) && !(x == to[0] && z == to[1]) && dropsAway(layout, x, row, z)) {
                rail(layout, at[0], row + 1, at[1], side);
            }
        }
    }

    static boolean dropsAway(AirframeLayout layout, int x, int row, int z) {
        BlockState there = layout.stateAt(x, row, z);
        return layout.inFuselage(x, row, z) && !full(there) && !(there.getBlock() instanceof StairBlock)
            && !full(layout.stateAt(x, row + 1, z));
    }

    private static boolean full(BlockState state) {
        return state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    static void rail(AirframeLayout layout, int x, int y, int z, Direction side) {
        BlockState rail = SkylinersRegistry.CABIN_RAIL.get().defaultBlockState();
        BlockState there = layout.stateAt(x, y, z);
        if (layout.isOpen(x, y, z) || there.is(rail.getBlock())) {
            layout.set(x, y, z, CabinRailBlock.along(there, side, layout.stateAt(x, y - 1, z), rail));
        }
    }
}
