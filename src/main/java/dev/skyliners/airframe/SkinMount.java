package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

record SkinMount(BlockPos at, Direction facing) {
    private static final double SEARCH_IN = 3;
    private static final double SEARCH_OUT = 1;
    private static final double STEP = 0.5;

    @Nullable
    static SkinMount find(RocketLayout layout, double round, int y, int rows) {
        return find(layout, round, y, rows, null);
    }

    @Nullable
    static SkinMount find(RocketLayout layout, double round, int y, int rows, @Nullable Direction facing) {
        SkinMount found = null;
        for (double out = layout.radius() - SEARCH_IN; out <= layout.radius() + SEARCH_OUT; out += STEP) {
            BlockPos on = new BlockPos(RocketRoom.across(out, round), y, RocketRoom.along(out, round));
            for (BlockPos at : List.of(on, on.relative(outward(on, true)), on.relative(outward(on, false)))) {
                SkinMount mount = at(layout, at, rows, facing);
                if (mount != null && (found == null || farther(at, found.at()))) {
                    found = mount;
                }
            }
        }
        return found;
    }

    private static Direction outward(BlockPos at, boolean across) {
        if (across) {
            return at.getX() < 0 ? Direction.WEST : Direction.EAST;
        }
        return at.getZ() < 0 ? Direction.NORTH : Direction.SOUTH;
    }

    @Nullable
    private static SkinMount at(RocketLayout layout, BlockPos at, int rows, @Nullable Direction facing) {
        Direction back = skinBeside(layout, at.getX(), at.getY(), at.getZ(), facing == null ? null : facing.getOpposite());
        if (back == null) {
            return null;
        }
        for (int up = 0; up < rows; up++) {
            if (!layout.isOpen(at.getX(), at.getY() + up, at.getZ())) {
                return null;
            }
        }
        return new SkinMount(at, back.getOpposite());
    }

    private static boolean farther(BlockPos at, BlockPos than) {
        return at.getX() * at.getX() + at.getZ() * at.getZ() > than.getX() * than.getX() + than.getZ() * than.getZ();
    }

    @Nullable
    private static Direction skinBeside(RocketLayout layout, int x, int y, int z, @Nullable Direction only) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean outward = side.getStepX() * x + side.getStepZ() * z > 0 && (only == null || side == only);
            if (outward && layout.stateAt(x + side.getStepX(), y, z + side.getStepZ()).is(SkylinersRegistry.ZEPPELIN_COVER.get())) {
                return side;
            }
        }
        return null;
    }
}
