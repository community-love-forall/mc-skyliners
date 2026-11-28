package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.RocketSilhouette;
import dev.skyliners.airframe.Thrusters;
import dev.skyliners.block.Relays;
import dev.skyliners.block.Turning;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public final class RocketPilot {
    static final int COUNTDOWN = 200;
    private static final double CLEAR = 30;
    private static final double TOUCHDOWN = 1.5;
    private static final double DOWN = 1;
    private static final int SETTLED_TICKS = 20;
    private static final int HELD_UP_TICKS = 40;
    static final double FASTEST_FALL = 0.6;
    private static final double BRAKING_SHARE = 0.5;
    private static final double CLIMB_GAIN = 1.2;
    private static final double TRIM_RATE = 0.05;
    private static final double LEARNING_ERROR = 3;
    private static final double MOST_TRIM = 2;
    private static final double MOST_LEAN = 10;
    private static final double LEAN_GAIN = 0.8;
    private static final double BRAKING_LEAN = 6;
    private static final double BRAKING_LEAN_SHARE = 0.8;
    private static final double ARRIVED = 6;
    private static final double STILL = 0.5;
    private static final double SETTLING_ACROSS = 4;
    private static final double CIRCLING_REACH = 12;
    private static final int CIRCLING_MOST = 10 * 20;
    private static final double CIRCLING_ACROSS = 3;
    private static final double HOLD_GAIN = 0.5;
    private static final double HOLD_CLIMB = 8;
    private static final double UPRIGHT = 20;
    private static final double LAST_LEAN = 2;
    private static final double TOUCHING = 3;
    private static final double TILT_GAIN = 1.5;
    private static final double TILT_DAMPING = 6;
    private static final int FULL = 15;
    private static final double SIGNAL_HOLD = 0.75;
    private static final float SNAP_PUFF_VOLUME = 0.5F;
    private static final List<BiPredicate<ServerLevel, BlockPos>> HOLDS = new CopyOnWriteArrayList<>();

    public record Jets(@Nullable BlockPos ahead, @Nullable BlockPos right, @Nullable BlockPos back, @Nullable BlockPos left) {
        static final Jets NONE = new Jets(null, null, null, null);

        List<BlockPos> all() {
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos jet : new BlockPos[]{ahead, right, back, left}) {
                if (jet != null) {
                    all.add(jet);
                }
            }
            return all;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            put(tag, "Ahead", ahead);
            put(tag, "Right", right);
            put(tag, "Back", back);
            put(tag, "Left", left);
            return tag;
        }

        Jets turned(Rotation turn) {
            return new Jets(Turning.turn(ahead, turn), Turning.turn(right, turn), Turning.turn(back, turn), Turning.turn(left, turn));
        }

        static Jets load(CompoundTag tag, Rotation turn) {
            return new Jets(get(tag, "Ahead", turn), get(tag, "Right", turn), get(tag, "Back", turn), get(tag, "Left", turn));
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

    public record Report(double thrust, double trim, int counted, double tiltFront, double tiltRight, List<Integer> jets, double climbWanted) {
    }

    record Orders(AutopilotBlockEntity.Phase phase, double altitude, boolean toPin, double pinX, double pinZ, boolean waitUp) {
    }

    private record Attitude(double front, double right, double frontRate, double rightRate, Vec3 frontWay, Vec3 rightWay) {
        Vec3 leant() {
            return frontWay.scale(front).add(rightWay.scale(right));
        }

        double tilt() {
            return Math.hypot(front, right);
        }

        double growing() {
            double tilt = tilt();
            return tilt < 1e-3 ? Math.hypot(frontRate, rightRate) : (front * frontRate + right * rightRate) / tilt;
        }
    }

    private List<List<BlockPos>> bells = List.of();
    private Jets top = Jets.NONE;
    private Jets bottom = Jets.NONE;
    private boolean jetPlumesLeftOut;
    private int engines;
    private double trim = 1;
    private int counted;
    @Nullable
    private Vec3 rose;
    private boolean holding;
    private double lastFront;
    private double lastRight;
    private int settled;
    private int stoppedFor;
    private int circled;
    private double lastShare;
    private final int[] jetSignals = new int[8];
    private int lastTotal;
    private double lastClimb;
    private double lastRadio;
    private final RocketControls controls = new RocketControls();

    static double feetOverGround(Level level, @Nullable BoundingBox frame, int footBelow) {
        if (frame == null) {
            return Double.MAX_VALUE;
        }
        double out = RocketSilhouette.footOut(RocketSilhouette.scaleOf(footBelow));
        double x = (frame.minX() + frame.maxX() + 1) / 2.0;
        double z = (frame.minZ() + frame.maxZ() + 1) / 2.0;
        double lowest = Double.MAX_VALUE;
        for (int across : new int[]{-1, 1}) {
            for (int along : new int[]{-1, 1}) {
                lowest = Math.min(lowest, Legs.overGround(level, new Vec3(x + across * out, frame.minY(), z + along * out)));
            }
        }
        return lowest;
    }

    public static void holdCountdownWhile(BiPredicate<ServerLevel, BlockPos> hold) {
        HOLDS.add(hold);
    }

    static boolean countdownHeld(ServerLevel level, BlockPos origin, AutopilotBlockEntity.Phase phase, int counted) {
        if (phase != AutopilotBlockEntity.Phase.TAKEOFF || counted > 0) {
            return false;
        }
        for (BiPredicate<ServerLevel, BlockPos> hold : HOLDS) {
            if (hold.test(level, origin)) {
                return true;
            }
        }
        return false;
    }

    void configure(List<List<BlockPos>> bells, Jets top, Jets bottom) {
        this.bells = bells.stream().map(List::copyOf).toList();
        this.top = top;
        this.bottom = bottom;
        this.engines = bells.stream().mapToInt(List::size).sum();
    }

    boolean wired() {
        return engines > 0;
    }

    List<BlockPos> links() {
        List<BlockPos> links = new ArrayList<>();
        bells.forEach(links::addAll);
        links.addAll(top.all());
        links.addAll(bottom.all());
        return links;
    }

    void turn(Rotation turn) {
        bells = bells.stream().map(bell -> Turning.turn(bell, turn)).toList();
        top = top.turned(turn);
        bottom = bottom.turned(turn);
    }

    int counted() {
        return counted;
    }

    RocketControls controls() {
        return controls;
    }

    double radio() {
        return lastRadio;
    }

    void begin(SableFlight.State state) {
        counted = 0;
        settled = 0;
        stoppedFor = 0;
        circled = 0;
        rose = state.position();
        lastFront = 0;
        lastRight = 0;
    }

    AutopilotBlockEntity.Phase fly(ServerLevel level, BlockPos origin, Orders orders, SableFlight.State state, double radio, double mass) {
        if (rose == null) {
            begin(state);
        }
        leaveJetPlumesOut(level, origin);
        lastRadio = radio;
        AutopilotBlockEntity.Phase phase = orders.phase();
        if (phase == AutopilotBlockEntity.Phase.TAKEOFF && counted < COUNTDOWN) {
            counted++;
            rest(level, origin);
            return phase;
        }
        long now = level.getGameTime();
        Vec3 goal = orders.toPin() ? new Vec3(orders.pinX(), 0, orders.pinZ()) : rose;
        Vec3 toGo = new Vec3(goal.x - state.position().x, 0, goal.z - state.position().z);
        double highest = Math.max(orders.altitude(), state.position().y - radio + CLEAR * 2);
        Attitude attitude = attitude(state);
        if (controls.watch(level, origin, phase, radio, across(state), attitude.tilt(), attitude.growing(), attitude.leant())) {
            puffAll(level, origin);
        }
        RocketControls.Limits limits = controls.limits(orders.toPin(), radio, now);
        double climb = climbWanted(phase, highest, state, radio, mass, limits);
        lastClimb = climb;
        boolean learning = phase == AutopilotBlockEntity.Phase.CRUISE && controls.calm(now, attitude.tilt());
        thrust(level, origin, state, mass, climb, slowing(phase, state, climb, mass), learning);
        jets(level, origin, attitude, lean(phase, state, toGo, radio, limits, now));
        boolean resting = resting(phase, state, radio);
        if (resting) {
            rest(level, origin);
        }
        settled = resting ? settled + 1 : 0;
        if (settled >= SETTLED_TICKS) {
            return AutopilotBlockEntity.Phase.OFF;
        }
        return next(phase, highest, state, radio, mass, holding && !orders.toPin() || orders.waitUp() ? null : toGo);
    }

    private boolean resting(AutopilotBlockEntity.Phase phase, SableFlight.State state, double radio) {
        boolean landing = phase == AutopilotBlockEntity.Phase.LAND;
        double climb = state.velocity().y;
        stoppedFor = (landing || phase == AutopilotBlockEntity.Phase.DESCENT) && Math.abs(climb) < STILL ? stoppedFor + 1 : 0;
        return landing && radio < TOUCHING && climb > -STILL || stoppedFor >= HELD_UP_TICKS;
    }

    private AutopilotBlockEntity.Phase next(AutopilotBlockEntity.Phase phase, double highest, SableFlight.State state, double radio, double mass,
                                            @Nullable Vec3 toGo) {
        return switch (phase) {
            case TAKEOFF -> radio > CLEAR ? AutopilotBlockEntity.Phase.CLIMB : phase;
            case CLIMB -> coastsTo(state) >= highest ? AutopilotBlockEntity.Phase.CRUISE : phase;
            case CRUISE -> toGo != null && arrived(state, toGo) ? AutopilotBlockEntity.Phase.DESCENT : phase;
            case DESCENT -> radio <= brakingHeight(state, mass) ? AutopilotBlockEntity.Phase.LAND : phase;
            default -> phase;
        };
    }

    private boolean arrived(SableFlight.State state, Vec3 toGo) {
        double distance = toGo.length();
        circled = distance < CIRCLING_REACH ? circled + 1 : 0;
        boolean still = distance < ARRIVED && across(state) < STILL;
        return still || circled >= CIRCLING_MOST && across(state) < CIRCLING_ACROSS;
    }

    private double slowing(AutopilotBlockEntity.Phase phase, SableFlight.State state, double climb, double mass) {
        if (phase != AutopilotBlockEntity.Phase.LAND || climb >= -TOUCHDOWN) {
            return 0;
        }
        return braking(state, mass) * Mth.clamp(state.velocity().y / climb, 0, 1);
    }

    static double across(@Nullable SableFlight.State state) {
        return state == null ? 0 : Math.hypot(state.velocity().x, state.velocity().z);
    }

    static double coastsTo(SableFlight.State state) {
        double climb = Math.max(0, state.velocity().y);
        return state.position().y + climb * climb / (2 * FASTEST_FALL * Math.max(1, state.gravity()));
    }

    private double climbWanted(AutopilotBlockEntity.Phase phase, double highest, SableFlight.State state, double radio, double mass,
                               RocketControls.Limits limits) {
        double below = highest - state.position().y;
        return switch (phase) {
            case TAKEOFF, CLIMB -> Math.min(limits.climb(), Math.sqrt(2 * state.gravity() * Math.max(0, below)) + 1);
            case CRUISE -> Mth.clamp(HOLD_GAIN * below, -HOLD_CLIMB, HOLD_CLIMB);
            case DESCENT -> -limits.fall();
            default -> -Math.max(TOUCHDOWN, Math.sqrt(2 * braking(state, mass) * Math.max(0, radio - DOWN)));
        };
    }

    private double braking(SableFlight.State state, double mass) {
        double spare = mostThrust() / (trim * Math.max(1, mass * state.gravity())) - 1;
        return Math.max(1, BRAKING_SHARE * spare * state.gravity());
    }

    private double brakingHeight(SableFlight.State state, double mass) {
        double falling = Math.max(0, -state.velocity().y);
        return DOWN + falling * falling / (2 * braking(state, mass)) + falling;
    }

    private double mostThrust() {
        return engines * Thrusters.CREATIVE_PUSH * SkylinersConfig.THRUST_SETTING.get() / 99.0;
    }

    private static Vec3 leanWanted(AutopilotBlockEntity.Phase phase, SableFlight.State state, Vec3 toGo, double radio, RocketControls.Limits limits) {
        boolean turning = phase == AutopilotBlockEntity.Phase.CLIMB && limits.climbingLean() > 0;
        boolean upright = phase == AutopilotBlockEntity.Phase.TAKEOFF || phase == AutopilotBlockEntity.Phase.CLIMB && !turning
            || phase == AutopilotBlockEntity.Phase.LAND && radio < TOUCHING;
        if (upright) {
            return Vec3.ZERO;
        }
        double most = switch (phase) {
            case CLIMB -> limits.climbingLean();
            case CRUISE -> limits.cruiseLean();
            default -> phase == AutopilotBlockEntity.Phase.LAND && radio < UPRIGHT ? LAST_LEAN : MOST_LEAN;
        };
        double distance = toGo.length();
        boolean crossing = phase == AutopilotBlockEntity.Phase.CRUISE || turning;
        double braking = crossing ? Math.min(BRAKING_LEAN, BRAKING_LEAN_SHARE * most) : BRAKING_LEAN;
        double slowing = state.gravity() * Math.tan(Math.toRadians(braking));
        double fastest = crossing ? limits.across() : SETTLING_ACROSS;
        double speed = Math.min(fastest, Math.sqrt(2 * slowing * distance));
        Vec3 wanted = distance < 1e-3 ? Vec3.ZERO : toGo.scale(speed / distance);
        Vec3 off = wanted.subtract(state.velocity().x, 0, state.velocity().z).scale(LEAN_GAIN);
        double lean = off.length();
        return lean > most ? off.scale(most / lean) : off;
    }

    private Vec3 lean(AutopilotBlockEntity.Phase phase, SableFlight.State state, Vec3 toGo, double radio, RocketControls.Limits limits, long now) {
        if (controls.adrift()) {
            return controls.runaway(now);
        }
        return controls.levelling() ? Vec3.ZERO : leanWanted(phase, state, toGo, radio, limits);
    }

    private void thrust(ServerLevel level, BlockPos origin, SableFlight.State state, double mass, double climb, double slowing, boolean learning) {
        double error = climb - state.velocity().y;
        double tilt = Math.max(0.5, state.up().y);
        double wanted = mass * (state.gravity() + slowing + CLIMB_GAIN * error) / tilt;
        double least = mass * state.gravity() * (1 - FASTEST_FALL) / tilt;
        double push = Math.max(least, wanted) * trim;
        if (learning && wanted > least && push < mostThrust() && Math.abs(error) < LEARNING_ERROR) {
            trim = Mth.clamp(trim + TRIM_RATE / 20 * error / (Math.abs(climb) + 1), 1 / MOST_TRIM, MOST_TRIM);
        }
        engines(level, origin, push / Math.max(1, mostThrust()));
    }

    private void engines(ServerLevel level, BlockPos origin, double share) {
        lastShare = Mth.clamp(share, 0, 1);
        int total = held(lastShare * FULL * engines, lastTotal);
        lastTotal = total;
        int each = total / Math.max(1, engines);
        int engine = 0;
        for (List<BlockPos> bell : bells) {
            for (BlockPos relay : bell) {
                Relays.drive(level, origin, relay, each + (engine < total - each * engines ? 1 : 0), false);
                engine++;
            }
        }
    }

    private Attitude attitude(SableFlight.State state) {
        Vec3 axis = state.up();
        Vec3 front = flat(state.nose());
        Vec3 right = flat(state.right());
        double tiltFront = Math.toDegrees(Math.asin(Mth.clamp(axis.dot(front), -1, 1)));
        double tiltRight = Math.toDegrees(Math.asin(Mth.clamp(axis.dot(right), -1, 1)));
        Attitude attitude = new Attitude(tiltFront, tiltRight, (tiltFront - lastFront) * 20, (tiltRight - lastRight) * 20, front, right);
        lastFront = tiltFront;
        lastRight = tiltRight;
        return attitude;
    }

    private void jets(ServerLevel level, BlockPos origin, Attitude attitude, Vec3 lean) {
        double pushFront = TILT_GAIN * (lean.dot(attitude.frontWay()) - attitude.front()) - TILT_DAMPING * attitude.frontRate();
        double pushRight = TILT_GAIN * (lean.dot(attitude.rightWay()) - attitude.right()) - TILT_DAMPING * attitude.rightRate();
        int frontSignal = signal(pushFront);
        int sideSignal = signal(pushRight);
        pair(level, origin, top.ahead(), top.back(), pushFront);
        pair(level, origin, top.right(), top.left(), pushRight);
        pair(level, origin, bottom.back(), bottom.ahead(), pushFront);
        pair(level, origin, bottom.left(), bottom.right(), pushRight);
        int[] now = {pushFront > 0 ? frontSignal : 0, pushRight > 0 ? sideSignal : 0, pushFront < 0 ? frontSignal : 0, pushRight < 0 ? sideSignal : 0,
            pushFront < 0 ? frontSignal : 0, pushRight < 0 ? sideSignal : 0, pushFront > 0 ? frontSignal : 0, pushRight > 0 ? sideSignal : 0};
        System.arraycopy(now, 0, jetSignals, 0, jetSignals.length);
    }

    private void leaveJetPlumesOut(ServerLevel level, BlockPos origin) {
        if (jetPlumesLeftOut) {
            return;
        }
        jetPlumesLeftOut = true;
        for (Jets ring : List.of(top, bottom)) {
            ring.all().forEach(relay -> Thrusters.leavePlumeOut(level, origin.offset(relay)));
        }
    }

    private static int signal(double push) {
        return (int) Math.round(Mth.clamp(Math.abs(push), 0, FULL));
    }

    private static int held(double wanted, int last) {
        return Math.abs(wanted - last) < SIGNAL_HOLD ? last : (int) Math.round(wanted);
    }

    Report report() {
        List<Integer> jets = new ArrayList<>();
        for (int signal : jetSignals) {
            jets.add(signal);
        }
        return new Report(lastShare, trim, counted, lastFront, lastRight, jets, lastClimb);
    }

    private static Vec3 flat(Vec3 way) {
        Vec3 flat = new Vec3(way.x, 0, way.z);
        return flat.lengthSqr() < 1e-9 ? Vec3.ZERO : flat.normalize();
    }

    private static void pair(ServerLevel level, BlockPos origin, @Nullable BlockPos forward, @Nullable BlockPos backward, double push) {
        int signal = signal(push);
        drive(level, origin, forward, push > 0 ? signal : 0);
        drive(level, origin, backward, push < 0 ? signal : 0);
    }

    private static void drive(ServerLevel level, BlockPos origin, @Nullable BlockPos relay, int signal) {
        if (relay != null) {
            Relays.drive(level, origin, relay, signal, false);
        }
    }

    private void puffAll(ServerLevel level, BlockPos origin) {
        for (BlockPos jet : jetRelays()) {
            if (jet != null) {
                level.playSound(null, origin.offset(jet), SkylinersRegistry.ROCKET_JET_PUFF.get(), SoundSource.BLOCKS, SNAP_PUFF_VOLUME, 1.0F);
            }
        }
    }

    void rest(ServerLevel level, BlockPos origin) {
        Relays.drive(level, origin, links(), 0, false);
        lastShare = 0;
        Arrays.fill(jetSignals, 0);
    }

    List<BlockPos> jetRelays() {
        return Arrays.asList(top.ahead(), top.right(), top.back(), top.left(), bottom.ahead(), bottom.right(), bottom.back(), bottom.left());
    }

    void landHere(SableFlight.State state) {
        rose = state.position();
        holding = false;
    }

    void holdHere() {
        holding = true;
    }

    boolean holding() {
        return holding;
    }

    void stop(ServerLevel level, BlockPos origin) {
        rest(level, origin);
        controls.stop();
        rose = null;
        holding = false;
        counted = 0;
        settled = 0;
        stoppedFor = 0;
        circled = 0;
        lastShare = 0;
        lastClimb = 0;
        lastTotal = 0;
        Arrays.fill(jetSignals, 0);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag saved = new ListTag();
        bells.forEach(bell -> saved.add(Relays.write(bell)));
        tag.put("Bells", saved);
        tag.put("TopJets", top.save());
        tag.put("BottomJets", bottom.save());
        tag.putDouble("Trim", trim);
        tag.putInt("Counted", counted);
        controls.save(tag);
        if (rose != null) {
            tag.putDouble("RoseX", rose.x);
            tag.putDouble("RoseY", rose.y);
            tag.putDouble("RoseZ", rose.z);
        }
        return tag;
    }

    void load(CompoundTag tag, Rotation turn) {
        List<List<BlockPos>> loaded = new ArrayList<>();
        for (Tag entry : tag.getList("Bells", Tag.TAG_LIST)) {
            loaded.add(Turning.turn(Relays.read((ListTag) entry), turn));
        }
        configure(loaded, Jets.load(tag.getCompound("TopJets"), turn), Jets.load(tag.getCompound("BottomJets"), turn));
        trim = tag.contains("Trim") ? Mth.clamp(tag.getDouble("Trim"), 1 / MOST_TRIM, MOST_TRIM) : 1;
        counted = tag.getInt("Counted");
        controls.load(tag);
        rose = tag.contains("RoseX") ? new Vec3(tag.getDouble("RoseX"), tag.getDouble("RoseY"), tag.getDouble("RoseZ")) : null;
    }
}
