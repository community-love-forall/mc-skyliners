package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LedPanelBlockEntity;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class FreighterWalls {
    private FreighterWalls() {
    }

    @Nullable
    static BlockPos nearest(HullLayout layout, int y, LedPanelBlockEntity.Wedge room, double from, double to, double towardX, double towardZ,
        int roomBefore) {
        return nearest(layout, y, room, from, to, towardX, towardZ, roomBefore, at -> true);
    }

    @Nullable
    static BlockPos nearest(HullLayout layout, int y, LedPanelBlockEntity.Wedge room, double from, double to, double towardX, double towardZ,
        int roomBefore, Predicate<BlockPos> also) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        int far = (int) Math.ceil(to);
        int across = 2 * far + 1;
        for (int block = 0; block < across * across; block++) {
            BlockPos at = new BlockPos(block / across - far, y, block % across - far);
            double distance = Math.hypot(at.getX() + 0.5 - towardX, at.getZ() + 0.5 - towardZ);
            if (distance < bestDistance && fits(layout, room, at, from, to) && openBefore(layout, at, roomBefore) && also.test(at)) {
                best = at;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static boolean fits(HullLayout layout, LedPanelBlockEntity.Wedge room, BlockPos at, double from, double to) {
        double out = Math.hypot(at.getX(), at.getZ());
        boolean near = out >= from && out <= to && out >= FreighterLayout.CORRIDOR && room.contains(at);
        return near && layout.isOpen(at.getX(), at.getY(), at.getZ()) && wallBehind(layout, at) != null;
    }

    private static boolean openBefore(HullLayout layout, BlockPos at, int blocks) {
        Direction behind = wallBehind(layout, at);
        if (behind == null) {
            return false;
        }
        for (int out = 1; out <= blocks; out++) {
            BlockPos before = at.relative(behind.getOpposite(), out);
            if (!layout.isOpen(before.getX(), before.getY(), before.getZ())) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    static Direction wallBehind(HullLayout layout, BlockPos at) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos before = at.relative(side.getOpposite());
            BlockPos behind = at.relative(side);
            boolean wall = layout.stateAt(behind.getX(), behind.getY(), behind.getZ()).is(SkylinersRegistry.PADDED_BULKHEAD.get());
            if (wall && layout.isOpen(before.getX(), before.getY(), before.getZ())) {
                return side;
            }
        }
        return null;
    }
}
