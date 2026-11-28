package dev.skyliners.autopilot;

import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

@FunctionalInterface
public interface Course {
    @Nullable
    Steer steer(ServerLevel level, AutopilotBlockEntity autopilot, Vec3 middle, double heading);

    record Steer(double heading, double speed) {
        public static Steer holdingThrust(double heading) {
            return new Steer(heading, Double.NaN);
        }

        public boolean holdsThrust() {
            return Double.isNaN(speed);
        }
    }
}
