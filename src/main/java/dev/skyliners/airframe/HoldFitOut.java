package dev.skyliners.airframe;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CargoCrateBlock;
import dev.skyliners.block.CargoFloorBlock;
import dev.skyliners.block.CargoNetBlock;
import dev.skyliners.block.SuitcaseBlock;
import dev.skyliners.block.SuitcaseBlockEntity;
import dev.skyliners.block.UldContainerBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootTable;

final class HoldFitOut {
    private static final double BAY_CLEARANCE = 2;
    private static final int PILE_ROWS = 3;
    private static final int BAY_LENGTH = 4;
    private static final int LEAST_HEIGHT = 3;
    private static final int STANDING_ROOM = 2;
    private static final double[] SKY_WINDOW = {25, AirframeShape.BEACON_STATION - 2};
    private static final int WINDOW_INSET = 1;
    private static final double CONTAINER_CLEARANCE = 1;
    private static final int CONTAINER_MARGIN = 2;
    private static final int CONTAINER_GAP = 1;
    private static final int CONTAINER_WALKWAY = 3;
    private static final DyeColor[] COLOURS = SuitcaseBlock.COLOR.getPossibleValues().toArray(DyeColor[]::new);
    private static final ResourceKey<LootTable> SUITCASE = loot("suitcase");
    private static final ResourceKey<LootTable> GOLDEN_SUITCASE = loot("golden_suitcase");
    private static final ResourceKey<LootTable> CARE_PACKAGE = loot("care_package");

    private final AirframeLayout layout;
    private final int floor;

    HoldFitOut(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
    }

    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "chests/" + name));
    }

    void apply() {
        BlockPos bay = layout.bay();
        if (bay == null || floor - (bay.getY() + 1) < LEAST_HEIGHT) {
            return;
        }
        int bottom = bay.getY() + 1;
        int fore = bay.getZ();
        while (layout.isOpen(0, bottom, fore - 1)) {
            fore--;
        }
        int from = fore + 1;
        int to = bay.getZ() - (int) Math.ceil(BAY_CLEARANCE * layout.scale());
        if (to - from < BAY_LENGTH) {
            return;
        }
        skyWindow(bottom, from, to);
        List<BlockPos> starboard = new ArrayList<>();
        List<BlockPos> port = new ArrayList<>();
        List<BlockPos> nets = new ArrayList<>();
        for (int z = from; z <= to; z++) {
            stow(z, z - from, bottom, starboard, port, nets);
        }
        lace(nets);
        containers(bay, bottom);
        hide(port, from + (to - from) / 3, bottom + (PILE_ROWS + 1) / 2, 1);
        hide(starboard, from + 2 * (to - from) / 3, Math.min(floor - 1, bottom + PILE_ROWS), 2);
        BlockPos end = farEnd(bay, bottom);
        if (end.getZ() > bay.getZ()) {
            golden(end, Direction.NORTH, 3);
        }
        apron(bay);
    }

    private void containers(BlockPos bay, int bottom) {
        int first = bay.getZ() + 1 + (int) Math.ceil(CONTAINER_CLEARANCE * layout.scale());
        int door = (int) Math.round(AirframeShape.CARGO_DOOR * layout.scale());
        BlockPos hatch = hatch(bay.getZ(), door);
        int number = 0;
        for (int side : new int[]{1, -1}) {
            int last = door - CONTAINER_MARGIN;
            if (hatch != null && Integer.signum(hatch.getX()) == side) {
                last = Math.min(last, hatch.getZ() - CONTAINER_MARGIN);
            }
            int z = first;
            while (z + 1 <= last) {
                if (container(side, bottom, z, number % UldContainerBlock.NUMBER.getPossibleValues().size())) {
                    number++;
                    z += 2 + CONTAINER_GAP;
                } else {
                    z++;
                }
            }
        }
    }

    private boolean container(int side, int bottom, int z, int number) {
        int edge = 0;
        while (layout.isOpen(side * (edge + 1), bottom, z)) {
            edge++;
        }
        if (2 * (edge - 2) + 1 < CONTAINER_WALKWAY) {
            return false;
        }
        Direction facing = side > 0 ? Direction.SOUTH : Direction.NORTH;
        BlockPos origin = new BlockPos(side * (edge - 1), bottom, facing == Direction.NORTH ? z : z + 1);
        BlockState state = SkylinersRegistry.ULD_CONTAINER.get().defaultBlockState().setValue(UldContainerBlock.FACING, facing)
            .setValue(UldContainerBlock.NUMBER, number);
        Map<BlockPos, BlockState> corners = UldContainerBlock.corners(origin, state);
        for (BlockPos at : corners.keySet()) {
            boolean grounded = at.getY() > bottom || layout.isPlainHull(at.getX(), bottom - 1, at.getZ());
            if (!layout.isOpen(at.getX(), at.getY(), at.getZ()) || !grounded) {
                return false;
            }
        }
        corners.forEach((at, corner) -> layout.set(at.getX(), at.getY(), at.getZ(), corner));
        return true;
    }

    @Nullable
    private BlockPos hatch(int from, int to) {
        int half = (int) Math.ceil(AirframeShape.WIDTH / 2 * layout.scale());
        for (int z = from; z <= to; z++) {
            for (int x = -half; x <= half; x++) {
                if (layout.stateAt(x, floor, z).is(SkylinersRegistry.FLOOR_HATCH.get())) {
                    return new BlockPos(x, floor, z);
                }
            }
        }
        return null;
    }

    private void apron(BlockPos bay) {
        int y = bay.getY() + 1;
        for (int x = -1; x <= 1; x++) {
            for (int z = bay.getZ() - 1; z <= bay.getZ() + 1; z++) {
                if ((x != 0 || z != bay.getZ()) && layout.isPlainHull(x, y - 1, z)) {
                    layout.furnish(x, y, z, SkylinersRegistry.BALL_MAT.get().defaultBlockState());
                }
            }
        }
    }

    private void skyWindow(int bottom, int from, int to) {
        int first = Math.max(from, (int) Math.ceil(SKY_WINDOW[0] * layout.scale()));
        int last = Math.min(to, (int) Math.floor(SKY_WINDOW[1] * layout.scale()));
        for (int z = first; z <= last; z++) {
            int edge = 0;
            while (layout.isOpen(edge + 1, bottom, z)) {
                edge++;
            }
            int half = edge - 1 - WINDOW_INSET;
            for (int x = -half; x <= half; x++) {
                if (layout.isOpen(x, bottom, z) && layout.isPlainHull(x, bottom - 1, z)) {
                    layout.glaze(x, bottom - 1, z);
                }
            }
        }
    }

    private BlockPos farEnd(BlockPos bay, int bottom) {
        int y = bottom;
        int z = bay.getZ();
        while (true) {
            int next = y;
            while (next < floor && !layout.isOpen(0, next, z + 1)) {
                next++;
            }
            if (next > y + 1 || floor - next < STANDING_ROOM) {
                return new BlockPos(0, y, z);
            }
            y = next;
            z++;
        }
    }

    private void stow(int z, int along, int bottom, List<BlockPos> starboard, List<BlockPos> port, List<BlockPos> nets) {
        boolean gap = along % (BAY_LENGTH + 1) == BAY_LENGTH;
        boolean crates = along / (BAY_LENGTH + 1) % 2 == 0;
        for (int side : new int[]{1, -1}) {
            int edge = 0;
            while (layout.isOpen(side * (edge + 1), bottom, z)) {
                edge++;
            }
            if (edge > 1) {
                layout.furnish(side * (edge - 1), bottom, z, SkylinersRegistry.CARGO_FLOOR.get().defaultBlockState()
                    .setValue(CargoFloorBlock.FACING, side > 0 ? Direction.EAST : Direction.WEST));
            }
            if (gap) {
                continue;
            }
            for (int y = bottom; y < floor; y++) {
                if (layout.isOpen(side * edge, y, z)) {
                    layout.set(side * edge, y, z, SkylinersRegistry.CARGO_NET.get().defaultBlockState());
                    nets.add(new BlockPos(side * edge, y, z));
                }
            }
            pileLuggage(side, edge, bottom, z, crates, side > 0 ? starboard : port);
        }
    }

    private void pileLuggage(int side, int edge, int bottom, int z, boolean crates, List<BlockPos> cases) {
        Direction facing = side > 0 ? Direction.WEST : Direction.EAST;
        for (int y = bottom + 1; y <= Math.min(floor - 1, bottom + PILE_ROWS); y++) {
            for (int x = side * (edge + 1); layout.isOpen(x, y, z); x += side) {
                if (crates && y == bottom + 1 && x == side * (edge + 1)) {
                    crate(new BlockPos(x, y, z), facing);
                } else {
                    suitcase(new BlockPos(x, y, z), facing, COLOURS[Math.floorMod(3 * x + 5 * y + 7 * z, COLOURS.length)]);
                    cases.add(new BlockPos(x, y, z));
                }
            }
        }
    }

    private void lace(List<BlockPos> nets) {
        CargoNetBlock net = SkylinersRegistry.CARGO_NET.get();
        BlockGetter reader = new LayoutReader();
        for (BlockPos at : nets) {
            layout.set(at.getX(), at.getY(), at.getZ(), net.joined(layout.stateAt(at.getX(), at.getY(), at.getZ()), reader, at));
        }
    }

    private final class LayoutReader implements BlockGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            return layout.stateAt(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return Integer.MAX_VALUE;
        }

        @Override
        public int getMinBuildHeight() {
            return Integer.MIN_VALUE / 2;
        }
    }

    private void crate(BlockPos at, Direction facing) {
        layout.set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.CARGO_CRATE.get().defaultBlockState().setValue(CargoCrateBlock.FACING, facing));
        layout.fittings().put(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof RandomizableContainerBlockEntity crate) {
                crate.setLootTable(CARE_PACKAGE, 0);
                crate.unpackLootTable(null);
            }
        });
    }

    private void suitcase(BlockPos at, Direction facing, DyeColor colour) {
        layout.set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.SUITCASE.get().defaultBlockState()
            .setValue(SuitcaseBlock.FACING, facing).setValue(SuitcaseBlock.COLOR, colour));
        layout.fittings().put(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof SuitcaseBlockEntity suitcase) {
                suitcase.pack(SUITCASE, 0);
            }
        });
    }

    private void hide(List<BlockPos> pile, int z, int row, int index) {
        pile.stream()
            .min(Comparator.comparingInt((BlockPos at) -> Math.abs(at.getZ() - z))
                .thenComparingInt(at -> Math.abs(at.getY() - row))
                .thenComparingInt(at -> -Math.abs(at.getX())))
            .ifPresent(at -> golden(at, layout.stateAt(at.getX(), at.getY(), at.getZ()).getValue(SuitcaseBlock.FACING), index));
    }

    private void golden(BlockPos at, Direction facing, int index) {
        layout.set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.GOLDEN_SUITCASE.get().defaultBlockState().setValue(SuitcaseBlock.FACING, facing));
        layout.fittings().put(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof SuitcaseBlockEntity suitcase) {
                suitcase.pack(GOLDEN_SUITCASE, index);
            }
        });
    }
}
