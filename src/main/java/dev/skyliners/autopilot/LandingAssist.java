package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.util.Mth;

final class LandingAssist {
    private static final double HIGHEST = 60;
    private static final double APPROACH = 1.0;
    private static final double SLOWEST = 0.5;
    private static final double SINKING = 0.5;
    private static final double TICKS = 20;
    private final ClimbHold hold = new ClimbHold();
    private boolean on;
    private double lastClimb;

    record Steer(double pitch, double roll, double thrust) {
    }

    boolean wanted(double radio, int leverSignal, double speed, double climb) {
        boolean low = radio > Callouts.ON_GROUND && radio < HIGHEST;
        boolean landing = speed > SLOWEST * SkylinersConfig.AUTOPILOT_ROTATE_SPEED.get() && (on || climb < -SINKING);
        return SkylinersConfig.LANDING_ASSIST.get() && leverSignal == 0 && low && landing;
    }

    boolean on() {
        return on;
    }

    Steer steer(double wantedSink, double pitch, double pitchRate, double roll, double rollRate, double climb,
                double lowest, double highest, DoubleUnaryOperator thrustFor) {
        if (!on) {
            on = true;
            hold.trim = Mth.clamp(pitch, lowest, highest);
            hold.pitchHold = 0;
            hold.forgetSink();
            lastClimb = climb;
        }
        double climbError = -hold.easedSink(wantedSink, climb) - climb;
        double climbRate = (climb - lastClimb) * TICKS;
        lastClimb = climb;
        double targetPitch = hold.pitchFor(climbError, climbRate, pitch, lowest, highest, highest);
        double pitchPush = hold.pitchPush(targetPitch, pitch, pitchRate, false);
        double rollPush = ClimbHold.rollPush(-roll, rollRate);
        double approach = APPROACH * SkylinersConfig.AUTOPILOT_ROTATE_SPEED.get();
        return new Steer(pitchPush, rollPush, thrustFor.applyAsDouble(approach));
    }

    void letGo() {
        on = false;
    }
}
