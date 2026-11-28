package dev.skyliners.airframe;

import java.util.EnumMap;
import java.util.Map;

public final class ZeppelinSilhouette {
    private static final double STEP = 0.5;
    private static final Map<ZeppelinSize, ZeppelinSilhouette> OF = new EnumMap<>(ZeppelinSize.class);

    private final ZeppelinSize size;
    private final double[] hull;
    private final double[] fin;

    private ZeppelinSilhouette(ZeppelinSize size) {
        this.size = size;
        int entries = (int) Math.ceil(size.length() / STEP) + 2;
        this.hull = new double[entries];
        this.fin = new double[entries];
        for (int entry = 0; entry < entries; entry++) {
            hull[entry] = size.radiusAt(entry * STEP);
            fin[entry] = ZeppelinShape.finReach(entry * STEP / size.scale()) * size.scale();
        }
    }

    public static synchronized ZeppelinSilhouette of(ZeppelinSize size) {
        return OF.computeIfAbsent(size, ZeppelinSilhouette::new);
    }

    public double length() {
        return size.length();
    }

    public double axis() {
        return size.axis();
    }

    public double reach() {
        return (ZeppelinShape.RADIUS + ZeppelinShape.FIN_SPAN) * size.scale();
    }

    public double hull(double aft) {
        return between(hull, aft);
    }

    public double fin(double aft) {
        return between(fin, aft);
    }

    private static double between(double[] table, double aft) {
        double at = aft / STEP;
        if (at < 0 || at >= table.length - 1) {
            return 0;
        }
        int entry = (int) at;
        double share = at - entry;
        return table[entry] * (1 - share) + table[entry + 1] * share;
    }
}
