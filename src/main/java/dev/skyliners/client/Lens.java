package dev.skyliners.client;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class Lens extends Marker {
    private final float eyes;

    Lens(Level level, float eyes) {
        super(EntityType.MARKER, level);
        this.eyes = eyes;
        refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(0, 0).withEyeHeight(eyes);
    }

    float point(Vec3 eye, Vec3 forward, Vec3 up) {
        float yaw = (float) Math.toDegrees(Math.atan2(-forward.x, forward.z));
        float pitch = (float) Math.toDegrees(-Math.asin(Mth.clamp(forward.y, -1, 1)));
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        Vec3 right = new Vec3(-Math.cos(yawRadians), 0, -Math.sin(yawRadians));
        Vec3 level = new Vec3(-Math.sin(pitchRadians) * Math.sin(yawRadians), Math.cos(pitchRadians), Math.sin(pitchRadians) * Math.cos(yawRadians));
        Vec3 feet = eye.subtract(0, getEyeHeight(), 0);
        setPos(feet);
        xo = feet.x;
        yo = feet.y;
        zo = feet.z;
        setYRot(yaw);
        yRotO = yaw;
        setXRot(pitch);
        xRotO = pitch;
        return (float) Math.toDegrees(Math.atan2(up.dot(right), up.dot(level)));
    }
}
