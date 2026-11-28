package dev.skyliners.airframe;

final class AirframeShape {
    static final double LENGTH = 72.7;
    static final double WIDTH = 7.14;
    static final double HEIGHT = 8.41;
    static final double NOSE_LENGTH = 9.0;
    static final double TAIL_START = 48.0;
    static final double NOSE_TIP = 0.38;
    private static final double SECTION_EXPONENT = 2.4;
    static final double FLOOR = 0.30;
    static final double UPPER_DECK = 3.0;

    static final double WING_ROOT_LEADING_EDGE = 27.0;
    static final double WING_SWEEP = 0.70;
    static final double WING_ROOT_CHORD = 19.0;
    static final double WING_TIP_CHORD = 4.0;
    static final double WING_HALF_SPAN = 39.9;
    static final double WING_ROOT_Y = 1.4;
    static final double WING_DIHEDRAL = 0.098;
    static final double WING_ROOT_THICKNESS = 1.9;
    static final double WING_TIP_THICKNESS = 0.5;

    static final double[] ENGINE_X = {14.6, 25.7};
    static final double NACELLE_RADIUS = 1.55;
    static final double NACELLE_LENGTH = 7.0;
    static final double NACELLE_DROP = 2.1;
    static final double NACELLE_AHEAD = 3.6;
    private static final double CONE_START = 0.7 * NACELLE_LENGTH;
    private static final double CONE_NARROWING = 0.35;
    static final double INTAKE_MOUTH = 0.8;

    static final double FIN_ROOT_LEADING_EDGE = 56.0;
    static final double FIN_SWEEP = 0.9;
    static final double FIN_ROOT_CHORD = 13.0;
    static final double FIN_TIP_CHORD = 5.5;
    static final double FIN_HEIGHT = 15.0;
    static final double FIN_ROOT_THICKNESS = 1.4;
    static final double FIN_TIP_THICKNESS = 0.5;

    static final double STABILIZER_ROOT_LEADING_EDGE = 59.0;
    static final double STABILIZER_SWEEP = 0.75;
    static final double STABILIZER_ROOT_CHORD = 10.0;
    static final double STABILIZER_TIP_CHORD = 3.5;
    static final double STABILIZER_HALF_SPAN = 15.2;
    static final double STABILIZER_Y = 0.6 * HEIGHT;
    static final double STABILIZER_DIHEDRAL = 0.12;
    static final double STABILIZER_ROOT_THICKNESS = 1.1;
    static final double STABILIZER_TIP_THICKNESS = 0.4;

    static final double[] PASSENGER_DOORS = {11.5, 25.0, 50.0};
    static final double BEACON_STATION = 34.0;
    static final double CARGO_DOOR = 49.0;

    static final double NOSE_GEAR_Z = 6.5;
    static final double LASER_TURRET_Z = 3;
    static final double[] LASER_TURRET_BELLY_Z = {18.0, 33.0, 47.5};
    static final double[] LASER_TURRET_WING_X = {9.5, 20.0};
    static final double[][] MAIN_GEAR = {{5.5, 1.5}, {2.2, 3.5}};
    static final double GROUND_CLEARANCE = 1.5;

    private AirframeShape() {
    }

    record Section(double halfWidth, double bottom, double top) {
    }

    static Section section(double z) {
        if (z < 0 || z > LENGTH) {
            return null;
        }
        if (z < NOSE_LENGTH) {
            double along = 1 - z / NOSE_LENGTH;
            double f = Math.max(0.08, Math.sqrt(1 - along * along));
            double tip = NOSE_TIP * HEIGHT;
            return new Section(WIDTH / 2 * f, tip - tip * f, tip + (HEIGHT - tip) * crown(z));
        }
        if (z <= TAIL_START) {
            return new Section(WIDTH / 2, 0, HEIGHT);
        }
        double s = (z - TAIL_START) / (LENGTH - TAIL_START);
        return new Section(WIDTH / 2 * (1 - 0.82 * s), HEIGHT * 0.72 * Math.pow(s, 1.15), HEIGHT * (1 - 0.18 * s * s));
    }

    static double crown(double z) {
        double along = 1 - z / NOSE_LENGTH;
        return Math.max(0.08, 1 - along * along);
    }

    static boolean inFuselage(double x, double y, double z) {
        return field(x, y, z) <= 1;
    }

    static double field(double x, double y, double z) {
        Section section = section(z);
        if (section == null) {
            return 2;
        }
        double centre = (section.bottom() + section.top()) / 2;
        double radius = (section.top() - section.bottom()) / 2;
        return Math.pow(Math.abs(x) / section.halfWidth(), SECTION_EXPONENT)
            + Math.pow(Math.abs(y - centre) / radius, SECTION_EXPONENT);
    }

    static double[] outward(double x, double y, double z) {
        double h = 0.02;
        double gx = field(x + h, y, z) - field(x - h, y, z);
        double gy = field(x, y + h, z) - field(x, y - h, z);
        double gz = field(x, y, z + h) - field(x, y, z - h);
        double length = Math.sqrt(gx * gx + gy * gy + gz * gz);
        return length < 1e-9 ? new double[]{0, 1, 0} : new double[]{gx / length, gy / length, gz / length};
    }

    static double airfoil(double chordwise) {
        if (chordwise < 0 || chordwise > 1) {
            return 0;
        }
        return 2.6 * Math.sqrt(chordwise) * (1 - chordwise);
    }

    static double wingLeadingEdge(double x) {
        return WING_ROOT_LEADING_EDGE + WING_SWEEP * x;
    }

    static double wingY(double x) {
        return WING_ROOT_Y + WING_DIHEDRAL * x;
    }

    static double nacelleFront(double x) {
        return wingLeadingEdge(x) - NACELLE_AHEAD;
    }

    static double nacelleY(double x) {
        return wingY(x) - NACELLE_DROP;
    }

    static double bellyHeight() {
        return GROUND_CLEARANCE + NACELLE_RADIUS - nacelleY(ENGINE_X[0]);
    }

    static double nacelleRadius(double along) {
        if (along < 0 || along > NACELLE_LENGTH) {
            return 0;
        }
        if (along < CONE_START) {
            return NACELLE_RADIUS;
        }
        return NACELLE_RADIUS * (1 - CONE_NARROWING * (along - CONE_START) / (NACELLE_LENGTH - CONE_START));
    }

    static double nacelleTaper(double along) {
        return along < CONE_START ? 0 : NACELLE_RADIUS * CONE_NARROWING / (NACELLE_LENGTH - CONE_START);
    }

    static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }
}
