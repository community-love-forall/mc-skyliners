package dev.skyliners.client;

import dev.skyliners.airframe.CameraSpot;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

record CameraMount(Vec3 point, Vec3 forward, Vec3 up, double orbitRadius, double orbitRise, double orbitTicks, double farthest) {
    static CameraMount on(SableClient.Frame frame, double scale, CameraSpot camera) {
        Vec3 nose = Vec3.atLowerCornerOf(frame.nose().getNormal());
        Vec3 starboard = Vec3.atLowerCornerOf(frame.nose().getClockWise().getNormal());
        Vec3 above = new Vec3(0, 1, 0);
        Vec3 point = frame.origin().add(starboard.scale(camera.across() * scale)).add(above.scale(camera.up() * scale))
            .add(nose.scale(-camera.back() * scale));
        double yaw = Math.toRadians(camera.yaw());
        double pitch = Math.toRadians(camera.pitch());
        Vec3 level = nose.scale(Math.cos(yaw)).add(starboard.scale(Math.sin(yaw)));
        Vec3 forward = level.scale(Math.cos(pitch)).add(above.scale(Math.sin(pitch)));
        Vec3 up = level.scale(-Math.sin(pitch)).add(above.scale(Math.cos(pitch)));
        double farthest = camera.orbitRadius() > 0 ? (Math.hypot(camera.orbitRadius(), camera.orbitRise()) + camera.back()) * scale : 0;
        return new CameraMount(point, forward, up, camera.orbitRadius() * scale, camera.orbitRise() * scale, camera.orbitSeconds() * 20, farthest);
    }

    @Nullable
    SableClient.View view(float partialTick) {
        return view(partialTick, 0);
    }

    @Nullable
    SableClient.View view(float partialTick, double circled) {
        SableClient.View fixed = SableClient.view(point, forward, up, partialTick);
        return fixed == null || orbitTicks <= 0 ? fixed : circling(fixed.eye(), circled);
    }

    private SableClient.View circling(Vec3 middle, double circled) {
        double angle = circled % orbitTicks / orbitTicks * 2 * Math.PI;
        Vec3 eye = middle.add(Math.sin(angle) * orbitRadius, orbitRise, -Math.cos(angle) * orbitRadius);
        Vec3 looking = middle.subtract(eye).normalize();
        Vec3 right = looking.cross(new Vec3(0, 1, 0)).normalize();
        return new SableClient.View(eye, looking, right.cross(looking));
    }
}
