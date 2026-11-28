package dev.skyliners.airframe;

import dev.skyliners.autopilot.Craft;

public enum FreighterCamera implements CameraSpot {
    UNDERSIDE(-Frame.HEAD_OUT, Frame.UNDER_BELLY, Frame.TIP_BACK, 0, -89, 80, 0, 0, 0, 0xFF46E070),
    PRONGS(-Frame.HEAD_OUT, FreighterShape.MIDDLE, Frame.GAP_BACK, 0, -5, 80, 0, 0, 0, 0xFFFF8A3C),
    ASTERN(-Frame.HEAD_OUT, Frame.ASTERN_UP, Frame.ASTERN_BACK, 0, -18, 75, 0, 0, 0, 0xFFB46CF0),
    CIRCLING(-Frame.HEAD_OUT, FreighterShape.MIDDLE, Frame.TIP_BACK, 0, 0, 60, 70, 12, 120, 0xFF46C8F0);

    private static final class Frame {
        static final double HEAD_OUT = (Math.round(FreighterShape.TUBE_OUT * FreighterLayout.SCALE) + 0.5) / FreighterLayout.SCALE;
        static final double TIP_BACK = -(Math.floor(FreighterShape.PRONG_TIP * FreighterLayout.SCALE) - 1) / FreighterLayout.SCALE;
        static final double UNDER_BELLY = FreighterShape.BELLY_DOME_FOOT - 0.3;
        static final double GAP_BACK = TIP_BACK + FreighterShape.GAP_BACK - 0.5;
        static final double ASTERN_UP = FreighterShape.TOP_DOME_CROWN + 3;
        static final double ASTERN_BACK = TIP_BACK + FreighterShape.RADIUS + 8;

        private Frame() {
        }
    }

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

    FreighterCamera(double across, double up, double back, double yaw, double pitch, double fov, double orbitRadius, double orbitRise,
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
        return Craft.FREIGHTER;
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
}
