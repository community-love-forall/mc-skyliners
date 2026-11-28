package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.Thrusters;
import dev.skyliners.block.Relays;
import dev.skyliners.block.Turning;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

public final class FreighterPilot {
    private static final int FULL = 15;
    public static final double LIFT_SETTING = 0.35;
    public static final double MAIN_SETTING = 0.25;
    public static final double RETRO_SETTING = 0.35;
    public static final double JET_SETTING = 0.75;
    private static final int JET_MOST_SIGNAL = 4;
    private static final int NOSE_PAIR = 0;
    private static final int TAIL_PAIR = 1;
    private static final int SPOOL_TICKS = 60;
    private static final double SPOOL_SHARE = 0.9;
    private static final double CLEAR = 12;
    private static final double LIFT_OFF_CLIMB = 3;
    private static final double MOST_CLIMB = 5;
    private static final double MOST_SINK = 3;
    private static final double HOLD_GAIN = 0.5;
    private static final double CLIMB_EASE = 1;
    private static final double CLIMB_BOOST_SPEED = 30;
    private static final double CLIMB_BOOST_EASE = 4;
    private static final double CLIMB_GAIN = 1.2;
    private static final double SLAM_SINK = 60;
    private static final double SLAM_BRAKE = 9;
    private static final double SLAM_LEAST_BRAKE = 1;
    private static final double SLAM_SPARE_SHARE = 0.6;
    private static final double SLAM_TOUCHDOWN = 2;
    private static final double SLAM_CUSHION = 1.5;
    private static final double SLAM_EASE = 12;
    private static final double SLAM_LEAST_LIFT = 0.25;
    private static final double SLAM_CLIMB_GAIN = 3;
    private static final double LEAST_LIFT = 0.6;
    private static final double LEAST_UPRIGHT = 0.5;
    private static final int IDLE_SIGNAL = 1;
    private static final double TRIM_RATE = 0.05;
    private static final double LEARNING_ERROR = 2;
    private static final double MOST_TRIM = 2;
    private static final double LEVEL_GAIN = 0.03;
    private static final double LEVEL_DAMPING = 0.015;
    private static final double MOST_SPLIT = 0.6;
    private static final double LEVEL_TRIM_RATE = 0.005;
    private static final double MOST_LEVEL_TRIM = 0.2;
    private static final double SPEED_GAIN = 0.6;
    private static final double MOST_ACCELERATION = 1.5;
    private static final double DRAG_RATE = 0.05;
    private static final double MOST_DRAG = 0.05;
    private static final double FIRST_DRAG = 0.01;
    private static final double LEAST_DRAG = 0.005;
    private static final double DRAG_LEARNING_SPEED = 2;
    private static final double DRAG_LEARNING_ERROR = 1;
    private static final double YAW_GAIN = 0.8;
    private static final double MOST_YAW_RATE = 12;
    private static final double YAW_RATE_GAIN = 0.05;
    private static final double YAW_TRIM_RATE = 0.02;
    private static final double MOST_YAW_TRIM = 0.3;
    private static final double YAW_LEARNING = 2;
    private static final double POSITION_GAIN = 0.4;
    private static final double MOST_SETTLING = 4;
    private static final double SLIDE = 30;
    private static final double AT_HEIGHT = 2;
    private static final double OVER = 3;
    private static final double STILL = 0.5;
    private static final int OVER_TICKS = 40;
    private static final double BRAKING = 1.0;
    private static final double STOPPED_DRIFT = 1;
    private static final int STOPPED_TICKS = 100;
    private static final int NUDGE_AFTER = 40;
    private static final double NUDGE_NEARER_THAN = 1.5;
    private static final double NUDGE_RATE = 2;
    private static final double NUDGE_MOST = 12;
    private static final double PAD_HOVER = 10;
    private static final double LANDING_SINK = 1;
    private static final double TOUCHING = 0.6;
    private static final int RUN_DOWN_TICKS = 20;
    private static final int SETTLED_TICKS = 20;
    private static final double BOOST_SLOWER = 0.5;
    private static final double SIGNAL_HOLD = 0.75;
    private static final double SMOOTHING = 0.3;
    private static final double NO_WAY = 1e-9;
    private static final Vec3 STRAIGHT_UP = new Vec3(0, 1, 0);
    private static final double RIGHTING_FROM = 45;
    private static final double RIGHTED = 10;
    private static final double RIGHTED_SWING = 15;
    private static final double RIGHTING_SWING = 90;
    private static final double RIGHTING_BRAKE = 15;
    private static final double RIGHTING_FULL_SPLIT = 20;
    private static final double SPIN_RATE = 90;
    private static final double SPIN_HANDOVER = 200;

    public static final int[][] CLUSTER_SIDES = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    public record Jets(@Nullable BlockPos noseRight, @Nullable BlockPos noseLeft, @Nullable BlockPos tailRight,
                       @Nullable BlockPos tailLeft) {
        static final Jets NONE = new Jets(null, null, null, null);

        List<BlockPos> all() {
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos jet : new BlockPos[]{noseRight, noseLeft, tailRight, tailLeft}) {
                if (jet != null) {
                    all.add(jet);
                }
            }
            return all;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            put(tag, "NoseRight", noseRight);
            put(tag, "NoseLeft", noseLeft);
            put(tag, "TailRight", tailRight);
            put(tag, "TailLeft", tailLeft);
            return tag;
        }

        Jets turned(Rotation turn) {
            return new Jets(Turning.turn(noseRight, turn), Turning.turn(noseLeft, turn), Turning.turn(tailRight, turn),
                Turning.turn(tailLeft, turn));
        }

        static Jets load(CompoundTag tag, Rotation turn) {
            return new Jets(get(tag, "NoseRight", turn), get(tag, "NoseLeft", turn), get(tag, "TailRight", turn),
                get(tag, "TailLeft", turn));
        }

        private static void put(CompoundTag tag, String key, @Nullable BlockPos jet) {
            if (jet != null) {
                tag.putLong(key, jet.asLong());
            }
        }

        @Nullable
        private static BlockPos get(CompoundTag tag, String key, Rotation turn) {
            return tag.contains(key) ? Turning.turn(BlockPos.of(tag.getLong(key)), turn) : null;
        }
    }

    public record Wiring(List<List<BlockPos>> clusters, List<BlockPos> mains, List<BlockPos> retros, Jets jets,
                         List<BlockPos> feet, List<BlockPos> grille, double middleRight, double middleAhead, double clustersOut) {
        static final Wiring NONE = new Wiring(List.of(), List.of(), List.of(), Jets.NONE, List.of(), List.of(), 0, 0, 0);
    }

    record Orders(AutopilotBlockEntity.Phase phase, double altitude, double speed, double heading,
                  AutopilotBlockEntity.Lateral lateral, double pinX, double pinZ, double radius, boolean landAtPin,
                  boolean legsDown, Boost boost, boolean climbBoost, boolean slam, double legsDueIn) {
    }

    enum Boost {
        NONE, FIRING, SETTLING
    }

    public record Report(double lift, double trim, double pitchTrim, double rollTrim, double drag, double tiltFront,
                         double tiltRight, List<Integer> clusters, int mains, int retros, List<Integer> jets, double climb,
                         double ahead, double across, double climbWanted, double aheadWanted, double acrossWanted,
                         double headingWanted, @Nullable PadSearch.Pad pad, Vec3 middle, double upset, boolean righting) {
    }

    private record Tilt(double front, double right) {
        static final Tilt LEVEL = new Tilt(0, 0);

        static Tilt of(SableFlight.State state) {
            Vec3 up = state.up();
            double front = Math.toDegrees(Math.asin(Mth.clamp(up.dot(flat(state.nose())), -1, 1)));
            double right = Math.toDegrees(Math.asin(Mth.clamp(up.dot(flat(state.right())), -1, 1)));
            return new Tilt(front, right);
        }
    }

    private record Motion(Tilt tilt, double frontRate, double rightRate, double yawRate) {
        static final Motion STILL = new Motion(Tilt.LEVEL, 0, 0, 0);
    }

    private record Balance(double ahead, double right) {
        static final Balance EVEN = new Balance(0, 0);
    }

    private record Upset(Vec3 turn, Vec3 swing) {
        double degrees() {
            return Math.toDegrees(turn.length());
        }

        double swingDegrees() {
            return Math.toDegrees(swing.length());
        }
    }

    private static final class Learnt {
        double lift = 1;
        double pitch;
        double roll;
        double drag = FIRST_DRAG;
        double yaw;

        void save(CompoundTag tag) {
            tag.putDouble("Trim", lift);
            tag.putDouble("PitchTrim", pitch);
            tag.putDouble("RollTrim", roll);
            tag.putDouble("Drag", drag);
            tag.putDouble("YawTrim", yaw);
        }

        void load(CompoundTag tag) {
            lift = tag.contains("Trim") ? Mth.clamp(tag.getDouble("Trim"), 1 / MOST_TRIM, MOST_TRIM) : 1;
            pitch = Mth.clamp(tag.getDouble("PitchTrim"), -MOST_LEVEL_TRIM, MOST_LEVEL_TRIM);
            roll = Mth.clamp(tag.getDouble("RollTrim"), -MOST_LEVEL_TRIM, MOST_LEVEL_TRIM);
            drag = tag.contains("Drag") ? Mth.clamp(tag.getDouble("Drag"), LEAST_DRAG, MOST_DRAG) : FIRST_DRAG;
            yaw = Mth.clamp(tag.getDouble("YawTrim"), -MOST_YAW_TRIM, MOST_YAW_TRIM);
        }
    }

    private Wiring wiring = Wiring.NONE;
    private final PadSearch pads = new PadSearch();
    private int liftThrusters;
    private final Learnt learnt = new Learnt();
    private boolean primed;
    @Nullable
    private Vec3 spot;
    private double spotHeading;
    private int spooled;
    private int overFor;
    private int touchingFor;
    private int settled;
    private int stoppedFor;
    @Nullable
    private Vec3 stoppedAt;
    private Tilt lastTilt = Tilt.LEVEL;
    private double lastHeading;
    private Vec3 lastUp = STRAIGHT_UP;
    private boolean righting;
    private double lastUpset;
    private boolean spinning;
    private double spun;
    private Motion smoothed = Motion.STILL;
    @Nullable
    private Vec3 smoothedGoing;
    private final int[] jetsHeld = new int[2];
    private double easedClimb;
    private double climbLead;
    private boolean climbBoosting;
    private final double[] clusterShares = new double[CLUSTER_SIDES.length];
    private final int[] clusterTotals = new int[4];
    private int mainsTotal;
    private int retrosTotal;
    private final int[] jetSignals = new int[4];
    @Nullable
    private PadSearch.Pad lastPad;
    private Vec3 lastMiddle = Vec3.ZERO;
    private double lastShare;
    private double lastClimb;
    private double lastGoingAhead;
    private double lastGoingAcross;
    private double lastAhead;
    private double lastAcross;
    private double lastHeadingWanted;

    void configure(Wiring wiring) {
        this.wiring = wiring;
        liftThrusters = wiring.clusters().stream().mapToInt(List::size).sum();
    }

    boolean wired() {
        return liftThrusters > 0;
    }

    Wiring wiring() {
        return wiring;
    }

    double mainsShare() {
        return wiring.mains().isEmpty() ? 0 : (double) mainsTotal / (FULL * wiring.mains().size());
    }

    List<BlockPos> links() {
        List<BlockPos> links = new ArrayList<>();
        wiring.clusters().forEach(links::addAll);
        links.addAll(wiring.mains());
        links.addAll(wiring.retros());
        links.addAll(wiring.jets().all());
        return links;
    }

    void turn(Rotation turn) {
        configure(new Wiring(wiring.clusters().stream().map(cluster -> Turning.turn(cluster, turn)).toList(),
            Turning.turn(wiring.mains(), turn), Turning.turn(wiring.retros(), turn), wiring.jets().turned(turn),
            Turning.turn(wiring.feet(), turn), Turning.turn(wiring.grille(), turn), wiring.middleRight(), wiring.middleAhead(),
            wiring.clustersOut()));
    }

    double feetOverGround(Level level, BlockPos origin) {
        return Legs.lowest(level, origin, wiring.feet());
    }

    void begin(SableFlight.State state) {
        primed = true;
        spot = middle(state);
        spotHeading = state.heading();
        startCounting();
        lastTilt = Tilt.of(state);
        lastHeading = state.heading();
        lastUp = state.up();
        righting = false;
        spinning = false;
        pads.reset();
        lastPad = null;
        smoothed = Motion.STILL;
        smoothedGoing = null;
        easedClimb = state.velocity().y;
    }

    private void startCounting() {
        spooled = 0;
        overFor = 0;
        stoppedFor = 0;
        touchingFor = 0;
        settled = 0;
    }

    void landHere(SableFlight.State state) {
        spot = middle(state);
        spotHeading = state.heading();
        touchingFor = 0;
        settled = 0;
    }

    void balked(Vec3 middle) {
        pads.refuse(Mth.floor(middle.x), Mth.floor(middle.z));
        overFor = 0;
        stoppedFor = 0;
        touchingFor = 0;
        settled = 0;
    }

    AutopilotBlockEntity.Phase fly(ServerLevel level, BlockPos origin, Orders orders, SableFlight.State state, double radio,
                                   double mass, @Nullable Vec3 centreOfMass) {
        if (!primed) {
            begin(state);
        }
        AutopilotBlockEntity.Phase phase = orders.phase();
        Motion motion = motion(state);
        Upset upset = upset(state);
        Vec3 middle = middle(state);
        lastMiddle = middle;
        Vec3 going = smoothedGoing(going(state, middle, motion));
        lastClimb = going.y;
        Balance balance = balance(state, middle, centreOfMass);
        if (orders.climbBoost() && !climbBoosting) {
            spot = middle;
            spotHeading = state.heading();
        }
        climbBoosting = orders.climbBoost();
        if (phase == AutopilotBlockEntity.Phase.TAKEOFF && spooled < SPOOL_TICKS) {
            spooled++;
            lift(level, origin, SPOOL_SHARE * hoverShare(state, mass) * spooled / SPOOL_TICKS, balance.ahead(), balance.right());
            return phase;
        }
        touchingFor = phase == AutopilotBlockEntity.Phase.LAND && radio < TOUCHING ? touchingFor + 1 : 0;
        if (touchingFor > 0) {
            runDown(level, origin, state, going, mass, balance);
        } else if (spinning) {
            roll(level, origin, state, going, mass, upset);
        } else if (righting(upset)) {
            right(level, origin, state, going, mass, upset);
        } else {
            lookForPad(level, phase, orders, state, middle);
            Course course = course(phase, orders, state, middle);
            double wanted = climbWanted(phase, orders, state, radio, slamBrake(state, mass));
            double climb = easedClimb(wanted, orders.climbBoost(), orders.slam());
            boolean learning = phase == AutopilotBlockEntity.Phase.CRUISE && orders.boost() == Boost.NONE && !orders.climbBoost();
            boolean boosting = orders.boost() == Boost.FIRING && course.ahead() >= orders.speed() - BOOST_SLOWER;
            level(motion.tilt());
            lift(level, origin, liftShare(state, going, mass, climb, learning, orders.slam()),
                split(motion.tilt().front(), motion.frontRate(), balance.ahead() + learnt.pitch),
                split(motion.tilt().right(), motion.rightRate(), balance.right() + learnt.roll));
            move(level, origin, state, going, mass, learning, course.ahead(), course.across(),
                turn(course.heading(), state.heading(), motion.yawRate(), learning), boosting);
        }
        settled = touchingFor > RUN_DOWN_TICKS && Math.abs(going.y) < STILL ? settled + 1 : 0;
        if (settled >= SETTLED_TICKS) {
            return AutopilotBlockEntity.Phase.OFF;
        }
        return next(phase, orders, state, going, middle, radio);
    }

    private Motion motion(SableFlight.State state) {
        Tilt tilt = Tilt.of(state);
        double frontRate = (tilt.front() - lastTilt.front()) * SharedConstants.TICKS_PER_SECOND;
        double rightRate = (tilt.right() - lastTilt.right()) * SharedConstants.TICKS_PER_SECOND;
        double yawRate = Mth.wrapDegrees(state.heading() - lastHeading) * SharedConstants.TICKS_PER_SECOND;
        lastTilt = tilt;
        lastHeading = state.heading();
        smoothed = new Motion(tilt, Mth.lerp(SMOOTHING, smoothed.frontRate(), frontRate), Mth.lerp(SMOOTHING, smoothed.rightRate(), rightRate),
            Mth.lerp(SMOOTHING, smoothed.yawRate(), yawRate));
        return smoothed;
    }

    private Upset upset(SableFlight.State state) {
        Vec3 up = state.up();
        Vec3 axis = up.cross(STRAIGHT_UP);
        double angle = Math.acos(Mth.clamp(up.y, -1, 1));
        Vec3 way = axis.lengthSqr() < NO_WAY ? state.nose() : axis.normalize();
        Vec3 swing = lastUp.cross(up).scale(SharedConstants.TICKS_PER_SECOND);
        lastUp = up;
        Upset upset = new Upset(way.scale(angle), swing);
        lastUpset = upset.degrees();
        return upset;
    }

    private boolean righting(Upset upset) {
        boolean righted = upset.degrees() < RIGHTED && upset.swingDegrees() < RIGHTED_SWING;
        righting = righting ? !righted : upset.degrees() > RIGHTING_FROM;
        return righting;
    }

    private void right(ServerLevel level, BlockPos origin, SableFlight.State state, Vec3 going, double mass, Upset upset) {
        double off = upset.turn().length();
        Vec3 toward = off > 0 ? upset.turn().scale(1 / off) : Vec3.ZERO;
        double swing = Math.min(Math.toRadians(RIGHTING_SWING), Math.sqrt(2 * Math.toRadians(RIGHTING_BRAKE) * off));
        turnBy(level, origin, state, going, mass, toward.scale(swing).subtract(upset.swing()));
    }

    void spin() {
        spinning = true;
        spun = 0;
    }

    boolean rolling() {
        return spinning || righting;
    }

    private void roll(ServerLevel level, BlockPos origin, SableFlight.State state, Vec3 going, double mass, Upset upset) {
        Vec3 nose = state.nose();
        spun += Math.max(0, upset.swing().dot(nose)) / SharedConstants.TICKS_PER_SECOND;
        if (spun >= Math.toRadians(SPIN_HANDOVER)) {
            spinning = false;
            righting = true;
        }
        turnBy(level, origin, state, going, mass, nose.scale(Math.toRadians(SPIN_RATE)).subtract(upset.swing()));
    }

    private void turnBy(ServerLevel level, BlockPos origin, SableFlight.State state, Vec3 going, double mass, Vec3 wanted) {
        double full = Math.toRadians(RIGHTING_FULL_SPLIT);
        double ahead = Mth.clamp(wanted.dot(state.right()) / full, -1, 1);
        double right = Mth.clamp(-wanted.dot(state.nose()) / full, -1, 1);
        if (state.up().y < LEAST_UPRIGHT) {
            turnOnly(level, origin, ahead, right);
        } else {
            lift(level, origin, Mth.clamp(liftShare(state, going, mass, easedClimb, false, false), 0, 1), ahead, right);
        }
        quiet(level, origin);
    }

    private void turnOnly(ServerLevel level, BlockPos origin, double ahead, double right) {
        double total = 0;
        for (int i = 0; i < CLUSTER_SIDES.length; i++) {
            clusterShares[i] = Mth.clamp(CLUSTER_SIDES[i][0] * ahead + CLUSTER_SIDES[i][1] * right, 0, 1);
            total += clusterShares[i];
        }
        lastShare = total / CLUSTER_SIDES.length;
        fire(level, origin);
    }

    private void quiet(ServerLevel level, BlockPos origin) {
        mainsTotal = 0;
        retrosTotal = 0;
        Relays.spread(level, origin, wiring.mains(), 0, false);
        Relays.spread(level, origin, wiring.retros(), 0, false);
        Jets jets = wiring.jets();
        pair(level, origin, jets.noseRight(), jets.noseLeft(), 0, NOSE_PAIR);
        pair(level, origin, jets.tailRight(), jets.tailLeft(), 0, TAIL_PAIR);
    }

    private Vec3 smoothedGoing(Vec3 going) {
        smoothedGoing = smoothedGoing == null ? going : smoothedGoing.lerp(going, SMOOTHING);
        return smoothedGoing;
    }

    private static Vec3 going(SableFlight.State state, Vec3 middle, Motion motion) {
        Vec3 out = state.position().subtract(middle);
        double turning = -Math.toRadians(motion.yawRate());
        double ahead = out.dot(flat(state.nose()));
        double right = out.dot(flat(state.right()));
        double dipping = ahead * Math.toRadians(motion.frontRate()) + right * Math.toRadians(motion.rightRate());
        return state.velocity().subtract(turning * out.z, -dipping, -turning * out.x);
    }

    private void runDown(ServerLevel level, BlockPos origin, SableFlight.State state, Vec3 going, double mass, Balance balance) {
        double runDown = Math.max(0, 1 - (double) touchingFor / RUN_DOWN_TICKS);
        lift(level, origin, runDown * hoverShare(state, mass), balance.ahead(), balance.right());
        move(level, origin, state, going, mass, false, 0, 0, 0, false);
    }

    private record Course(double ahead, double across, double heading) {
    }

    private Course course(AutopilotBlockEntity.Phase phase, Orders orders, SableFlight.State state, Vec3 middle) {
        boolean holding = phase == AutopilotBlockEntity.Phase.TAKEOFF || phase == AutopilotBlockEntity.Phase.DESCENT
            || phase == AutopilotBlockEntity.Phase.LAND || orders.climbBoost();
        if (holding && spot != null) {
            return toward(state, middle, spot, spotHeading, MOST_SETTLING, 0);
        }
        return switch (orders.lateral()) {
            case HEADING -> new Course(orders.speed(), 0, orders.heading());
            case ORBIT_LEFT, ORBIT_RIGHT -> new Course(orders.speed(), 0,
                Steering.round(orders.lateral() == AutopilotBlockEntity.Lateral.ORBIT_RIGHT, orders.pinX(), orders.pinZ(), orders.radius(), middle));
            case DESTINATION -> toPin(orders, state, middle);
        };
    }

    private Course toPin(Orders orders, SableFlight.State state, Vec3 middle) {
        Vec3 pin = target(orders, middle.y);
        double distance = Math.hypot(pin.x - middle.x, pin.z - middle.z);
        boolean fixed = orders.landAtPin() && (pads.verified() || pads.headingFixed());
        if (distance < SLIDE || fixed) {
            double holding = fixed ? pads.heading() : state.heading();
            double fastest = Math.min(orders.speed(), Math.sqrt(2 * BRAKING * distance));
            return toward(state, middle, pin, holding, fastest, nudge(distance));
        }
        double bearing = Steering.bearingTo(middle, pin.x, pin.z);
        double pointing = Math.max(0, Math.cos(Math.toRadians(Mth.wrapDegrees(bearing - state.heading()))));
        double speed = Math.min(orders.speed(), Math.sqrt(2 * BRAKING * (distance - SLIDE)) + MOST_SETTLING);
        return new Course(speed * pointing, 0, bearing);
    }

    private double nudge(double distance) {
        if (distance < NUDGE_NEARER_THAN || stoppedFor <= NUDGE_AFTER) {
            return 0;
        }
        return Math.min(NUDGE_MOST, (stoppedFor - NUDGE_AFTER) * NUDGE_RATE / SharedConstants.TICKS_PER_SECOND);
    }

    private static Course toward(SableFlight.State state, Vec3 middle, Vec3 spot, double heading, double fastest,
                                 double least) {
        Vec3 off = new Vec3(spot.x - middle.x, 0, spot.z - middle.z);
        Vec3 wanted = off.scale(POSITION_GAIN);
        double speed = wanted.length();
        if (speed > 0) {
            wanted = wanted.scale(Math.max(least, Math.min(fastest, speed)) / speed);
        }
        Vec3 front = flat(state.nose());
        Vec3 right = flat(state.right());
        return new Course(wanted.dot(front), wanted.dot(right), heading);
    }

    private static double climbWanted(AutopilotBlockEntity.Phase phase, Orders orders, SableFlight.State state, double radio, double brake) {
        boolean down = phase == AutopilotBlockEntity.Phase.DESCENT || phase == AutopilotBlockEntity.Phase.LAND;
        if (down && orders.slam()) {
            return -slamSink(radio, orders.legsDown(), orders.legsDueIn(), brake);
        }
        return switch (phase) {
            case TAKEOFF -> LIFT_OFF_CLIMB;
            case DESCENT -> -Math.max(orders.legsDown() ? LANDING_SINK : 0, approach(radio - PAD_HOVER, MOST_SINK, CLIMB_EASE));
            case LAND -> orders.legsDown() ? -LANDING_SINK : 0;
            default -> {
                double toGo = orders.altitude() - state.position().y;
                if (orders.climbBoost() && toGo > 0) {
                    yield approach(toGo, CLIMB_BOOST_SPEED, CLIMB_BOOST_EASE);
                }
                yield Math.signum(toGo) * approach(Math.abs(toGo), toGo > 0 ? MOST_CLIMB : MOST_SINK, CLIMB_EASE);
            }
        };
    }

    private static double slamSink(double radio, boolean legsDown, double legsDueIn, double brake) {
        double above = Math.max(0, radio - SLAM_CUSHION);
        double sink = Math.min(SLAM_SINK, Math.sqrt(SLAM_TOUCHDOWN * SLAM_TOUCHDOWN + 2 * brake * above));
        if (legsDown) {
            return sink;
        }
        if (legsDueIn > 0) {
            return Math.min(sink, above / legsDueIn);
        }
        return Math.min(sink, Math.sqrt(2 * brake * Math.max(0, radio - PAD_HOVER)));
    }

    private double slamBrake(SableFlight.State state, double mass) {
        double weight = mass * state.gravity() * learnt.lift;
        double spare = weight > 0 ? mostLift() / weight - 1 : 0;
        return Mth.clamp(SLAM_SPARE_SHARE * spare * state.gravity(), SLAM_LEAST_BRAKE, SLAM_BRAKE);
    }

    private static double approach(double away, double fastest, double ease) {
        double off = Math.max(0, away);
        return Math.min(fastest, Math.min(HOLD_GAIN * off, Math.sqrt(ease * off)));
    }

    private double easedClimb(double wanted, boolean climbBoost, boolean slam) {
        boolean hard = climbBoost || Math.abs(easedClimb) > MOST_CLIMB;
        double ease = slam ? SLAM_EASE : hard ? CLIMB_BOOST_EASE : CLIMB_EASE;
        double step = ease / SharedConstants.TICKS_PER_SECOND;
        double before = easedClimb;
        easedClimb = Mth.clamp(wanted, easedClimb - step, easedClimb + step);
        climbLead = (easedClimb - before) * SharedConstants.TICKS_PER_SECOND;
        return easedClimb;
    }

    private AutopilotBlockEntity.Phase next(AutopilotBlockEntity.Phase phase, Orders orders, SableFlight.State state, Vec3 going,
                                            Vec3 middle, double radio) {
        return switch (phase) {
            case TAKEOFF -> radio > CLEAR ? AutopilotBlockEntity.Phase.CLIMB : phase;
            case CLIMB -> Math.abs(orders.altitude() - state.position().y) < AT_HEIGHT ? AutopilotBlockEntity.Phase.CRUISE : phase;
            case CRUISE -> arrived(orders, going, middle) && orders.landAtPin() || stoppedShort(orders, middle)
                ? comeDownAtPin(orders) : phase;
            case DESCENT -> radio <= PAD_HOVER + 1 && orders.legsDown() ? AutopilotBlockEntity.Phase.LAND : phase;
            default -> phase;
        };
    }

    private AutopilotBlockEntity.Phase comeDownAtPin(Orders orders) {
        spot = target(orders, 0);
        spotHeading = pads.verified() ? pads.heading() : lastHeading;
        return AutopilotBlockEntity.Phase.DESCENT;
    }

    private boolean arrived(Orders orders, Vec3 going, Vec3 middle) {
        Vec3 target = target(orders, middle.y);
        boolean known = !orders.landAtPin() || pads.verified();
        boolean over = orders.lateral() == AutopilotBlockEntity.Lateral.DESTINATION && known
            && Math.hypot(target.x - middle.x, target.z - middle.z) < OVER && Math.hypot(going.x, going.z) < STILL;
        overFor = over ? overFor + 1 : 0;
        return overFor >= OVER_TICKS;
    }

    private boolean stoppedShort(Orders orders, Vec3 middle) {
        boolean moved = stoppedAt == null || Math.hypot(middle.x - stoppedAt.x, middle.z - stoppedAt.z) > STOPPED_DRIFT;
        if (moved || !landingAtPin(orders) || !pads.verified()) {
            stoppedAt = middle;
            stoppedFor = 0;
            return false;
        }
        stoppedFor++;
        if (stoppedFor % STOPPED_TICKS != 0 || !pads.settleAt(Mth.floor(middle.x), Mth.floor(middle.z))) {
            return false;
        }
        lastPad = pads.pad();
        return true;
    }

    private void lookForPad(ServerLevel level, AutopilotBlockEntity.Phase phase, Orders orders, SableFlight.State state, Vec3 middle) {
        if (phase != AutopilotBlockEntity.Phase.CRUISE || !landingAtPin(orders)) {
            return;
        }
        pads.tick(level, middle, Mth.floor(orders.pinX()), Mth.floor(orders.pinZ()), state.heading());
        PadSearch.Pad pad = pads.pad();
        if (pad != null && Math.hypot(pad.x() + 0.5 - middle.x, pad.z() + 0.5 - middle.z) < SLIDE) {
            pads.verify(state.heading());
        }
        lastPad = pads.pad() == null ? lastPad : pads.pad();
    }

    private static boolean landingAtPin(Orders orders) {
        return orders.landAtPin() && orders.lateral() == AutopilotBlockEntity.Lateral.DESTINATION;
    }

    boolean noGroundAtPin(Orders orders) {
        return landingAtPin(orders) && pads.exhausted();
    }

    int padReach() {
        return pads.reach();
    }

    int padFromPin(Orders orders) {
        PadSearch.Pad pad = landingAtPin(orders) && pads.verified() ? pads.pad() : null;
        return pad == null ? 0 : (int) Math.round(Math.hypot(pad.x() - orders.pinX(), pad.z() - orders.pinZ()));
    }

    private Vec3 target(Orders orders, double y) {
        PadSearch.Pad pad = orders.landAtPin() ? pads.pad() : null;
        return pad == null ? new Vec3(orders.pinX(), y, orders.pinZ()) : new Vec3(pad.x() + 0.5, y, pad.z() + 0.5);
    }

    private double liftShare(SableFlight.State state, Vec3 going, double mass, double climb, boolean learning, boolean slam) {
        double error = climb - going.y;
        double upright = Math.max(LEAST_UPRIGHT, state.up().y);
        double pull = slam ? climbLead + SLAM_CLIMB_GAIN * error : CLIMB_GAIN * error;
        double wanted = mass * (state.gravity() + pull) / upright;
        double least = mass * state.gravity() * (slam ? SLAM_LEAST_LIFT : LEAST_LIFT) / upright;
        double push = Math.max(least, wanted) * learnt.lift;
        double most = mostLift();
        if (learning && wanted > least && push < most && Math.abs(error) < LEARNING_ERROR) {
            double step = TRIM_RATE / SharedConstants.TICKS_PER_SECOND * error / (Math.abs(climb) + 1);
            learnt.lift = Mth.clamp(learnt.lift + step, 1 / MOST_TRIM, MOST_TRIM);
        }
        return push / Math.max(1, most);
    }

    private double hoverShare(SableFlight.State state, double mass) {
        return mass * state.gravity() * learnt.lift / Math.max(1, mostLift());
    }

    private void level(Tilt tilt) {
        double rate = LEVEL_TRIM_RATE / SharedConstants.TICKS_PER_SECOND;
        learnt.pitch = Mth.clamp(learnt.pitch + rate * tilt.front(), -MOST_LEVEL_TRIM, MOST_LEVEL_TRIM);
        learnt.roll = Mth.clamp(learnt.roll + rate * tilt.right(), -MOST_LEVEL_TRIM, MOST_LEVEL_TRIM);
    }

    private Balance balance(SableFlight.State state, Vec3 middle, @Nullable Vec3 centreOfMass) {
        if (centreOfMass == null || wiring.clustersOut() <= 0) {
            return Balance.EVEN;
        }
        Vec3 off = centreOfMass.subtract(middle);
        double ahead = off.dot(flat(state.nose())) / wiring.clustersOut();
        double right = off.dot(flat(state.right())) / wiring.clustersOut();
        return new Balance(Mth.clamp(ahead, -MOST_SPLIT, MOST_SPLIT), Mth.clamp(right, -MOST_SPLIT, MOST_SPLIT));
    }

    private static double split(double tilt, double rate, double held) {
        return Mth.clamp(LEVEL_GAIN * tilt + LEVEL_DAMPING * rate + held, -MOST_SPLIT, MOST_SPLIT);
    }

    private void lift(ServerLevel level, BlockPos origin, double share, double ahead, double right) {
        lastShare = Mth.clamp(share, 0, 1);
        for (int i = 0; i < CLUSTER_SIDES.length; i++) {
            clusterShares[i] = Mth.clamp(lastShare * (1 + CLUSTER_SIDES[i][0] * ahead + CLUSTER_SIDES[i][1] * right), 0, 1);
        }
        fire(level, origin);
    }

    private void fire(ServerLevel level, BlockPos origin) {
        List<List<BlockPos>> clusters = wiring.clusters();
        for (int i = 0; i < clusters.size() && i < CLUSTER_SIDES.length; i++) {
            List<BlockPos> cluster = clusters.get(i);
            int least = lastShare > 0 ? IDLE_SIGNAL * cluster.size() : 0;
            clusterTotals[i] = Math.max(least, held(clusterShares[i] * FULL * cluster.size(), clusterTotals[i]));
            Relays.spread(level, origin, cluster, clusterTotals[i], false);
        }
    }

    private double turn(double wanted, double heading, double yawRate, boolean learning) {
        lastHeadingWanted = wanted;
        double off = Mth.wrapDegrees(wanted - heading);
        double rate = Mth.clamp(YAW_GAIN * off, -MOST_YAW_RATE, MOST_YAW_RATE);
        double error = rate - yawRate;
        if (learning && Math.abs(off) < YAW_LEARNING) {
            double step = YAW_TRIM_RATE / SharedConstants.TICKS_PER_SECOND * error * YAW_RATE_GAIN;
            learnt.yaw = Mth.clamp(learnt.yaw + step, -MOST_YAW_TRIM, MOST_YAW_TRIM);
        }
        return YAW_RATE_GAIN * error + learnt.yaw;
    }

    private void move(ServerLevel level, BlockPos origin, SableFlight.State state, Vec3 going, double mass, boolean learning,
                      double ahead, double across, double turn, boolean boosting) {
        lastAhead = ahead;
        lastAcross = across;
        Vec3 front = flat(state.nose());
        Vec3 right = flat(state.right());
        double goingAhead = going.x * front.x + going.z * front.z;
        double goingAcross = going.x * right.x + going.z * right.z;
        lastGoingAhead = goingAhead;
        lastGoingAcross = goingAcross;
        double speeding = Mth.clamp(SPEED_GAIN * (ahead - goingAhead), -MOST_ACCELERATION, MOST_ACCELERATION);
        double shove = mass * speeding / Math.max(1, mostMains()) + learnt.drag * goingAhead;
        double error = ahead - goingAhead;
        boolean steady = Math.abs(error) < DRAG_LEARNING_ERROR && Math.abs(shove) < 1;
        boolean overrunning = error < -DRAG_LEARNING_ERROR;
        if (learning && goingAhead > DRAG_LEARNING_SPEED && (steady || overrunning)) {
            double step = DRAG_RATE / SharedConstants.TICKS_PER_SECOND * Math.min(error, DRAG_LEARNING_ERROR) / goingAhead;
            learnt.drag = Mth.clamp(learnt.drag + step, LEAST_DRAG, MOST_DRAG);
        }
        mainsTotal = boosting ? FULL * wiring.mains().size() : held(Math.max(0, shove) * FULL * wiring.mains().size(), mainsTotal);
        double braking = boosting ? 0 : Math.max(0, -shove) * mostMains() / Math.max(1, mostRetros());
        retrosTotal = held(Math.min(1, braking) * FULL * wiring.retros().size(), retrosTotal);
        Relays.spread(level, origin, wiring.mains(), mainsTotal, false);
        Relays.spread(level, origin, wiring.retros(), retrosTotal, false);
        double speedingAcross = Mth.clamp(SPEED_GAIN * (across - goingAcross), -MOST_ACCELERATION, MOST_ACCELERATION);
        double sideways = mass * speedingAcross / Math.max(1, 2 * mostJet());
        Jets jets = wiring.jets();
        pair(level, origin, jets.noseRight(), jets.noseLeft(), sideways + turn, NOSE_PAIR);
        pair(level, origin, jets.tailRight(), jets.tailLeft(), sideways - turn, TAIL_PAIR);
    }

    private void pair(ServerLevel level, BlockPos origin, @Nullable BlockPos rightward, @Nullable BlockPos leftward, double push,
                      int pair) {
        int signed = held(Mth.clamp(push, -1, 1) * JET_MOST_SIGNAL, jetsHeld[pair]);
        jetsHeld[pair] = signed;
        jetSignals[2 * pair] = Math.max(0, signed);
        jetSignals[2 * pair + 1] = Math.max(0, -signed);
        drive(level, origin, rightward, jetSignals[2 * pair]);
        drive(level, origin, leftward, jetSignals[2 * pair + 1]);
    }

    private static void drive(ServerLevel level, BlockPos origin, @Nullable BlockPos relay, int signal) {
        if (relay != null) {
            Relays.drive(level, origin, relay, signal, false);
        }
    }

    private static int held(double wanted, int last) {
        return Math.abs(wanted - last) < SIGNAL_HOLD ? last : (int) Math.round(wanted);
    }

    void jumped() {
        smoothedGoing = null;
        pads.reset();
        lastPad = null;
        overFor = 0;
        stoppedFor = 0;
    }

    Vec3 middle(SableFlight.State state) {
        Vec3 right = flat(state.right()).scale(wiring.middleRight());
        return state.position().add(right).add(flat(state.nose()).scale(wiring.middleAhead()));
    }

    private static Vec3 flat(Vec3 way) {
        Vec3 flat = new Vec3(way.x, 0, way.z);
        return flat.lengthSqr() < NO_WAY ? Vec3.ZERO : flat.normalize();
    }

    private static double push(double setting) {
        return Thrusters.CREATIVE_PUSH * Math.max(1, Math.round(SkylinersConfig.THRUST_SETTING.get() * setting)) / 99.0;
    }

    private double mostLift() {
        return liftThrusters * push(LIFT_SETTING);
    }

    private double mostMains() {
        return wiring.mains().size() * push(MAIN_SETTING);
    }

    private double mostRetros() {
        return wiring.retros().size() * push(RETRO_SETTING);
    }

    private static double mostJet() {
        return push(JET_SETTING) * JET_MOST_SIGNAL / FULL;
    }

    void rest(ServerLevel level, BlockPos origin) {
        Relays.drive(level, origin, links(), 0, false);
        lastShare = 0;
        Arrays.fill(clusterTotals, 0);
        Arrays.fill(jetSignals, 0);
        Arrays.fill(jetsHeld, 0);
        mainsTotal = 0;
        retrosTotal = 0;
    }

    void stop(ServerLevel level, BlockPos origin) {
        rest(level, origin);
        primed = false;
        righting = false;
        spinning = false;
        spot = null;
        pads.reset();
        startCounting();
        easedClimb = 0;
    }

    Report report() {
        return new Report(lastShare, learnt.lift, learnt.pitch, learnt.roll, learnt.drag, lastTilt.front(), lastTilt.right(),
            Arrays.stream(clusterTotals).boxed().toList(), mainsTotal, retrosTotal, Arrays.stream(jetSignals).boxed().toList(), lastClimb,
            lastGoingAhead, lastGoingAcross, easedClimb, lastAhead, lastAcross, lastHeadingWanted, lastPad, lastMiddle, lastUpset,
            righting);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag clusters = new ListTag();
        wiring.clusters().forEach(cluster -> clusters.add(Relays.write(cluster)));
        tag.put("Clusters", clusters);
        tag.put("Mains", Relays.write(wiring.mains()));
        tag.put("Retros", Relays.write(wiring.retros()));
        tag.put("Jets", wiring.jets().save());
        tag.put("Feet", Relays.write(wiring.feet()));
        tag.put("Grille", Relays.write(wiring.grille()));
        tag.putDouble("MiddleRight", wiring.middleRight());
        tag.putDouble("MiddleAhead", wiring.middleAhead());
        tag.putDouble("ClustersOut", wiring.clustersOut());
        learnt.save(tag);
        return tag;
    }

    void load(CompoundTag tag, Rotation turn) {
        List<List<BlockPos>> clusters = new ArrayList<>();
        for (Tag entry : tag.getList("Clusters", Tag.TAG_LIST)) {
            clusters.add(Turning.turn(Relays.read((ListTag) entry), turn));
        }
        configure(new Wiring(clusters, Turning.turn(Relays.read(tag.getList("Mains", Tag.TAG_INT_ARRAY)), turn),
            Turning.turn(Relays.read(tag.getList("Retros", Tag.TAG_INT_ARRAY)), turn), Jets.load(tag.getCompound("Jets"), turn),
            Turning.turn(Relays.read(tag.getList("Feet", Tag.TAG_INT_ARRAY)), turn),
            Turning.turn(Relays.read(tag.getList("Grille", Tag.TAG_INT_ARRAY)), turn), tag.getDouble("MiddleRight"),
            tag.getDouble("MiddleAhead"), tag.getDouble("ClustersOut")));
        learnt.load(tag);
    }
}
