package dev.skyliners.autopilot;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class Steering {
    private static final double MOST_TURN_IN = 45;
    private static final double TURN_IN = 90;

    private Steering() {
    }

    static double bearingTo(Vec3 from, double x, double z) {
        return Mth.wrapDegrees(Math.toDegrees(Math.atan2(-(x - from.x), z - from.z)));
    }

    static double round(boolean right, double middleX, double middleZ, double radius, Vec3 at) {
        double side = right ? 1 : -1;
        double toMiddle = bearingTo(at, middleX, middleZ);
        double off = Math.hypot(middleX - at.x, middleZ - at.z) - radius;
        double correction = Mth.clamp(off / radius * TURN_IN, -MOST_TURN_IN, MOST_TURN_IN);
        return Mth.wrapDegrees(toMiddle - side * (90 - correction));
    }
}
