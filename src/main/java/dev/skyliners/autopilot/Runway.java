package dev.skyliners.autopilot;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public record Runway(double x, double z, double heading, int elevation, double rollout) {
    double alongX() {
        return -Math.sin(Math.toRadians(heading));
    }

    double alongZ() {
        return Math.cos(Math.toRadians(heading));
    }

    double rightX() {
        return -alongZ();
    }

    double rightZ() {
        return alongX();
    }

    int columnX(double along, double across) {
        return Mth.floor(x + along * alongX() + across * rightX());
    }

    int columnZ(double along, double across) {
        return Mth.floor(z + along * alongZ() + across * rightZ());
    }

    double along(Vec3 point) {
        return (point.x - x) * alongX() + (point.z - z) * alongZ();
    }

    double across(Vec3 point) {
        return (point.x - x) * rightX() + (point.z - z) * rightZ();
    }

    Vec3 point(double along, double across) {
        return new Vec3(x + along * alongX() + across * rightX(), 0, z + along * alongZ() + across * rightZ());
    }

    public Vec3 start() {
        return point(-RunwayCheck.TOUCHDOWN_SCATTER, 0);
    }

    public Vec3 end() {
        return point(RunwayCheck.TOUCHDOWN_SCATTER + rollout, 0);
    }

    void save(CompoundTag tag, String key) {
        CompoundTag runway = new CompoundTag();
        runway.putDouble("X", x);
        runway.putDouble("Z", z);
        runway.putDouble("Heading", heading);
        runway.putInt("Elevation", elevation);
        runway.putDouble("Rollout", rollout);
        tag.put(key, runway);
    }

    @Nullable
    static Runway load(CompoundTag tag, String key) {
        if (!tag.contains(key)) {
            return null;
        }
        CompoundTag runway = tag.getCompound(key);
        return new Runway(runway.getDouble("X"), runway.getDouble("Z"), runway.getDouble("Heading"), runway.getInt("Elevation"),
            runway.getDouble("Rollout"));
    }
}
