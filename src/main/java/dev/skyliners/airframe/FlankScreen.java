package dev.skyliners.airframe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public record FlankScreen(int front, int length, double top, double bottom, double radius) {
    private static final double OFF_THE_COVER = 0.6;
    private static final FlankScreen FULL = along(ZeppelinSize.FULL, 190, 64, 3, 23);
    private static final FlankScreen HALF = along(ZeppelinSize.HALF, 60, 64, 15, 26);

    public static FlankScreen of(ZeppelinSize size) {
        return switch (size) {
            case HALF -> HALF;
            case FULL -> FULL;
        };
    }

    private static FlankScreen along(ZeppelinSize size, int front, int length, double top, double bottom) {
        return new FlankScreen(front, length, top, bottom, size.radiusAt(front + length / 2.0) + OFF_THE_COVER);
    }

    public double height() {
        return bottom - top;
    }

    public boolean covers(double along, double out, double up) {
        double round = Math.atan2(-up, Math.abs(out)) * radius;
        return along >= front + 0.5 && along <= front + 0.5 + length && round >= top && round <= bottom;
    }

    public AABB around(BlockPos axis, Direction aft) {
        Vec3 from = Vec3.atLowerCornerOf(axis);
        double reach = radius + 1;
        return new AABB(from, from.add(Vec3.atLowerCornerOf(aft.getNormal()).scale(length))).inflate(reach, 0, reach)
            .expandTowards(0, -(bottom + 1), 0).expandTowards(0, 1, 0);
    }
}
