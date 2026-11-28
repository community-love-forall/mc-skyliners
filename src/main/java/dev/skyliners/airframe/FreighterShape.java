package dev.skyliners.airframe;

final class FreighterShape {
    static final double RADIUS = 12.5;
    static final double MIDDLE = 3.4;
    static final double RIM_HALF = 0.9;
    static final double CROWN = 1.8;
    static final double SAG = 1.0;
    static final double GAP_HALF = 1.8;
    static final double GAP_BACK = -8.5;
    static final double PRONG_TIP = -22.25;
    static final double PRONG_OUT_TIP = 5.0;
    static final double PRONG_OUT_ROOT = 6.6;
    static final double PRONG_ROOT = -11;
    static final double PRONG_BACK = -6;
    static final double PRONG_TOP_ROOT = 4.4;
    static final double PRONG_UNDER_ROOT = 2.4;
    static final double PRONG_TOP_TIP = 4.1;
    static final double PRONG_UNDER_TIP = 2.7;
    static final double TUBE_OUT = 9.5;
    static final double TUBE_UP = 4.0;
    static final double TUBE_RADIUS = 1.5;
    static final double TUBE_FROM = -3;
    static final double POD_FROM = -12;
    static final double POD_UP = 4.4;
    static final double POD_RADIUS = 2.4;
    static final double NOSE_FROM = -14;
    static final double POD_TIP = -16.5;
    static final double TIP_RADIUS = 1.0;
    static final double TOP_DOME = 1.3;
    static final double TOP_DOME_CROWN = 6.8;
    static final double BELLY_DOME = 1.0;
    static final double BELLY_DOME_FOOT = 0.8;
    static final double COLLAR_BACK = 2.5;
    static final double COLLAR_PROUD = 0.3;
    static final double COLLAR_RADIUS = 1.3;
    static final double SIDE_REACH = Math.sqrt(RADIUS * RADIUS - COLLAR_BACK * COLLAR_BACK) + COLLAR_PROUD;
    static final double[][] LEGS = {{0, -7.8}, {8.5, 3}, {-8.5, 3}, {5.5, 8.5}, {-5.5, 8.5}};
    private static final double STEP = 0.01;

    private FreighterShape() {
    }

    enum Part {
        DISC, PRONG, TUBE, POD, DOME, COLLAR
    }

    static double depth(double x, double y, double z) {
        double hull = Double.MAX_VALUE;
        for (Part part : Part.values()) {
            hull = Math.min(hull, depth(part, x, y, z));
        }
        return Math.max(hull, -gap(x, z));
    }

    static double depth(Part part, double x, double y, double z) {
        return switch (part) {
            case DISC -> disc(x, y, z);
            case PRONG -> prong(Math.abs(x), y, z);
            case TUBE -> tube(x, y, z);
            case POD -> pod(x, y, z);
            case DOME -> domes(x, y, z);
            case COLLAR -> collar(Math.abs(x), y, z);
        };
    }

    static Part nearest(double x, double y, double z) {
        Part nearest = Part.DISC;
        double least = Double.MAX_VALUE;
        for (Part part : Part.values()) {
            double depth = depth(part, x, y, z);
            if (depth < least) {
                least = depth;
                nearest = part;
            }
        }
        return nearest;
    }

    static double[] outward(double x, double y, double z) {
        double dx = depth(x + STEP, y, z) - depth(x - STEP, y, z);
        double dy = depth(x, y + STEP, z) - depth(x, y - STEP, z);
        double dz = depth(x, y, z + STEP) - depth(x, y, z - STEP);
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return length < 1e-12 ? new double[]{0, 1, 0} : new double[]{dx / length, dy / length, dz / length};
    }

    static double top(double out) {
        return MIDDLE + RIM_HALF + CROWN * lens(out);
    }

    static double belly(double out) {
        return MIDDLE - RIM_HALF - SAG * lens(out);
    }

    private static double lens(double out) {
        double share = Math.min(out / RADIUS, 1);
        return 1 - share * share;
    }

    private static double disc(double x, double y, double z) {
        double out = Math.hypot(x, z);
        double rise = 2 * CROWN * Math.min(out, RADIUS) / (RADIUS * RADIUS);
        double fall = 2 * SAG * Math.min(out, RADIUS) / (RADIUS * RADIUS);
        double over = (y - top(out)) / Math.sqrt(1 + rise * rise);
        double under = (belly(out) - y) / Math.sqrt(1 + fall * fall);
        return Math.max(out - RADIUS, Math.max(over, under));
    }

    private static double prong(double across, double y, double z) {
        double along = Math.clamp((z - PRONG_TIP) / (PRONG_ROOT - PRONG_TIP), 0, 1);
        double edge = PRONG_OUT_TIP + (PRONG_OUT_ROOT - PRONG_OUT_TIP) * along;
        double narrowing = z < PRONG_ROOT ? (PRONG_OUT_ROOT - PRONG_OUT_TIP) / (PRONG_ROOT - PRONG_TIP) : 0;
        double outer = (across - edge) / Math.sqrt(1 + narrowing * narrowing);
        double top = PRONG_TOP_TIP + (PRONG_TOP_ROOT - PRONG_TOP_TIP) * along;
        double under = PRONG_UNDER_TIP + (PRONG_UNDER_ROOT - PRONG_UNDER_TIP) * along;
        double sides = Math.max(GAP_HALF - across, outer);
        double ends = Math.max(PRONG_TIP - z, z - PRONG_BACK);
        return Math.max(Math.max(sides, ends), Math.max(y - top, under - y));
    }

    private static double tube(double x, double y, double z) {
        double round = Math.hypot(x - TUBE_OUT, y - TUBE_UP) - TUBE_RADIUS;
        return Math.max(round, Math.max(POD_FROM - z, z - TUBE_FROM));
    }

    private static double pod(double x, double y, double z) {
        double across = Math.hypot(x - TUBE_OUT, y - POD_UP);
        double side = z >= NOSE_FROM ? across - POD_RADIUS : shoulder(Math.max(across - TIP_RADIUS, 0), NOSE_FROM - z);
        return Math.max(side, Math.max(POD_TIP - z, z - POD_FROM));
    }

    private static double shoulder(double out, double ahead) {
        double wide = POD_RADIUS - TIP_RADIUS;
        double deep = NOSE_FROM - POD_TIP;
        double share = Math.hypot(out / wide, ahead / deep);
        double gradient = Math.hypot(out / (wide * wide), ahead / (deep * deep));
        return gradient < Math.ulp(1.0) ? -Math.min(wide, deep) : share * (share - 1) / gradient;
    }

    private static double domes(double x, double y, double z) {
        double across = Math.hypot(x, z);
        double topBall = Math.hypot(across, y - (TOP_DOME_CROWN - TOP_DOME)) - TOP_DOME;
        double bellyBall = Math.hypot(across, y - (BELLY_DOME_FOOT + BELLY_DOME)) - BELLY_DOME;
        return Math.min(topBall, bellyBall);
    }

    private static double collar(double across, double y, double z) {
        double round = Math.hypot(y - MIDDLE, z - COLLAR_BACK) - COLLAR_RADIUS;
        double rim = Math.sqrt(RADIUS * RADIUS - COLLAR_BACK * COLLAR_BACK);
        return Math.max(round, Math.max(rim - 1 - across, across - (rim + COLLAR_PROUD)));
    }

    private static double gap(double x, double z) {
        return Math.max(Math.abs(x) - GAP_HALF, z - GAP_BACK);
    }
}
