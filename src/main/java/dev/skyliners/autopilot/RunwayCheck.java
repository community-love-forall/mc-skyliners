package dev.skyliners.autopilot;

final class RunwayCheck {
    static final int REJECTED = -1;
    static final int UNKNOWN = -2;
    static final double TOUCHDOWN_SCATTER = 80;
    static final double ROLLOUT_DECELERATION = 2;
    static final int CENTRE_LINE_TOLERANCE = 8;
    static final int LEVEL_TOLERANCE = 2;
    static final int MAX_STEP = 1;
    static final int GROUND_MARGIN = 1;
    static final int FLIGHT_MARGIN = 3;
    private static final int ACROSS_STEP = 3;
    private static final int ALONG_STEP = 2;
    private static final double CHECKED_HEIGHT = 30;

    static final int COARSE = 4;

    private final GroundSurvey ground;
    private final AirlinerShape shape;
    private final double speed;
    private final int stride;
    private int cap = Integer.MAX_VALUE;
    private int samples;

    RunwayCheck(GroundSurvey ground, AirlinerShape shape, double speed, int stride) {
        this.ground = ground;
        this.shape = shape;
        this.speed = speed;
        this.stride = stride;
    }

    static double rollout(double speed) {
        return speed * speed / (2 * ROLLOUT_DECELERATION);
    }

    int samples() {
        return samples;
    }

    int check(Runway runway, int cap) {
        this.cap = cap;
        int wheels = wheels(runway);
        if (wheels != 0) {
            return wheels;
        }
        int underneath = underneath(runway);
        if (underneath < 0 || underneath > cap) {
            return underneath;
        }
        int before = beforeTouchdown(runway, underneath);
        return before < 0 ? before : underneath + before;
    }

    private double wheelsFrom() {
        return -TOUCHDOWN_SCATTER + shape.gearRear();
    }

    private double wheelsTo(Runway runway) {
        return TOUCHDOWN_SCATTER + runway.rollout() + shape.gearFront();
    }

    private boolean underWheels(int across, double along, Runway runway) {
        return inCorridor(across) && along >= wheelsFrom() && along <= wheelsTo(runway);
    }

    private boolean inCorridor(int across) {
        return across >= shape.gearLeft() - CENTRE_LINE_TOLERANCE && across <= shape.gearRight() + CENTRE_LINE_TOLERANCE;
    }

    private int wheels(Runway runway) {
        for (int across = shape.gearLeft() - CENTRE_LINE_TOLERANCE; across <= shape.gearRight() + CENTRE_LINE_TOLERANCE; across += stride) {
            int verdict = wheelTrack(runway, across);
            if (verdict != 0) {
                return verdict;
            }
        }
        return 0;
    }

    private int wheelTrack(Runway runway, int across) {
        int previous = Integer.MIN_VALUE;
        for (double along = wheelsFrom(); along <= wheelsTo(runway); along += stride) {
            samples++;
            int x = runway.columnX(along, across);
            int z = runway.columnZ(along, across);
            GroundSurvey.Patch patch = ground.at(x, z);
            if (patch == null) {
                return UNKNOWN;
            }
            if (!rollable(patch, x, z, runway.elevation(), previous)) {
                return REJECTED;
            }
            previous = stride == 1 ? patch.top(x, z) : Integer.MIN_VALUE;
        }
        return 0;
    }

    private static boolean rollable(GroundSurvey.Patch patch, int x, int z, int elevation, int previous) {
        int top = patch.top(x, z);
        boolean level = Math.abs(top - elevation) <= LEVEL_TOLERANCE && (previous == Integer.MIN_VALUE || Math.abs(top - previous) <= MAX_STEP);
        return level && top == patch.ground(x, z) && !patch.wet(x, z);
    }

    private int underneath(Runway runway) {
        int obstacles = 0;
        for (int across = -shape.halfSpan(); across <= shape.halfSpan() && obstacles <= cap; across += ACROSS_STEP * stride) {
            int found = underneathLine(runway, across);
            if (found < 0) {
                return found;
            }
            obstacles += found;
        }
        return obstacles;
    }

    private int underneathLine(Runway runway, int across) {
        int clearance = shape.body(across);
        if (clearance == AirlinerShape.NOTHING) {
            return 0;
        }
        int limit = runway.elevation() + clearance - GROUND_MARGIN;
        boolean fuselage = inCorridor(across);
        int obstacles = 0;
        double to = TOUCHDOWN_SCATTER + runway.rollout() + shape.ahead();
        for (double along = -TOUCHDOWN_SCATTER - shape.behind(); along <= to; along += ALONG_STEP * stride) {
            if (underWheels(across, along, runway)) {
                continue;
            }
            samples++;
            int top = top(runway, along, across);
            if (top == Integer.MIN_VALUE) {
                return UNKNOWN;
            }
            if (top <= limit) {
                continue;
            }
            if (fuselage) {
                return REJECTED;
            }
            obstacles++;
        }
        return obstacles;
    }

    private int beforeTouchdown(Runway runway, int already) {
        int obstacles = 0;
        for (double along = wheelsFrom() - ALONG_STEP; already + obstacles <= cap; along -= ALONG_STEP * stride) {
            double gear = PinLanding.wheelHeight(-TOUCHDOWN_SCATTER - (along - shape.gearRear()), speed);
            double tailBefore = -TOUCHDOWN_SCATTER - (along + shape.behind());
            double tail = tailBefore > 0 ? PinLanding.wheelHeight(tailBefore, speed) : Double.NaN;
            if (tail > CHECKED_HEIGHT) {
                break;
            }
            int found = beforeRow(runway, along, gear, tail);
            if (found < 0) {
                return found;
            }
            obstacles += found;
        }
        return obstacles;
    }

    private int beforeRow(Runway runway, double along, double gear, double tail) {
        int obstacles = 0;
        double lowest = Double.isNaN(tail) ? gear : Math.min(gear, tail);
        for (int across = -shape.halfSpan(); across <= shape.halfSpan(); across += ACROSS_STEP * stride) {
            double limit = passingOver(runway, across, gear, tail);
            if (Double.isNaN(limit)) {
                continue;
            }
            samples++;
            int top = top(runway, along, across);
            if (top == Integer.MIN_VALUE && lowest <= AutopilotBlockEntity.FLARE_HEIGHT) {
                return UNKNOWN;
            }
            if (top <= limit) {
                continue;
            }
            if (inCorridor(across)) {
                return REJECTED;
            }
            obstacles++;
        }
        return obstacles;
    }

    private double passingOver(Runway runway, int across, double gear, double tail) {
        double limit = inCorridor(across) ? runway.elevation() + gear + LEVEL_TOLERANCE : Double.NaN;
        int clearance = shape.body(across);
        if (Double.isNaN(tail) || clearance == AirlinerShape.NOTHING) {
            return limit;
        }
        double body = Math.max(runway.elevation(), runway.elevation() + tail + clearance - FLIGHT_MARGIN);
        return Double.isNaN(limit) ? body : Math.min(limit, body);
    }

    private int top(Runway runway, double along, double across) {
        int x = runway.columnX(along, across);
        int z = runway.columnZ(along, across);
        GroundSurvey.Patch patch = ground.at(x, z);
        return patch == null ? Integer.MIN_VALUE : patch.top(x, z);
    }
}
