package dev.skyliners.floorwindow;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class WindowDisc {
    public static final int FULL = 9;
    public static final int SMALLEST = 2;
    private static final double MARGIN = 0.3;

    private WindowDisc() {
    }

    public static double radius(int size) {
        return size / 2.0 - MARGIN;
    }

    public static int sized(int size) {
        return Math.clamp(size, SMALLEST, FULL);
    }

    public static Direction[] across(Direction out) {
        return out.getAxis().isVertical() ? new Direction[] {Direction.EAST, Direction.SOUTH} : new Direction[] {out.getClockWise(), Direction.UP};
    }

    public static int halfBlocks(BlockPos offset, Direction way) {
        return offset.getX() * way.getStepX() + offset.getY() * way.getStepY() + offset.getZ() * way.getStepZ();
    }

    public static List<BlockPos> blocks(BlockPos from, BlockPos toMiddle, int size, Direction out) {
        Direction[] across = across(out);
        double middleU = halfBlocks(toMiddle, across[0]) / 2.0;
        double middleV = halfBlocks(toMiddle, across[1]) / 2.0;
        double radius = radius(size);
        int reach = (int) Math.ceil(radius + 0.5);
        List<BlockPos> blocks = new ArrayList<>();
        for (int u = (int) Math.floor(middleU) - reach; u <= (int) Math.ceil(middleU) + reach; u++) {
            addColumn(blocks, from.relative(across[0], u), across[1], u - middleU, middleV, radius);
        }
        return List.copyOf(blocks);
    }

    private static void addColumn(List<BlockPos> blocks, BlockPos column, Direction up, double along, double middleV, double radius) {
        int reach = (int) Math.ceil(radius + 0.5);
        double nearAlong = Math.max(0, Math.abs(along) - 0.5);
        for (int v = (int) Math.floor(middleV) - reach; v <= (int) Math.ceil(middleV) + reach; v++) {
            double nearUp = Math.max(0, Math.abs(v - middleV) - 0.5);
            if (Math.hypot(nearAlong, nearUp) < radius) {
                blocks.add(column.relative(up, v));
            }
        }
    }
}
