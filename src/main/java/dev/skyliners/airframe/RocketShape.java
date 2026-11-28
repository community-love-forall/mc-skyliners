package dev.skyliners.airframe;

final class RocketShape {
    static final double HEIGHT = AirframeShape.LENGTH;
    static final double RADIUS = 5;
    static final double NOSE = 14;
    static final double NOSE_BASE = HEIGHT - NOSE;
    static final double BASE = 6;
    static final double FIN_TIP = 11;
    static final double FIN_FOOT = 9;
    static final double FIN_TIP_TOP = 8;
    static final double FIN_ROOT_TOP = 22;
    static final double DIAGONAL = Math.sqrt(0.5);
    static final double FRONT_REACH = FIN_TIP * DIAGONAL;
    private static final double OGIVE = (RADIUS * RADIUS + NOSE * NOSE) / (2 * RADIUS);

    private RocketShape() {
    }

    static double radius(double height, double base) {
        if (height < base || height >= HEIGHT) {
            return 0;
        }
        if (height <= NOSE_BASE) {
            return RADIUS;
        }
        double fromTip = HEIGHT - height;
        return Math.sqrt(OGIVE * OGIVE - (NOSE - fromTip) * (NOSE - fromTip)) + RADIUS - OGIVE;
    }

    private static double slope(double height) {
        if (height <= NOSE_BASE) {
            return 0;
        }
        double step = 0.01;
        return (radius(height + step, 0) - radius(height - step, 0)) / (2 * step);
    }

    static double depth(double x, double y, double z, double base) {
        double across = Math.hypot(x, z);
        double under = base - y;
        if (y >= HEIGHT) {
            return Math.max(under, Math.hypot(across, y - HEIGHT));
        }
        double s = slope(y);
        return Math.max(under, (across - radius(Math.max(y, base), base)) / Math.sqrt(1 + s * s));
    }

    static double[] outward(double x, double y, double z, double base) {
        double across = Math.hypot(x, z);
        if (base - y > across - radius(Math.max(y, base), base)) {
            return new double[]{0, -1, 0};
        }
        double s = slope(y);
        double length = Math.sqrt(1 + s * s);
        double nx = across < 1e-9 ? 0 : x / across;
        double nz = across < 1e-9 ? 0 : z / across;
        return new double[]{nx / length, -s / length, nz / length};
    }

    static double finReach(double height) {
        if (height < 0 || height > FIN_ROOT_TOP) {
            return 0;
        }
        if (height <= FIN_TIP_TOP) {
            return FIN_TIP;
        }
        return FIN_TIP - (FIN_TIP - RADIUS) * (height - FIN_TIP_TOP) / (FIN_ROOT_TOP - FIN_TIP_TOP);
    }

    static double finInner(double height, double base) {
        return height >= base ? 0 : FIN_FOOT - (FIN_FOOT - RADIUS) * height / base;
    }
}
