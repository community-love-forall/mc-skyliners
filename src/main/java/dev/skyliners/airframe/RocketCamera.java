package dev.skyliners.airframe;

import static dev.skyliners.airframe.RocketShape.*;

import dev.skyliners.autopilot.Craft;
import java.util.ArrayList;
import java.util.List;

public enum RocketCamera implements CameraSpot {
    SIDE(0, BASE + 2, FRONT_REACH - RADIUS - 2, 180, 62, 70, 0, 0, 0, 0xFFFF8A3C),
    LEG((FIN_TIP + 1) * DIAGONAL, FIN_TIP_TOP + 1, FRONT_REACH - (FIN_TIP + 1) * DIAGONAL, -135, -35, 80, 0, 0, 0, 0xFF46E070),
    ORBIT(0, HEIGHT / 2, FRONT_REACH, 0, 0, 60, 110, 10, 120, 0xFF46C8F0);

    private static final double SLICE = 2;
    public static final List<double[][]> SIDE_VIEW = sideView();

    private final double across;
    private final double up;
    private final double back;
    private final double yaw;
    private final double pitch;
    private final double fov;
    private final double orbitRadius;
    private final double orbitRise;
    private final double orbitSeconds;
    private final int colour;

    RocketCamera(double across, double up, double back, double yaw, double pitch, double fov, double orbitRadius, double orbitRise,
                 double orbitSeconds, int colour) {
        this.across = across;
        this.up = up;
        this.back = back;
        this.yaw = yaw;
        this.pitch = pitch;
        this.fov = fov;
        this.orbitRadius = orbitRadius;
        this.orbitRise = orbitRise;
        this.orbitSeconds = orbitSeconds;
        this.colour = colour;
    }

    @Override
    public Craft craft() {
        return Craft.ROCKET;
    }

    @Override
    public int colour() {
        return colour;
    }

    @Override
    public double across() {
        return across;
    }

    @Override
    public double up() {
        return up;
    }

    @Override
    public double back() {
        return back;
    }

    @Override
    public double yaw() {
        return yaw;
    }

    @Override
    public double pitch() {
        return pitch;
    }

    @Override
    public double fov() {
        return fov;
    }

    @Override
    public double orbitRadius() {
        return orbitRadius;
    }

    @Override
    public double orbitRise() {
        return orbitRise;
    }

    @Override
    public double orbitSeconds() {
        return orbitSeconds;
    }

    private static List<double[][]> sideView() {
        List<double[][]> quads = new ArrayList<>();
        double front = FRONT_REACH - RADIUS;
        double back = FRONT_REACH + RADIUS;
        quads.add(new double[][]{{front, BASE}, {back, BASE}, {back, NOSE_BASE}, {front, NOSE_BASE}});
        for (double h = NOSE_BASE; h < HEIGHT; h += SLICE) {
            double to = Math.min(HEIGHT, h + SLICE);
            double low = RocketShape.radius(h, BASE);
            double high = RocketShape.radius(to - 1e-6, BASE);
            quads.add(new double[][]{{FRONT_REACH - low, h}, {FRONT_REACH + low, h}, {FRONT_REACH + high, to}, {FRONT_REACH - high, to}});
        }
        for (int side = -1; side <= 1; side += 2) {
            quads.add(fin(side));
        }
        return List.copyOf(quads);
    }

    private static double[][] fin(int side) {
        double root = FRONT_REACH + side * RADIUS * DIAGONAL;
        double[][] corners = {
            {root, BASE}, {FRONT_REACH + side * FIN_FOOT * DIAGONAL, 0},
            {FRONT_REACH + side * FIN_TIP * DIAGONAL, FIN_TIP_TOP}, {root, FIN_ROOT_TOP}};
        return side > 0 ? corners : new double[][]{corners[3], corners[2], corners[1], corners[0]};
    }
}
