package dev.skyliners.skywriting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.world.phys.Vec3;

public enum SkyShape {
    CIRCLE(SkyShape::round),
    HEART(SkyShape::heart),
    EIGHT(SkyShape::eight),
    WAVE(SkyShape::wave);

    private static final double RADIUS = 150;
    private static final double LOBE_RADIUS = 150;
    private static final double LOBE_APART = 150;
    private static final double WAVE_HEIGHT = 90;
    private static final double WAVE_LENGTH = 700;
    private static final double WAVES = 1.5;
    private static final int SAMPLES = 2000;
    private static final double STEP = 8;
    private static final int TANGENT_SAMPLES = 20;

    private static final List<Stretch> HEART_OUTLINE = heartOutline();
    private static final double HEART_LENGTH = HEART_OUTLINE.stream().mapToDouble(Stretch::length).sum();

    private final DoubleFunction<Vec3> curve;

    SkyShape(DoubleFunction<Vec3> curve) {
        this.curve = curve;
    }

    public List<Vec3> path() {
        List<Vec3> traced = new ArrayList<>();
        for (int k = 0; k <= SAMPLES; k++) {
            traced.add(curve.apply((double) k / SAMPLES));
        }
        return spaced(aligned(traced));
    }

    private static Vec3 round(double t) {
        return circle(t * 2 * Math.PI, 1);
    }

    private static Vec3 eight(double t) {
        return t < 0.5 ? circle(t * 4 * Math.PI, 1) : circle((t - 0.5) * 4 * Math.PI, -1);
    }

    private static Vec3 wave(double t) {
        return new Vec3(WAVE_HEIGHT * Math.sin(t * WAVES * 2 * Math.PI), 0, t * WAVES * WAVE_LENGTH);
    }

    private static Vec3 circle(double angle, int side) {
        return new Vec3(side * (RADIUS - RADIUS * Math.cos(angle)), 0, RADIUS * Math.sin(angle));
    }

    private static Vec3 heart(double t) {
        double along = t * HEART_LENGTH;
        for (Stretch stretch : HEART_OUTLINE) {
            if (along <= stretch.length()) {
                return stretch.at(along);
            }
            along -= stretch.length();
        }
        Stretch last = HEART_OUTLINE.get(HEART_OUTLINE.size() - 1);
        return last.at(last.length());
    }

    private static List<Stretch> heartOutline() {
        double diagonal = Math.sqrt(0.5);
        double dip = Math.atan2(Math.sqrt(LOBE_RADIUS * LOBE_RADIUS - LOBE_APART * LOBE_APART), -LOBE_APART);
        double lobeSweep = dip + Math.PI / 4;
        double sideX = LOBE_APART + LOBE_RADIUS * diagonal;
        double sideY = -LOBE_RADIUS * diagonal;
        double pointY = -LOBE_APART - LOBE_RADIUS * Math.sqrt(2);
        double roundX = RADIUS * diagonal;
        double roundY = pointY + RADIUS * diagonal;
        return List.of(
            new Arc(LOBE_APART, 0, LOBE_RADIUS, dip, lobeSweep),
            new Straight(sideX, sideY, roundX, roundY),
            new Arc(0, pointY + RADIUS * Math.sqrt(2), RADIUS, -Math.PI / 4, Math.PI / 2),
            new Straight(-roundX, roundY, -sideX, sideY),
            new Arc(-LOBE_APART, 0, LOBE_RADIUS, -3 * Math.PI / 4, lobeSweep));
    }

    private interface Stretch {
        double length();

        Vec3 at(double along);
    }

    private record Straight(double fromX, double fromZ, double toX, double toZ) implements Stretch {
        @Override
        public double length() {
            return Math.hypot(toX - fromX, toZ - fromZ);
        }

        @Override
        public Vec3 at(double along) {
            double share = along / length();
            return new Vec3(fromX + (toX - fromX) * share, 0, fromZ + (toZ - fromZ) * share);
        }
    }

    private record Arc(double centreX, double centreZ, double radius, double from, double sweep) implements Stretch {
        @Override
        public double length() {
            return radius * sweep;
        }

        @Override
        public Vec3 at(double along) {
            double angle = from - along / radius;
            return new Vec3(centreX + radius * Math.cos(angle), 0, centreZ + radius * Math.sin(angle));
        }
    }

    private static List<Vec3> aligned(List<Vec3> traced) {
        Vec3 start = traced.get(0);
        Vec3 tangent = traced.get(TANGENT_SAMPLES).subtract(start).normalize();
        double cos = tangent.z;
        double sin = tangent.x;
        List<Vec3> aligned = new ArrayList<>();
        for (Vec3 point : traced) {
            Vec3 off = point.subtract(start);
            aligned.add(new Vec3(off.x * cos - off.z * sin, 0, off.x * sin + off.z * cos));
        }
        return aligned;
    }

    private static List<Vec3> spaced(List<Vec3> traced) {
        List<Vec3> spaced = new ArrayList<>();
        spaced.add(traced.get(0));
        for (Vec3 point : traced) {
            if (point.distanceTo(spaced.get(spaced.size() - 1)) >= STEP) {
                spaced.add(point);
            }
        }
        spaced.add(traced.get(traced.size() - 1));
        return spaced;
    }
}
