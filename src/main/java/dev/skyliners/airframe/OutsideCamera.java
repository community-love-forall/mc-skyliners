package dev.skyliners.airframe;

import static dev.skyliners.airframe.AirframeShape.*;

import dev.skyliners.autopilot.Craft;
import java.util.ArrayList;
import java.util.List;

public enum OutsideCamera implements CameraSpot {
    TAIL(0, bellyHeight() + HEIGHT + FIN_HEIGHT + 4, FIN_ROOT_LEADING_EDGE + FIN_SWEEP * FIN_HEIGHT + FIN_TIP_CHORD + 5, 0, -20, 100, 0xFF46C8F0),
    WING(WIDTH / 2 + 1.5, bellyHeight() + 6.5, WING_ROOT_LEADING_EDGE + WING_ROOT_CHORD, 75, -15, 90, 0xFF46E070),
    NOSE(0, bellyHeight() - 1, NOSE_GEAR_Z + 4, 0, -10, 80, 0xFFFF8A3C),
    FRONT(0, bellyHeight() + Windscreen.EYES, 0, 0, -15, 80, 0xFFFF6FAE);

    private static final double SLICE = 2;
    public static final List<double[][]> SIDE_VIEW = sideView();

    public final double across;
    public final double up;
    public final double back;
    public final double yaw;
    public final double pitch;
    public final double fov;
    private final int colour;

    OutsideCamera(double across, double up, double back, double yaw, double pitch, double fov, int colour) {
        this.across = across;
        this.up = up;
        this.back = back;
        this.yaw = yaw;
        this.pitch = pitch;
        this.fov = fov;
        this.colour = colour;
    }

    @Override
    public Craft craft() {
        return Craft.AIRLINER;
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

    public static OutsideCamera named(String name, OutsideCamera fallback) {
        for (OutsideCamera camera : values()) {
            if (camera.name().equals(name)) {
                return camera;
            }
        }
        return fallback;
    }

    private static List<double[][]> sideView() {
        List<double[][]> quads = new ArrayList<>();
        double belly = bellyHeight();
        double wingTip = WING_ROOT_LEADING_EDGE + WING_SWEEP * WING_HALF_SPAN;
        quads.add(new double[][]{
            {WING_ROOT_LEADING_EDGE, belly + wingY(0)}, {WING_ROOT_LEADING_EDGE + WING_ROOT_CHORD, belly + wingY(0)},
            {wingTip + WING_TIP_CHORD, belly + wingY(WING_HALF_SPAN)}, {wingTip, belly + wingY(WING_HALF_SPAN)}});
        double engineFront = nacelleFront(ENGINE_X[0]);
        double engine = belly + nacelleY(ENGINE_X[0]);
        quads.add(new double[][]{
            {engineFront, engine - NACELLE_RADIUS}, {engineFront + NACELLE_LENGTH, engine - NACELLE_RADIUS},
            {engineFront + NACELLE_LENGTH, engine + NACELLE_RADIUS}, {engineFront, engine + NACELLE_RADIUS}});
        for (double z = 0; z < LENGTH; z += SLICE) {
            quads.add(slice(z, Math.min(LENGTH, z + SLICE), belly));
        }
        double top = belly + HEIGHT;
        double tip = FIN_ROOT_LEADING_EDGE + FIN_SWEEP * FIN_HEIGHT;
        quads.add(new double[][]{
            {FIN_ROOT_LEADING_EDGE, top}, {FIN_ROOT_LEADING_EDGE + FIN_ROOT_CHORD, top},
            {tip + FIN_TIP_CHORD, top + FIN_HEIGHT}, {tip, top + FIN_HEIGHT}});
        return List.copyOf(quads);
    }

    private static double[][] slice(double from, double to, double belly) {
        Section front = section(from);
        Section rear = section(to);
        return new double[][]{
            {from, belly + front.bottom()}, {to, belly + rear.bottom()}, {to, belly + rear.top()}, {from, belly + front.top()}};
    }
}
