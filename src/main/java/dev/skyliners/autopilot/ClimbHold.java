package dev.skyliners.autopilot;

import net.minecraft.util.Mth;

final class ClimbHold {
    private static final double CLIMB_GAIN = 0.8;
    private static final double CLIMB_DAMPING = 0.5;
    private static final double TRIM_RATE = 0.01;
    private static final double TRIM_CLIMB_LIMIT = 3;
    private static final double TRIM_WINDOW = 3;
    private static final double PITCH_HOLD_RATE = 0.01;
    private static final double PITCH_HOLD_LIMIT = 8;
    private static final double PITCH_GAIN = 0.75;
    private static final double PITCH_DAMPING = 0.4;
    private static final double ROLL_GAIN = 0.5;
    private static final double ROLL_DAMPING = 0.3;
    private static final double LANDING_SINK_EASE = 0.5;
    private static final double TICKS = 20;
    double trim;
    double pitchHold;
    private double sinkCommand = Double.NaN;

    double pitchFor(double climbError, double climbRate, double pitch, double lowest, double highest,
                    double highestTrim) {
        double target = Mth.clamp(trim + CLIMB_GAIN * climbError - CLIMB_DAMPING * climbRate, lowest, highest);
        boolean pinned = target <= lowest || target >= highest;
        if (!pinned && Math.abs(target - pitch) < TRIM_WINDOW) {
            double step = TRIM_RATE * Mth.clamp(climbError, -TRIM_CLIMB_LIMIT, TRIM_CLIMB_LIMIT);
            trim = Mth.clamp(trim + step, lowest, highestTrim);
        }
        return target;
    }

    double pitchPush(double targetPitch, double pitch, double pitchRate, boolean onGround) {
        double error = targetPitch - pitch;
        pitchHold = onGround ? 0 : Mth.clamp(pitchHold + PITCH_HOLD_RATE * error, -PITCH_HOLD_LIMIT, PITCH_HOLD_LIMIT);
        return pitchHold + PITCH_GAIN * error - PITCH_DAMPING * pitchRate;
    }

    static double pitchBack(double error, double pitchRate) {
        return PITCH_GAIN * error - PITCH_DAMPING * pitchRate;
    }

    static double steadied(double held, double climbRate) {
        return held - CLIMB_DAMPING * climbRate;
    }

    static double rollPush(double error, double rollRate) {
        return ROLL_GAIN * error - ROLL_DAMPING * rollRate;
    }

    double easedSink(double wanted, double climb) {
        double from = Double.isNaN(sinkCommand) ? Math.max(0, -climb) : sinkCommand;
        sinkCommand = Math.min(wanted, from + LANDING_SINK_EASE / TICKS);
        return sinkCommand;
    }

    void forgetSink() {
        sinkCommand = Double.NaN;
    }
}
