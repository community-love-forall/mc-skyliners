package dev.skyliners.client;

final class GroundContact {
    private static final double STILL_SPEED = 0.5;
    private static final double STILL_CLIMB = 0.3;
    private static final int STILL_TICKS = 20;
    private static final double ON_GROUND = 1.0;

    private double restHeight = Double.NaN;
    private int stillFor;

    boolean onGround(SableClient.Ride ride) {
        double speed = Math.hypot(ride.velocity().x, ride.velocity().z);
        if (speed < STILL_SPEED && Math.abs(ride.velocity().y) < STILL_CLIMB) {
            stillFor++;
            if (stillFor >= STILL_TICKS) {
                restHeight = ride.heightAboveGround();
            }
        } else {
            stillFor = 0;
        }
        return !Double.isNaN(restHeight) && ride.heightAboveGround() < restHeight + ON_GROUND;
    }

    double wheelHeight(SableClient.Ride ride) {
        return Double.isNaN(restHeight) ? ride.heightAboveGround() : Math.max(0, ride.heightAboveGround() - restHeight);
    }

    void forget() {
        restHeight = Double.NaN;
        stillFor = 0;
    }
}
