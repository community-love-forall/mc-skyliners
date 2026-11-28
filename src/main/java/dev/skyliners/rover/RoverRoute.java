package dev.skyliners.rover;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class RoverRoute {
    public static final double ROVER_HALF = 1.5;
    public static final double CRADLE_IN = 3;
    public static final double PLATFORM = 4;
    public static final double DECK = 0.25;
    private static final double FOLDED = 90;
    public static final double ON_PLATFORM = 2;
    public static final double LIFT = 0.6;
    public static final double OVERHANG = 5.5;
    public static final double BOOM_BOTTOM = 3.55;
    public static final double BOOM_TOP = 3.85;
    public static final double BOOM_OUT = 6;
    public static final double BOOM_IN = -DECK;
    public static final double BOOM_ROOT = -0.9;
    private static final double BOOM_WAITS = 0.4;
    public static final double PULLEY = 3.2;
    public static final double SLINGS = 1.9;

    public enum Leg {
        WAIT_DOOR(0), ROLL_OUT(60), HOOK_ON(12), LIFT(15), TROLLEY_OUT(45), LOWER(0), UNHOOK(15),
        FETCH(0), HOIST(0), TROLLEY_IN(45), SET_DOWN(15), LET_GO(12), ROLL_IN(60);

        public final int ticks;

        Leg(int ticks) {
            this.ticks = ticks;
        }

        public Leg next() {
            return this == UNHOOK || this == ROLL_IN ? null : values()[ordinal() + 1];
        }

        public boolean hooked() {
            return this != WAIT_DOOR && this != ROLL_OUT && this != ROLL_IN;
        }

        public boolean trolleyAtTip() {
            return this == LOWER || this == UNHOOK || this == FETCH || this == HOIST;
        }

        public static Leg named(String name, Leg fallback) {
            for (Leg leg : values()) {
                if (leg.name().equals(name)) {
                    return leg;
                }
            }
            return fallback;
        }
    }

    private RoverRoute() {
    }

    public static Vec3 hinge(BlockPos door) {
        return Vec3.atBottomCenterOf(door);
    }

    public static Vec3 at(BlockPos door, Direction out, double along, double up) {
        return hinge(door).add(out.getStepX() * along, up, out.getStepZ() * along);
    }

    public static Vec3 cradle(BlockPos door, Direction out) {
        return at(door, out, -CRADLE_IN, 0);
    }

    public static double boomTip(double open) {
        return Mth.lerp(Mth.clamp((open - BOOM_WAITS) / (1 - BOOM_WAITS), 0, 1), BOOM_IN, BOOM_OUT);
    }

    public static double doorAngle(double open) {
        return FOLDED * ease(open);
    }

    public static double ease(double share) {
        double t = Mth.clamp(share, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static double[] onBoard(Leg leg, double share) {
        double t = ease(share);
        double lifted = DECK + LIFT;
        return switch (leg) {
            case ROLL_OUT -> new double[]{Mth.lerp(t, -CRADLE_IN, ON_PLATFORM), sill(Mth.lerp(t, -CRADLE_IN, ON_PLATFORM))};
            case HOOK_ON, LET_GO -> new double[]{ON_PLATFORM, DECK};
            case LIFT -> new double[]{ON_PLATFORM, Mth.lerp(t, DECK, lifted)};
            case SET_DOWN -> new double[]{ON_PLATFORM, Mth.lerp(t, lifted, DECK)};
            case TROLLEY_OUT -> new double[]{Mth.lerp(t, ON_PLATFORM, OVERHANG), lifted};
            case TROLLEY_IN -> new double[]{Mth.lerp(t, OVERHANG, ON_PLATFORM), lifted};
            case ROLL_IN -> new double[]{Mth.lerp(t, ON_PLATFORM, -CRADLE_IN), sill(Mth.lerp(t, ON_PLATFORM, -CRADLE_IN))};
            default -> null;
        };
    }

    private static double sill(double along) {
        return DECK * ease((along + ROVER_HALF) / (2 * ROVER_HALF));
    }
}
