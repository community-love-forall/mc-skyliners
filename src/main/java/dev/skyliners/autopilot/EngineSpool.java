package dev.skyliners.autopilot;

import dev.skyliners.autopilot.AutopilotBlockEntity.Channel;
import java.util.EnumMap;
import java.util.Map;

final class EngineSpool {
    private static final double AT_IDLE = 0.2;
    private static final double TICKS = 20;
    private final Map<Channel, Double> wound = new EnumMap<>(Channel.class);
    private boolean winding;

    int toward(Channel engine, int shown, int asked, int most, double seconds) {
        Double was = wound.get(engine);
        double from = was == null || Math.abs(was - shown) >= 1 ? shown : was;
        if (asked <= from || seconds <= 0 || most <= 0) {
            wound.put(engine, (double) asked);
            return asked;
        }
        double share = from / most;
        double step = most * (AT_IDLE + share) * Math.log((AT_IDLE + 1) / AT_IDLE) / (seconds * TICKS);
        double next = Math.min(asked, from + step);
        wound.put(engine, next);
        winding |= next < asked;
        return (int) Math.floor(next);
    }

    boolean takeWinding() {
        boolean was = winding;
        winding = false;
        return was;
    }
}
