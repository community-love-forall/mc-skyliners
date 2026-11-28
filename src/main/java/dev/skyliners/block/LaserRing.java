package dev.skyliners.block;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class LaserRing extends LaserLook {
    private static final int SECTORS = 6;
    private static final int BEARINGS = 8;

    private int sector;

    @Override
    protected int rays() {
        return BEARINGS * ROWS;
    }

    @Override
    protected Ray ray(int index, Lookout look) {
        double bearing = Mth.TWO_PI * (sector * BEARINGS + index % BEARINGS) / (SECTORS * BEARINGS);
        Vec3 nose = look.up().cross(look.right());
        Vec3 way = nose.scale(Math.cos(bearing)).add(look.right().scale(Math.sin(bearing)));
        return new Ray(look.muzzle().add(look.up().scale(rise(index / BEARINGS))), way);
    }

    @Override
    protected void swept() {
        sector = (sector + 1) % SECTORS;
    }

    @Override
    boolean inWay(Lookout look, Vec3 point) {
        Vec3 offset = point.subtract(look.muzzle());
        double rise = offset.dot(look.up());
        return offset.subtract(look.up().scale(rise)).length() < look.range() && rise >= low && rise <= high;
    }
}
