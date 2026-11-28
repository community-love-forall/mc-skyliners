package dev.skyliners.airport;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

public record Wind(float from, float knots) {
    private static final double DRIFT_TICKS = 6000;
    private static final double SWING = 360;
    private static final float CLEAR_KNOTS = 8;
    private static final float RAIN_KNOTS = 9;
    private static final float THUNDER_KNOTS = 12;
    private static final float FULL_KNOTS = 25;
    private static final long DIRECTION = 0x5EED_D1EL;
    private static final long STRENGTH = 0x5EED_5BEL;

    public static Wind at(Level level, float partialTick) {
        double drift = level.getDayTime() / DRIFT_TICKS;
        float from = (float) (drawn(drift, DIRECTION) * SWING % 360);
        float knots = (float) drawn(drift, STRENGTH) * CLEAR_KNOTS + RAIN_KNOTS * level.getRainLevel(partialTick)
            + THUNDER_KNOTS * level.getThunderLevel(partialTick);
        return new Wind(from, knots);
    }

    public float toward() {
        return (from + 180) % 360;
    }

    public float fill() {
        return Mth.clamp(knots / FULL_KNOTS, 0, 1);
    }

    private static double drawn(double drift, long salt) {
        long quarter = (long) Math.floor(drift);
        double along = drift - quarter;
        double eased = along * along * (3 - 2 * along);
        return Mth.lerp(eased, draw(quarter, salt), draw(quarter + 1, salt));
    }

    private static double draw(long quarter, long salt) {
        long mixed = (quarter ^ salt) * 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        mixed ^= mixed >>> 31;
        return (mixed >>> 11) * 0x1.0p-53;
    }
}
