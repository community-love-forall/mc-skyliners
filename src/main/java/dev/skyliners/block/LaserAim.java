package dev.skyliners.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

final class LaserAim extends LaserLook {
    private static final int COLUMNS = 13;
    private static final double SIDE_TURRET = 10;

    private double left;
    private double right;

    @Override
    void outline(BoundingBox blocks, BlockPos turret, Direction nose, double muzzleY) {
        super.outline(blocks, turret, nose, muzzleY);
        Direction across = nose.getClockWise();
        double first = (blocks.minX() - turret.getX()) * across.getStepX() + (blocks.minZ() - turret.getZ()) * across.getStepZ();
        double second = (blocks.maxX() - turret.getX()) * across.getStepX() + (blocks.maxZ() - turret.getZ()) * across.getStepZ();
        left = Math.min(first, second);
        right = Math.max(first, second);
        double middle = (left + right) / 2;
        if (middle < -SIDE_TURRET) {
            left = middle;
        } else if (middle > SIDE_TURRET) {
            right = middle;
        }
    }

    double reach() {
        return Math.max(Math.max(-left, right), Math.max(-low, high));
    }

    @Override
    protected int rays() {
        return COLUMNS * ROWS;
    }

    @Override
    protected Ray ray(int index, Lookout look) {
        double out = left + (right - left) * (index % COLUMNS) / (COLUMNS - 1);
        return new Ray(look.muzzle().add(look.right().scale(out)).add(look.up().scale(rise(index / COLUMNS))), look.path());
    }

    @Override
    boolean inWay(Lookout look, Vec3 point) {
        Vec3 offset = point.subtract(look.muzzle());
        double ahead = offset.dot(look.path());
        double side = offset.dot(look.right());
        double rise = offset.dot(look.up());
        return ahead > 0 && ahead < look.range() && side >= left && side <= right && rise >= low && rise <= high;
    }
}
