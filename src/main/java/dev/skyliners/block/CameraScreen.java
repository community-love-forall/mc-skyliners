package dev.skyliners.block;

import dev.skyliners.airframe.CameraSpot;
import net.minecraft.world.phys.Vec3;

public interface CameraScreen {
    CameraSpot camera();

    Vec3 faceMiddle();

    Vec3 faceOut();

    double faceReach();
}
