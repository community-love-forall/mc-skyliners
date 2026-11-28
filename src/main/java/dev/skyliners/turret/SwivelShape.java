package dev.skyliners.turret;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class SwivelShape {
    private static final double BARRELS_FROM = 0.35;
    private static final double BARREL_ROUND = 0.1;
    private static final double POD_BACK = 0.35;
    private static final double POD_HALF_WIDTH = 0.12;
    private static final double POD_HALF_HEIGHT = 0.2;
    private static final double STEP = 0.5;

    private SwivelShape() {
    }

    static VoxelShape of(float yaw, float pitch, boolean pods) {
        double barrelsOut = LaserCannonBlockEntity.BARRELS_APART + BARREL_ROUND;
        double barrelsTo = LaserCannonBlockEntity.BARREL + BARREL_ROUND;
        if (!pods) {
            return row(Shapes.empty(), yaw, pitch, BARRELS_FROM, barrelsTo, barrelsOut, BARREL_ROUND).optimize();
        }
        double podsTo = LaserCannonBlockEntity.POD_MOUTH;
        VoxelShape shape = row(Shapes.empty(), yaw, pitch, -POD_BACK, podsTo, LaserCannonBlockEntity.POD_OUT + POD_HALF_WIDTH,
            POD_HALF_HEIGHT);
        return row(shape, yaw, pitch, podsTo, barrelsTo, barrelsOut, BARREL_ROUND).optimize();
    }

    private static VoxelShape row(VoxelShape shape, float yaw, float pitch, double from, double to, double across, double up) {
        int pieces = Math.max(1, (int) Math.ceil((to - from) / STEP));
        VoxelShape row = shape;
        for (int piece = 0; piece < pieces; piece++) {
            double near = from + (to - from) * piece / pieces;
            double far = from + (to - from) * (piece + 1) / pieces;
            row = Shapes.joinUnoptimized(row, length(yaw, pitch, near, far, across, up), BooleanOp.OR);
        }
        return row;
    }

    private static VoxelShape length(float yaw, float pitch, double near, double far, double across, double up) {
        Vec3 low = new Vec3(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE);
        Vec3 high = low.scale(-1);
        for (int corner = 0; corner < 8; corner++) {
            Vec3 at = LaserCannonBlockEntity.tilted(yaw, pitch, (corner & 1) == 0 ? -across : across,
                (corner & 2) == 0 ? -up : up, (corner & 4) == 0 ? near : far);
            low = new Vec3(Math.min(low.x, at.x), Math.min(low.y, at.y), Math.min(low.z, at.z));
            high = new Vec3(Math.max(high.x, at.x), Math.max(high.y, at.y), Math.max(high.z, at.z));
        }
        double pivotUp = LaserCannonBlockEntity.PIVOT_UP;
        return Shapes.box(0.5 + low.x, pivotUp + low.y, 0.5 + low.z, 0.5 + high.x, pivotUp + high.y, 0.5 + high.z);
    }
}
