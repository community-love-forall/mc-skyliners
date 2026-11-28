package dev.skyliners.autopilot;

import dev.skyliners.block.EngineRepeaterBlockEntity;
import dev.skyliners.block.Relays;
import dev.skyliners.block.Turning;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.boost.SpeedBoost;
import dev.skyliners.skywriting.Skywriting;
import dev.skyliners.upship.UpShip;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public final class ZeppelinPilot {
    private static final List<TakeoffHold> HOLDS = List.of(UpShip::holds);
    private static final List<Course> COURSES = List.of(SpeedBoost::steer, Skywriting::steer);
    static final int ENGINES = 4;
    private static final double HOT_AIR = 1.5;
    private static final int FULL_SIGNAL = 15;
    public static final double BURNER_GAS = 500;
    private static final double THINNING = 0.004;
    private static final int PILOT_FLAME = 1;
    private static final double HEIGHT_GAIN = 0.05;
    private static final double MAX_CLIMB = 2;
    private static final double MAX_SINK = 1.5;
    private static final double LANDING_GAIN = 0.06;
    private static final double LANDING_SINK = 1;
    private static final double FASTEST_LANDING = 3;
    private static final double CEILING_SHARE = 0.85;
    private static final double CLIMB_SHARE = 0.03;
    private static final double LIFT_LEARN = 0.0004;
    private static final double LIFT_TRIM_LIMIT = 0.2;
    private static final double MOST_SHARE = 0.3;
    private static final double RESTING = 0.8;
    private static final double PITCH_SPLIT = 0.05;
    private static final double PITCH_DAMPING = 0.1;
    private static final double PITCH_LEARN = 0.0005;
    private static final double MOST_SPLIT = 0.8;
    private static final double SPEED_GAIN = 1.5;
    private static final double THRUST_LEARN = 0.003;
    private static final double MOST_THRUST_TRIM = 3;
    private static final double LEARNING_SPEED = 1;
    private static final double ASTERN_BOOST = 4;
    private static final double SIGNAL_HOLD = 0.75;
    private static final double YAW_GAIN = 0.4;
    private static final double YAW_DAMPING = 3;
    private static final double MOST_YAW = 10;
    private static final double HAND_NOSE = 8;
    private static final double APPROACH_SLOWING = 0.08;
    private static final double APPROACH_LEAST = 0.8;
    private static final double OVER_PIN = 6;
    private static final double STOPPED = 1;
    private static final double SETTLED_HEIGHT = 3;
    private static final double SETTLED_SINK = 0.3;
    private static final int SETTLED_TICKS = 20;
    private static final int UP_SHIP_TICKS = 60 * SharedConstants.TICKS_PER_SECOND;
    private static final double UP_SHIP_RISEN = 1;
    private static final double LEVEL_OFF = 8;
    private static final double ENGINES_CLEAR = 15;
    private static final double GLIDE_FLOOR = 20;
    private static final double GLIDE = 0.25;

    public record Cell(List<BlockPos> relays, double ahead, double fullGas) {
    }

    record Orders(AutopilotBlockEntity.Phase phase, double altitude, double speed, double heading, AutopilotBlockEntity.Lateral lateral,
                  double pinX, double pinZ, double radius, boolean landAtPin) {
    }

    public record Report(List<Integer> cells, List<Integer> ahead, List<Integer> astern, double liftTrim, double pitchTrim, double thrustTrim) {
    }

    private List<Cell> cells = List.of();
    private Map<Integer, List<BlockPos>> ahead = Map.of();
    private Map<Integer, List<BlockPos>> astern = Map.of();
    private int burners;
    private double fullGas;
    private double gasAbove;
    private double middleAft;
    private double liftTrim;
    private double pitchTrim;
    private double thrustTrim;
    private double lastPitch;
    private double lastHeading;
    private boolean primed;
    private boolean holdAsked;
    private boolean letGo;
    private int settled;
    private int risingTicks;
    private final ZeppelinControls controls = new ZeppelinControls();
    private double lastClimb;
    private double lastSplit;
    private double lastThrust;
    private double lastTurn;
    private final Map<Integer, Integer> cellSignals = new HashMap<>();
    private final Map<Integer, Integer> engineSignals = new HashMap<>();

    void configure(List<Cell> cells, Map<Integer, List<BlockPos>> ahead, Map<Integer, List<BlockPos>> astern, double gasAbove, double middleAft) {
        this.cells = List.copyOf(cells);
        this.ahead = Map.copyOf(ahead);
        this.astern = Map.copyOf(astern);
        this.gasAbove = gasAbove;
        this.middleAft = middleAft;
        this.burners = cells.stream().mapToInt(cell -> cell.relays().size()).sum();
        this.fullGas = cells.stream().mapToDouble(Cell::fullGas).sum();
    }

    boolean wired() {
        return burners > 0;
    }

    void wireControls(BlockPos rudder, BlockPos elevator, BlockPos port, BlockPos starboard, BlockPos lever) {
        controls.wire(rudder, elevator, port, starboard, lever);
    }

    List<BlockPos> links() {
        List<BlockPos> links = new ArrayList<>();
        cells.forEach(cell -> links.addAll(cell.relays()));
        ahead.values().forEach(links::addAll);
        astern.values().forEach(links::addAll);
        return links;
    }

    void engage(SableFlight.State state) {
        lastPitch = state.pitch();
        lastHeading = state.heading();
        settled = 0;
        risingTicks = 0;
        holdAsked = false;
        letGo = false;
        primed = true;
    }

    AutopilotBlockEntity.Phase fly(ServerLevel level, BlockPos origin, Orders orders, SableFlight.State state, double radio, double mass) {
        if (!primed) {
            engage(state);
        }
        if (orders.phase() == AutopilotBlockEntity.Phase.TAKEOFF && held(level, origin, radio)) {
            lastPitch = state.pitch();
            lastHeading = state.heading();
            rest(level, origin, state, mass);
            return AutopilotBlockEntity.Phase.TAKEOFF;
        }
        double pitch = state.pitch();
        double pitchRate = (pitch - lastPitch) * SharedConstants.TICKS_PER_SECOND;
        double yawRate = Mth.wrapDegrees(state.heading() - lastHeading) * SharedConstants.TICKS_PER_SECOND;
        lastPitch = pitch;
        lastHeading = state.heading();
        Vec3 middle = middle(state);
        double distance = Math.hypot(orders.pinX() - middle.x, orders.pinZ() - middle.z);
        boolean overPin = orders.lateral() == AutopilotBlockEntity.Lateral.DESTINATION && distance < OVER_PIN && Math.abs(state.airspeed()) < STOPPED;
        boolean rising = orders.phase() == AutopilotBlockEntity.Phase.TAKEOFF;
        boolean comingDown = orders.phase() == AutopilotBlockEntity.Phase.LAND || !rising && orders.landAtPin() && overPin;
        double altitude = altitude(orders, state, radio, distance);
        double climb = comingDown ? -landingSink(radio) : Mth.clamp(HEIGHT_GAIN * (altitude - state.position().y), -MAX_SINK, MAX_CLIMB);
        burn(level, origin, state, mass, climb, pitch, pitchRate);
        boolean upShip = rising && radio < ENGINES_CLEAR;
        if (upShip || comingDown && radio < ENGINES_CLEAR) {
            drive(level, origin, holdSpeed(state, 0), 0, false);
        } else {
            Course.Steer steer = steer(level, origin, middle, state.heading());
            double heading = steer != null ? steer.heading() : heading(orders, state, middle, distance);
            double ahead = Mth.wrapDegrees(heading - state.heading());
            double speed = steer != null ? steer.speed() : speed(orders, distance, ahead);
            double thrust = steer != null && steer.holdsThrust() ? lastThrust : holdSpeed(state, speed);
            drive(level, origin, thrust, yaw(heading, state.heading(), yawRate), false);
        }
        settled = comingDown && radio < SETTLED_HEIGHT && Math.abs(state.velocity().y) < SETTLED_SINK ? settled + 1 : 0;
        if (settled >= SETTLED_TICKS) {
            return AutopilotBlockEntity.Phase.OFF;
        }
        if (rising) {
            return upShip(radio, orders.phase());
        }
        return comingDown ? AutopilotBlockEntity.Phase.LAND : heightPhase(altitude - state.position().y);
    }

    private static double altitude(Orders orders, SableFlight.State state, double radio, double distance) {
        if (!orders.landAtPin() || orders.lateral() != AutopilotBlockEntity.Lateral.DESTINATION) {
            return orders.altitude();
        }
        double ground = state.position().y - radio;
        return Math.min(orders.altitude(), ground + GLIDE_FLOOR + GLIDE * Math.max(0, distance - OVER_PIN));
    }

    private static double landingSink(double radio) {
        return Mth.clamp(LANDING_GAIN * radio, LANDING_SINK, FASTEST_LANDING);
    }

    private boolean held(ServerLevel level, BlockPos origin, double radio) {
        if (letGo || !(level.getBlockEntity(origin) instanceof AutopilotBlockEntity autopilot)) {
            return false;
        }
        boolean first = !holdAsked;
        holdAsked = true;
        boolean holding = false;
        for (TakeoffHold hold : HOLDS) {
            holding |= hold.holds(level, autopilot, radio, first);
        }
        letGo = !holding;
        return holding;
    }

    @Nullable
    private static Course.Steer steer(ServerLevel level, BlockPos origin, Vec3 middle, double heading) {
        if (!(level.getBlockEntity(origin) instanceof AutopilotBlockEntity autopilot)) {
            return null;
        }
        for (Course course : COURSES) {
            Course.Steer steer = course.steer(level, autopilot, middle, heading);
            if (steer != null) {
                return steer;
            }
        }
        return null;
    }

    private AutopilotBlockEntity.Phase upShip(double radio, AutopilotBlockEntity.Phase phase) {
        risingTicks++;
        if (radio >= ENGINES_CLEAR) {
            return AutopilotBlockEntity.Phase.CLIMB;
        }
        return risingTicks > UP_SHIP_TICKS && radio < UP_SHIP_RISEN ? AutopilotBlockEntity.Phase.OFF : phase;
    }

    private static AutopilotBlockEntity.Phase heightPhase(double toGo) {
        if (Math.abs(toGo) < LEVEL_OFF) {
            return AutopilotBlockEntity.Phase.CRUISE;
        }
        return toGo > 0 ? AutopilotBlockEntity.Phase.CLIMB : AutopilotBlockEntity.Phase.DESCENT;
    }

    private void burn(ServerLevel level, BlockPos origin, SableFlight.State state, double mass, double climb, double pitch, double pitchRate) {
        double error = climb - state.velocity().y;
        double share = Mth.clamp(CLIMB_SHARE * error + liftTrim, -MOST_SHARE, MOST_SHARE);
        if (Math.abs(share) < MOST_SHARE) {
            liftTrim = Mth.clamp(liftTrim + LIFT_LEARN * error, -LIFT_TRIM_LIMIT, LIFT_TRIM_LIMIT);
        }
        double split = Mth.clamp(-PITCH_SPLIT * pitch - PITCH_DAMPING * pitchRate + pitchTrim, -MOST_SPLIT, MOST_SPLIT);
        if (Math.abs(split) < MOST_SPLIT) {
            pitchTrim = Mth.clamp(pitchTrim - PITCH_LEARN * pitch, -MOST_SPLIT, MOST_SPLIT);
        }
        lastClimb = climb;
        lastSplit = split;
        setBurners(level, origin, floats(state, mass) * (1 + share), split);
    }

    double ceiling(SableFlight.State state, double mass) {
        double most = CEILING_SHARE * fullGas;
        double air = state.air() * Math.exp(-THINNING * gasAbove);
        if (Double.isNaN(mass) || mass <= 0 || most <= 0 || air <= 0) {
            return Double.NaN;
        }
        return state.position().y + Math.log(air * HOT_AIR * most / mass) / THINNING;
    }

    private double floats(SableFlight.State state, double mass) {
        double air = state.air() * Math.exp(-THINNING * gasAbove);
        return Double.isNaN(mass) || air <= 0 ? 0 : mass / (HOT_AIR * air);
    }

    private void setBurners(ServerLevel level, BlockPos origin, double gas, double split) {
        double reach = cells.stream().mapToDouble(cell -> Math.abs(cell.ahead())).max().orElse(1);
        double each = fullGas <= 0 ? 0 : FULL_SIGNAL * gas / fullGas;
        for (int i = 0; i < cells.size(); i++) {
            Cell cell = cells.get(i);
            double lean = reach > 0 ? cell.ahead() / reach : 0;
            int signal = Mth.clamp((int) Math.round(each * (1 + split * lean)), PILOT_FLAME, FULL_SIGNAL);
            Integer last = cellSignals.get(i);
            if (last == null || last != signal) {
                cellSignals.put(i, signal);
                Relays.drive(level, origin, cell.relays(), signal, false);
            }
        }
    }

    void rest(ServerLevel level, BlockPos origin, SableFlight.State state, double mass) {
        liftTrim = 0;
        settled = 0;
        risingTicks = 0;
        setBurners(level, origin, RESTING * floats(state, mass), pitchTrim);
        drive(level, origin, 0, 0, false);
        controls.show(level, origin, ZeppelinControls.Setting.AT_REST);
    }

    void stop(ServerLevel level, BlockPos origin) {
        drive(level, origin, 0, 0, false);
        controls.handOver(level, origin, ZeppelinControls.Setting.FLOATING);
    }

    void flyByHand(ServerLevel level, BlockPos origin, SableFlight.State state, double radio, double mass) {
        ZeppelinControls.Setting hand = controls.byHand(level, origin);
        if (hand == null) {
            return;
        }
        if (!primed) {
            engage(state);
        }
        double pitch = state.pitch();
        double pitchRate = (pitch - lastPitch) * SharedConstants.TICKS_PER_SECOND;
        lastPitch = pitch;
        lastHeading = state.heading();
        double climb = hand.lever() > 0 ? hand.lever() * MAX_CLIMB : hand.lever() * MAX_SINK;
        if (climb < 0 && radio < SETTLED_HEIGHT) {
            lastClimb = climb;
            setBurners(level, origin, RESTING * floats(state, mass), pitchTrim);
        } else {
            burn(level, origin, state, mass, climb, pitch + hand.elevator() * HAND_NOSE, pitchRate);
        }
        double thrust = (hand.port() + hand.starboard()) / 2 * FULL_SIGNAL;
        drive(level, origin, thrust, (hand.port() - hand.starboard()) / 2 * FULL_SIGNAL + hand.rudder() * MOST_YAW, true);
    }

    void showControls(ServerLevel level, BlockPos origin) {
        double lever = lastClimb > 0 ? lastClimb / MAX_CLIMB : lastClimb / MAX_SINK;
        double thrust = lastThrust / FULL_SIGNAL;
        controls.show(level, origin, new ZeppelinControls.Setting(lever, -lastSplit / MOST_SPLIT, thrust, thrust, lastTurn / MOST_YAW));
    }

    private static double speed(Orders orders, double distance, double offNose) {
        if (orders.lateral() != AutopilotBlockEntity.Lateral.DESTINATION) {
            return orders.speed();
        }
        double facing = Math.max(0, Math.cos(Math.toRadians(offNose)));
        double slowing = distance > OVER_PIN ? Math.max(APPROACH_LEAST, APPROACH_SLOWING * (distance - OVER_PIN / 2)) : APPROACH_SLOWING * Math.max(0, distance - OVER_PIN / 2);
        return Math.min(orders.speed(), slowing) * facing;
    }

    private static double heading(Orders orders, SableFlight.State state, Vec3 middle, double distance) {
        return switch (orders.lateral()) {
            case HEADING -> orders.heading();
            case DESTINATION -> distance < OVER_PIN / 2 ? state.heading() : Steering.bearingTo(middle, orders.pinX(), orders.pinZ());
            case ORBIT_LEFT, ORBIT_RIGHT -> Steering.round(orders.lateral() == AutopilotBlockEntity.Lateral.ORBIT_RIGHT, orders.pinX(), orders.pinZ(),
                orders.radius(), middle);
        };
    }

    private Vec3 middle(SableFlight.State state) {
        Vec3 nose = new Vec3(state.nose().x, 0, state.nose().z).normalize();
        return state.position().subtract(nose.scale(middleAft));
    }

    private double holdSpeed(SableFlight.State state, double speed) {
        Vec3 nose = new Vec3(state.nose().x, 0, state.nose().z).normalize();
        double ahead = state.velocity().x * nose.x + state.velocity().z * nose.z;
        double error = speed - ahead;
        double signal = thrustTrim * speed + SPEED_GAIN * error;
        if (Math.abs(signal) < FULL_SIGNAL && Math.abs(speed) >= LEARNING_SPEED) {
            thrustTrim = Mth.clamp(thrustTrim + THRUST_LEARN * error / speed, -MOST_THRUST_TRIM, MOST_THRUST_TRIM);
        }
        return signal;
    }

    private static double yaw(double wanted, double heading, double yawRate) {
        double off = Mth.wrapDegrees(wanted - heading);
        return Mth.clamp(YAW_GAIN * off - YAW_DAMPING * yawRate, -MOST_YAW, MOST_YAW);
    }

    private void drive(ServerLevel level, BlockPos origin, double thrust, double turn, boolean byHand) {
        lastThrust = thrust;
        lastTurn = turn;
        BoundingBox frame = level.getBlockEntity(origin) instanceof AutopilotBlockEntity autopilot ? autopilot.frame() : null;
        for (int engine = 0; engine < ENGINES; engine++) {
            double side = engine < ENGINES / 2 ? 1 : -1;
            double push = thrust + side * turn;
            if (!answered(level, frame, engine, push / FULL_SIGNAL, byHand)) {
                continue;
            }
            int key = engine * 2;
            setEngine(level, origin, key, ahead.getOrDefault(engine, List.of()), held(key, push));
            setEngine(level, origin, key + 1, astern.getOrDefault(engine, List.of()), held(key + 1, -push * ASTERN_BOOST));
        }
    }

    private int held(int key, double thrust) {
        double wanted = Mth.clamp(thrust, 0, FULL_SIGNAL);
        Integer last = engineSignals.get(key);
        return last != null && Math.abs(wanted - last) < SIGNAL_HOLD ? last : (int) Math.round(wanted);
    }

    private static boolean answered(ServerLevel level, @Nullable BoundingBox frame, int engine, double share, boolean byHand) {
        EngineRepeaterBlockEntity repeater = frame == null ? null : EngineRepeaterBlockEntity.standingBy(level, frame, engine);
        return repeater == null || repeater.ask(share, byHand);
    }

    private void setEngine(ServerLevel level, BlockPos origin, int key, List<BlockPos> relays, int signal) {
        Integer last = engineSignals.get(key);
        if (last == null || last != signal) {
            engineSignals.put(key, signal);
            Relays.drive(level, origin, relays, signal, true);
        }
    }

    Report report() {
        List<Integer> burning = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            burning.add(cellSignals.getOrDefault(i, 0));
        }
        List<Integer> forward = new ArrayList<>();
        List<Integer> back = new ArrayList<>();
        for (int engine = 0; engine < ENGINES; engine++) {
            forward.add(engineSignals.getOrDefault(engine * 2, 0));
            back.add(engineSignals.getOrDefault(engine * 2 + 1, 0));
        }
        return new Report(burning, forward, back, liftTrim, pitchTrim, thrustTrim);
    }

    void turn(Rotation turn) {
        cells = cells.stream().map(cell -> new Cell(Turning.turn(cell.relays(), turn), cell.ahead(), cell.fullGas())).toList();
        Map<Integer, List<BlockPos>> turnedAhead = new HashMap<>();
        ahead.forEach((engine, relays) -> turnedAhead.put(engine, Turning.turn(relays, turn)));
        ahead = turnedAhead;
        Map<Integer, List<BlockPos>> turnedAstern = new HashMap<>();
        astern.forEach((engine, relays) -> turnedAstern.put(engine, Turning.turn(relays, turn)));
        astern = turnedAstern;
        controls.turn(turn);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (Cell cell : cells) {
            CompoundTag saved = new CompoundTag();
            saved.put("Relays", Relays.write(cell.relays()));
            saved.putDouble("Ahead", cell.ahead());
            saved.putDouble("FullGas", cell.fullGas());
            list.add(saved);
        }
        tag.put("Cells", list);
        tag.put("AheadRelays", engines(ahead));
        tag.put("AsternRelays", engines(astern));
        tag.putDouble("GasAbove", gasAbove);
        tag.putDouble("LiftTrim", liftTrim);
        tag.putDouble("PitchTrim", pitchTrim);
        tag.putDouble("ThrustPerSpeed", thrustTrim);
        tag.putDouble("MiddleAft", middleAft);
        tag.put("Controls", controls.save());
        return tag;
    }

    private static CompoundTag engines(Map<Integer, List<BlockPos>> relays) {
        CompoundTag tag = new CompoundTag();
        relays.forEach((engine, offsets) -> tag.put(Integer.toString(engine), Relays.write(offsets)));
        return tag;
    }

    void load(CompoundTag tag, Rotation turn) {
        List<Cell> loaded = new ArrayList<>();
        for (Tag entry : tag.getList("Cells", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            List<BlockPos> relays = Relays.read(saved.getList("Relays", Tag.TAG_INT_ARRAY));
            double full = saved.contains("FullGas") ? saved.getDouble("FullGas") : BURNER_GAS * relays.size();
            loaded.add(new Cell(Turning.turn(relays, turn), saved.getDouble("Ahead"), full));
        }
        configure(loaded, engines(tag.getCompound("AheadRelays"), turn), engines(tag.getCompound("AsternRelays"), turn), tag.getDouble("GasAbove"),
            tag.getDouble("MiddleAft"));
        liftTrim = tag.getDouble("LiftTrim");
        pitchTrim = tag.getDouble("PitchTrim");
        thrustTrim = Mth.clamp(tag.getDouble("ThrustPerSpeed"), -MOST_THRUST_TRIM, MOST_THRUST_TRIM);
        controls.load(tag.getCompound("Controls"), turn);
        primed = false;
        cellSignals.clear();
        engineSignals.clear();
    }

    private static Map<Integer, List<BlockPos>> engines(CompoundTag tag, Rotation turn) {
        Map<Integer, List<BlockPos>> relays = new HashMap<>();
        for (int engine = 0; engine < ENGINES; engine++) {
            String key = Integer.toString(engine);
            if (tag.contains(key)) {
                relays.put(engine, Turning.turn(Relays.read(tag.getList(key, Tag.TAG_INT_ARRAY)), turn));
            }
        }
        return relays;
    }
}
