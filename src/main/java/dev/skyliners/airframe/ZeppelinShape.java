package dev.skyliners.airframe;

final class ZeppelinShape {
    static final double LENGTH = 245;
    static final double RADIUS = 20.6;
    private static final double NOSE = 0.2;
    static final double TAPER = 0.5;
    private static final double TAPER_POWER = 0.9;
    static final double AXIS_HEIGHT = 25;

    static final double FIRST_RING = 12;
    static final double LAST_RING = 228;
    static final int CELLS = 16;
    record CellFill(double gap, double halfWidth, double halfHeight, double rise) {
    }

    static final CellFill CELLS_FILL = new CellFill(1, 10, 6.5, 0.45);

    static final double CAR_FRONT = 30;
    static final double CAR_BACK = 44;
    static final double CAR_FLOOR = 0.5;

    static final double DECKS_FRONT = 54;

    static final double[] ENGINE_STATIONS = {132, 168};
    static final double ENGINE_DROP = 0.35;

    static final double FIN_ROOT_FRONT = 196;
    static final double FIN_ROOT_BACK = 240;
    static final double FIN_TIP_FRONT = 214;
    static final double FIN_TIP_BACK = 238;
    static final double FIN_SPAN = 15;

    private ZeppelinShape() {
    }

    static double radius(double z) {
        if (z <= 0 || z >= LENGTH) {
            return 0;
        }
        double t = z / LENGTH;
        if (t < NOSE) {
            double along = (NOSE - t) / NOSE;
            return RADIUS * Math.sqrt(1 - along * along);
        }
        if (t <= TAPER) {
            return RADIUS;
        }
        double s = (t - TAPER) / (1 - TAPER);
        return RADIUS * Math.pow(1 - s * s, TAPER_POWER);
    }

    static double slope(double z) {
        double h = 0.01;
        return (radius(z + h) - radius(z - h)) / (2 * h);
    }

    static double depth(double x, double y, double z, double axis) {
        double across = Math.hypot(x, y - axis);
        if (z <= 0 || z >= LENGTH) {
            double tip = z <= 0 ? -z : z - LENGTH;
            return Math.hypot(across, tip);
        }
        double s = slope(z);
        return (across - radius(z)) / Math.sqrt(1 + s * s);
    }

    static boolean inHull(double x, double y, double z, double axis) {
        return depth(x, y, z, axis) < 0;
    }

    static double[] outward(double x, double y, double z, double axis) {
        double dy = y - axis;
        double across = Math.hypot(x, dy);
        double s = slope(z);
        double nx = across < 1e-9 ? 0 : x / across;
        double ny = across < 1e-9 ? 1 : dy / across;
        double length = Math.sqrt(1 + s * s);
        return new double[]{nx / length, ny / length, -s / length};
    }

    static double ringAt(int ring) {
        return FIRST_RING + (LAST_RING - FIRST_RING) * ring / CELLS;
    }

    static double cellMiddle(int cell) {
        return (ringAt(cell) + ringAt(cell + 1)) / 2;
    }

    static double cellScale(int cell) {
        double z = cellMiddle(cell);
        return Math.min(radius(ringAt(cell)), Math.min(radius(z), radius(ringAt(cell + 1)))) / RADIUS;
    }

    record Cell(double middle, double centreY, double halfLength, double halfWidth, double halfHeight) {
        static Cell of(int cell, double axis, CellFill fill) {
            double k = cellScale(cell);
            double halfLength = (ringAt(cell + 1) - ringAt(cell)) / 2 - fill.gap();
            return new Cell(cellMiddle(cell), axis + fill.rise() * RADIUS * k, halfLength, fill.halfWidth() * k, fill.halfHeight() * k);
        }

        boolean contains(double x, double y, double z) {
            double ex = x / halfWidth;
            double ey = (y - centreY) / halfHeight;
            double ez = (z - middle) / halfLength;
            return ex * ex + ey * ey + ez * ez <= 1;
        }
    }

    static double belly(double z, double axis) {
        return axis - radius(z);
    }

    static double finReach(double z) {
        if (z < FIN_ROOT_FRONT || z > FIN_ROOT_BACK) {
            return 0;
        }
        double root = radius(z);
        if (z < FIN_TIP_FRONT) {
            return root + FIN_SPAN * (z - FIN_ROOT_FRONT) / (FIN_TIP_FRONT - FIN_ROOT_FRONT);
        }
        if (z <= FIN_TIP_BACK) {
            return root + FIN_SPAN;
        }
        return root + FIN_SPAN * (FIN_ROOT_BACK - z) / (FIN_ROOT_BACK - FIN_TIP_BACK);
    }
}
