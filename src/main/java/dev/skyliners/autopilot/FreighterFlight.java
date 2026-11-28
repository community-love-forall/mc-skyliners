package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.block.Relays;
import dev.skyliners.block.RetractableLegBlockEntity;
import dev.skyliners.block.Turning;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.spaceweather.SpaceWeather;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public final class FreighterFlight extends StandingFlight {
    private static final int FAR_PAD = 80;
    private static final int CLIMB = 40;
    private static final double CRUISE = 20;
    private static final int SHOWN_STEPS = 10;
    private static final int SHOWN_EVERY = 10;
    private static final double MAINS_SHOWN_FROM = 0.05;
    private static final List<Hold> HOLDS = new CopyOnWriteArrayList<>();
    private static final int TAKEOFF_HELD_LONGEST = 600;
    private static final int LEGS_AWAITED_LONGEST = 200;
    public static final int BOOST_TICKS = 160;
    public static final int BOOST_REST_TICKS = 200;
    private static final long NO_BOOST = Long.MIN_VALUE;
    private static final float BOOST_VOLUME = 3;
    private static final long NO_JUMP = Long.MIN_VALUE;
    private static final Map<Holder<SoundEvent>, Holder<SoundEvent>> COMPUTER_SAYS = Map.of(
        SkylinersRegistry.ANNOUNCEMENT_TAKEOFF, SkylinersRegistry.FREIGHTER_COMPUTER_TAKEOFF,
        SkylinersRegistry.ANNOUNCEMENT_LANDING, SkylinersRegistry.FREIGHTER_COMPUTER_LANDING,
        SkylinersRegistry.ANNOUNCEMENT_ARRIVAL, SkylinersRegistry.FREIGHTER_COMPUTER_ARRIVAL,
        SkylinersRegistry.ANNOUNCEMENT_SPACE, SkylinersRegistry.FREIGHTER_COMPUTER_SPACE,
        SkylinersRegistry.ANNOUNCEMENT_GRAVITY, SkylinersRegistry.FREIGHTER_COMPUTER_GRAVITY,
        SkylinersRegistry.ANNOUNCEMENT_METEORS, SkylinersRegistry.FREIGHTER_COMPUTER_METEORS,
        SkylinersRegistry.ANNOUNCEMENT_ASTEROIDS, SkylinersRegistry.FREIGHTER_COMPUTER_ASTEROIDS,
        SkylinersRegistry.ANNOUNCEMENT_FLARE, SkylinersRegistry.FREIGHTER_COMPUTER_FLARE,
        SkylinersRegistry.ANNOUNCEMENT_ALL_CLEAR, SkylinersRegistry.FREIGHTER_COMPUTER_ALL_CLEAR
    );

    private final FreighterPilot pilot = new FreighterPilot();
    private final FreighterLegs legs = new FreighterLegs();
    private int legsAwaited;
    private int heldFor;
    @Nullable
    private String heldBy;
    private final ShownShare lift = new ShownShare(SHOWN_STEPS, SHOWN_EVERY);
    private final ShownShare mains = new ShownShare(SHOWN_STEPS, SHOWN_EVERY);
    private boolean noGround;
    private boolean padSaid;
    private boolean systemsOut;
    private final BalkedLanding balked = new BalkedLanding();
    private final EngineGlow glow = new EngineGlow();
    private final FreighterPlumes plumes = new FreighterPlumes();
    private List<BlockPos> mainRelays = List.of();
    private double middleRight;
    private double middleAhead;
    private boolean middleKnown;
    private long boostUntil = NO_BOOST;
    private boolean boosting;
    private final FreighterJump jump = new FreighterJump();
    private final FreighterClimbBoost climb = new FreighterClimbBoost();
    private final FreighterSlam slam = new FreighterSlam();
    private final FreighterSpin spin = new FreighterSpin();
    @Nullable
    private BlockPos jumpDrive;
    private long jumpingSince = NO_JUMP;
    private boolean jumpsAllowed;

    public enum JumpStage {
        UNAVAILABLE, READY, SPOOLING
    }

    public record JumpShown(JumpStage stage, double spooled) {
        public static final JumpShown UNAVAILABLE = new JumpShown(JumpStage.UNAVAILABLE, 0);
    }

    private record Hold(String why, BiPredicate<ServerLevel, BlockPos> holds) {
    }

    public enum BoostAnswer implements StringRepresentable {
        BOOSTING,
        RESTING,
        NOT_FLYING,
        NO_SHIP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum BoostStage {
        READY, FIRING, RESTING
    }

    public record BoostShown(BoostStage stage, double left) {
        public static final BoostShown READY = new BoostShown(BoostStage.READY, 0);
    }

    @Override
    public Craft craft() {
        return Craft.FREIGHTER;
    }

    public void configure(FreighterPilot.Wiring wiring) {
        pilot.configure(wiring);
        knowMiddle(wiring);
    }

    public void wireLegs(List<BlockPos> bays) {
        legs.configure(bays);
    }

    public String legsShown(AutopilotBlockEntity autopilot) {
        if (legs.count() == 0 || autopilot.getLevel() == null) {
            return "fixed";
        }
        RetractableLegBlockEntity.Motion motion = legs.motion(autopilot.getLevel(), autopilot.getBlockPos());
        return motion == null ? "moving" : motion.name().toLowerCase(Locale.ROOT);
    }

    public void wireJumpDrive(@Nullable BlockPos offset) {
        jumpDrive = offset;
    }

    @Nullable
    public static FreighterJump.Answer jump(ServerLevel level, @Nullable AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot == null ? null : autopilot.flight(FreighterFlight.class);
        if (freighter == null) {
            return null;
        }
        SableFlight.State state = SableFlight.read(autopilot, autopilot.getBlockState().getValue(AutopilotBlock.FACING));
        if (state == null) {
            FreighterJump.Answer refused = FreighterJump.refusal(autopilot, Vec3.atCenterOf(autopilot.getBlockPos()));
            return refused == null ? FreighterJump.Answer.NOT_FLYING : refused;
        }
        FreighterJump.Answer answer = freighter.jump.start(level, autopilot, freighter.pilot.middle(state), freighter.jumpDrive);
        if (answer == FreighterJump.Answer.JUMPING) {
            freighter.jumpingSince = level.getGameTime();
            autopilot.changed();
        }
        return answer;
    }

    public static JumpShown jumpOf(AutopilotBlockEntity autopilot, double now) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        if (freighter == null) {
            return JumpShown.UNAVAILABLE;
        }
        if (freighter.jumpingSince != NO_JUMP) {
            return new JumpShown(JumpStage.SPOOLING, Mth.clamp((now - freighter.jumpingSince) / FreighterJump.SPOOL_TICKS, 0, 1));
        }
        boolean ready = freighter.jumpsAllowed && autopilot.lateral == AutopilotBlockEntity.Lateral.DESTINATION && FreighterJump.flyingAlong(autopilot);
        return ready ? new JumpShown(JumpStage.READY, 0) : JumpShown.UNAVAILABLE;
    }

    public int jumpLoadedAfter() {
        return jump.loadedAfter();
    }

    public long jumpedAt() {
        return jump.jumpedAt();
    }

    private void jumpTick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        boolean allowed = SkylinersConfig.FREIGHTER_HYPERSPACE_JUMP.get();
        if (allowed != jumpsAllowed) {
            jumpsAllowed = allowed;
            autopilot.changed();
        }
        jump.tick(level, autopilot, flight, pilot.middle(flight), pilot, jumpDrive);
        if (!jump.jumping() && jumpingSince != NO_JUMP) {
            jumpingSince = NO_JUMP;
            autopilot.changed();
        }
    }

    private void knowMiddle(FreighterPilot.Wiring wiring) {
        middleRight = wiring.middleRight();
        middleAhead = wiring.middleAhead();
        middleKnown = !wiring.clusters().isEmpty();
    }

    public static float liftOf(AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        return freighter == null ? 0 : freighter.lift.shown();
    }

    public static float mainsOf(AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        return freighter == null ? 0 : freighter.mains.shown();
    }

    public static List<BlockPos> mainRelaysOf(AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        return freighter == null ? List.of() : freighter.mainRelays;
    }

    @Nullable
    public static Vec3 middleOf(AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        if (freighter == null || !freighter.middleKnown) {
            return null;
        }
        Direction nose = autopilot.getBlockState().getValue(AutopilotBlock.FACING);
        Vec3 ahead = Vec3.atLowerCornerOf(nose.getNormal()).scale(freighter.middleAhead);
        Vec3 right = Vec3.atLowerCornerOf(nose.getClockWise().getNormal()).scale(freighter.middleRight);
        return Vec3.atCenterOf(autopilot.getBlockPos()).add(ahead).add(right);
    }

    @Nullable
    public static Vec3 sternOf(AutopilotBlockEntity autopilot) {
        Vec3 middle = middleOf(autopilot);
        BoundingBox frame = autopilot.frame();
        if (middle == null || frame == null) {
            return middle;
        }
        Direction astern = autopilot.getBlockState().getValue(AutopilotBlock.FACING).getOpposite();
        Direction.Axis axis = astern.getAxis();
        boolean positive = astern.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        int last = positive ? axis.choose(frame.maxX(), frame.maxY(), frame.maxZ()) : axis.choose(frame.minX(), frame.minY(), frame.minZ());
        double edge = last + 0.5;
        return axis == Direction.Axis.X ? new Vec3(edge, middle.y, middle.z) : new Vec3(middle.x, middle.y, edge);
    }

    public FreighterPilot.Report report() {
        return pilot.report();
    }

    @Nullable
    public static String heldBy(AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        return freighter == null ? null : freighter.heldBy;
    }

    public static BoostAnswer boost(ServerLevel level, @Nullable AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot == null ? null : autopilot.flight(FreighterFlight.class);
        return freighter == null ? BoostAnswer.NO_SHIP : freighter.startBoost(level, autopilot);
    }

    private BoostAnswer startBoost(ServerLevel level, AutopilotBlockEntity autopilot) {
        if (!flyingAlong(autopilot)) {
            return BoostAnswer.NOT_FLYING;
        }
        long now = level.getGameTime();
        if (boostUntil != NO_BOOST && now < boostUntil + BOOST_REST_TICKS) {
            return BoostAnswer.RESTING;
        }
        boostUntil = now + BOOST_TICKS;
        roarAtStern(level, autopilot, SkylinersRegistry.SPEED_BOOST.get());
        autopilot.changed();
        return BoostAnswer.BOOSTING;
    }

    public static FreighterClimbBoost.Answer climbBoost(ServerLevel level, @Nullable AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot == null ? null : autopilot.flight(FreighterFlight.class);
        if (freighter == null) {
            return FreighterClimbBoost.Answer.NO_SHIP;
        }
        SableFlight.State state = SableFlight.read(autopilot, autopilot.getBlockState().getValue(AutopilotBlock.FACING));
        if (state == null) {
            return SkylinersConfig.FREIGHTER_CLIMB_BOOST.get() ? FreighterClimbBoost.Answer.NOT_FLYING : FreighterClimbBoost.Answer.SWITCHED_OFF;
        }
        return freighter.climb.start(level, autopilot, state.position().y);
    }

    public static FreighterClimbBoost.Shown climbOf(AutopilotBlockEntity autopilot, double now) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        return freighter == null ? FreighterClimbBoost.Shown.UNAVAILABLE : freighter.climb.shown(now, FreighterJump.flyingAlong(autopilot));
    }

    public static FreighterSlam.Answer slam(ServerLevel level, @Nullable AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot == null ? null : autopilot.flight(FreighterFlight.class);
        if (freighter == null) {
            return FreighterSlam.Answer.NO_SHIP;
        }
        SableFlight.State state = SableFlight.read(autopilot, autopilot.getBlockState().getValue(AutopilotBlock.FACING));
        if (state == null) {
            return SkylinersConfig.FREIGHTER_SLAM_LANDING.get() ? FreighterSlam.Answer.NOT_FLYING : FreighterSlam.Answer.SWITCHED_OFF;
        }
        double radio = freighter.feetOverGround(level, autopilot);
        FreighterSlam.Answer answer = freighter.slam.start(level, autopilot, radio, heldNow(level, autopilot.getBlockPos()));
        if (answer == FreighterSlam.Answer.SLAMMING) {
            autopilot.phase = AutopilotBlockEntity.Phase.DESCENT;
            freighter.landHere(autopilot, state);
            autopilot.lateral = AutopilotBlockEntity.Lateral.HEADING;
            autopilot.landAtPin = false;
            autopilot.changed();
        }
        return answer;
    }

    public static FreighterSlam.Stage slamOf(AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        return freighter == null ? FreighterSlam.Stage.UNAVAILABLE : freighter.slam.stage();
    }

    public static FreighterSpin.Answer spin(ServerLevel level, @Nullable AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot == null ? null : autopilot.flight(FreighterFlight.class);
        if (freighter == null) {
            return FreighterSpin.Answer.NO_SHIP;
        }
        SableFlight.State state = SableFlight.read(autopilot, autopilot.getBlockState().getValue(AutopilotBlock.FACING));
        if (state == null) {
            return SkylinersConfig.FREIGHTER_SPIN.get() ? FreighterSpin.Answer.NOT_FLYING : FreighterSpin.Answer.SWITCHED_OFF;
        }
        return freighter.spin.start(level, autopilot, freighter.pilot, freighter.feetOverGround(level, autopilot));
    }

    public static FreighterSpin.Stage spinOf(AutopilotBlockEntity autopilot) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        return freighter == null ? FreighterSpin.Stage.UNAVAILABLE : freighter.spin.stage();
    }

    private static boolean flyingAlong(AutopilotBlockEntity autopilot) {
        return (autopilot.phase == AutopilotBlockEntity.Phase.CLIMB || autopilot.phase == AutopilotBlockEntity.Phase.CRUISE) && !autopilot.comingIn();
    }

    private static void roarAtStern(ServerLevel level, AutopilotBlockEntity autopilot, SoundEvent sound) {
        Vec3 stern = sternOf(autopilot);
        Vec3 at = stern == null ? Vec3.atCenterOf(autopilot.getBlockPos()) : stern;
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, BOOST_VOLUME, 1);
    }

    private FreighterPilot.Boost boostNow(ServerLevel level, AutopilotBlockEntity autopilot) {
        long now = level.getGameTime();
        boolean firing = boostUntil != NO_BOOST && now < boostUntil && flyingAlong(autopilot);
        if (boosting && !firing) {
            boostUntil = Math.min(boostUntil, now);
            roarAtStern(level, autopilot, SkylinersRegistry.BOOSTER_CUTOUT.get());
            autopilot.changed();
        }
        boosting = firing;
        if (firing) {
            return FreighterPilot.Boost.FIRING;
        }
        return boostUntil != NO_BOOST && now < boostUntil + BOOST_REST_TICKS ? FreighterPilot.Boost.SETTLING : FreighterPilot.Boost.NONE;
    }

    public static BoostShown boostOf(AutopilotBlockEntity autopilot, double now) {
        FreighterFlight freighter = autopilot.flight(FreighterFlight.class);
        if (freighter == null || freighter.boostUntil == NO_BOOST || now >= freighter.boostUntil + BOOST_REST_TICKS) {
            return BoostShown.READY;
        }
        if (now < freighter.boostUntil) {
            return new BoostShown(BoostStage.FIRING, (freighter.boostUntil - now) / BOOST_TICKS);
        }
        return new BoostShown(BoostStage.RESTING, (freighter.boostUntil + BOOST_REST_TICKS - now) / BOOST_REST_TICKS);
    }

    @Override
    boolean wired() {
        return pilot.wired();
    }

    @Override
    boolean assembledThroughSable() {
        return true;
    }

    @Override
    String unwiredKey() {
        return "message.skyliners.autopilot.no_thrusters";
    }

    @Override
    String assemblingKey() {
        return "message.skyliners.autopilot.assembling_freighter";
    }

    @Override
    String offKey() {
        return "message.skyliners.autopilot.off_freighter";
    }

    @Override
    Holder<SoundEvent> says(Holder<SoundEvent> announcement) {
        return COMPUTER_SAYS.getOrDefault(announcement, announcement);
    }

    @Override
    List<BlockPos> links() {
        return pilot.links();
    }

    @Override
    void turn(Rotation turn) {
        pilot.turn(turn);
        legs.turn(turn);
        jumpDrive = Turning.turn(jumpDrive, turn);
    }

    @Override
    void save(CompoundTag tag) {
        CompoundTag freighter = pilot.save();
        legs.save(freighter);
        balked.save(freighter);
        tag.put("Freighter", freighter);
        if (jumpDrive != null) {
            tag.putLong("FreighterJumpDrive", jumpDrive.asLong());
        }
    }

    @Override
    void load(CompoundTag tag, Rotation turn) {
        CompoundTag freighter = tag.getCompound("Freighter");
        pilot.load(freighter, turn);
        legs.load(freighter, turn);
        balked.load(freighter);
        if (!middleKnown) {
            knowMiddle(pilot.wiring());
        }
        jumpDrive = tag.contains("FreighterJumpDrive") ? Turning.turn(BlockPos.of(tag.getLong("FreighterJumpDrive")), turn) : null;
    }

    @Override
    void saveShared(CompoundTag tag) {
        if (middleKnown) {
            tag.putDouble("FreighterMiddleRight", middleRight);
            tag.putDouble("FreighterMiddleAhead", middleAhead);
        }
    }

    @Override
    void loadShared(CompoundTag tag) {
        middleKnown = tag.contains("FreighterMiddleRight") && tag.contains("FreighterMiddleAhead");
        middleRight = tag.getDouble("FreighterMiddleRight");
        middleAhead = tag.getDouble("FreighterMiddleAhead");
    }

    @Override
    void saveShown(CompoundTag tag) {
        lift.save(tag, "FreighterLift");
        mains.save(tag, "FreighterMains");
        if (boostUntil != NO_BOOST) {
            tag.putLong("FreighterBoostUntil", boostUntil);
        }
        if (jumpingSince != NO_JUMP) {
            tag.putLong("FreighterJumpingSince", jumpingSince);
        }
        tag.putBoolean("FreighterJumps", jumpsAllowed);
        tag.putBoolean("FreighterNoGround", noGround);
        if (heldBy != null) {
            tag.putString("FreighterHeldBy", heldBy);
        }
        tag.put("FreighterMainRelays", Relays.write(pilot.wiring().mains()));
        climb.saveShown(tag);
        slam.saveShown(tag);
        spin.saveShown(tag);
    }

    @Override
    void loadShown(CompoundTag tag) {
        lift.load(tag, "FreighterLift");
        mains.load(tag, "FreighterMains");
        boostUntil = tag.contains("FreighterBoostUntil") ? tag.getLong("FreighterBoostUntil") : NO_BOOST;
        jumpingSince = tag.contains("FreighterJumpingSince") ? tag.getLong("FreighterJumpingSince") : NO_JUMP;
        jumpsAllowed = tag.getBoolean("FreighterJumps");
        noGround = tag.getBoolean("FreighterNoGround");
        String why = tag.getString("FreighterHeldBy");
        heldBy = ResourceLocation.isValidPath(why) && !why.isEmpty() ? why : null;
        mainRelays = Relays.read(tag.getList("FreighterMainRelays", Tag.TAG_INT_ARRAY));
        climb.loadShown(tag);
        slam.loadShown(tag);
        spin.loadShown(tag);
    }

    private void callOffTakeoff(ServerLevel level, AutopilotBlockEntity autopilot) {
        heldFor = 0;
        autopilot.disengage(SoundEvents.NOTE_BLOCK_BASS.value());
        for (ServerPlayer player : Aboard.players(autopilot)) {
            player.displayClientMessage(Component.translatable("message.skyliners.freighter.takeoff_called_off"), true);
        }
    }

    public static void holdTakeoffWhile(String why, BiPredicate<ServerLevel, BlockPos> hold) {
        HOLDS.add(new Hold(why, hold));
    }

    @Nullable
    private static String takeoffHeld(ServerLevel level, BlockPos origin, AutopilotBlockEntity.Phase phase) {
        return phase == AutopilotBlockEntity.Phase.TAKEOFF ? heldNow(level, origin) : null;
    }

    @Nullable
    private static String heldNow(ServerLevel level, BlockPos origin) {
        for (Hold hold : HOLDS) {
            if (hold.holds().test(level, origin)) {
                return hold.why();
            }
        }
        return null;
    }

    @Override
    void engage(AutopilotBlockEntity autopilot, SableFlight.State state) {
        balked.forget();
        pilot.begin(state);
    }

    @Override
    void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        double radio = aloft(level, autopilot, flight);
        autopilot.watchUnattended(level, flight, radio);
        boolean systemsDown = systemsOut(level, autopilot);
        String why = takeoffHeld(level, autopilot.getBlockPos(), autopilot.phase);
        boolean held = why != null;
        heldFor = held ? heldFor + 1 : 0;
        if (!Objects.equals(why, heldBy)) {
            heldBy = why;
            autopilot.changed();
        }
        if (heldFor > TAKEOFF_HELD_LONGEST) {
            callOffTakeoff(level, autopilot);
        }
        AutopilotBlockEntity.Phase phase = autopilot.phase;
        boolean legsDown = legsDown(level, autopilot, phase);
        climb.tick(level, autopilot, flight.position().y);
        boolean noGroundNow = false;
        if (phase != AutopilotBlockEntity.Phase.OFF && !held && !systemsDown) {
            FreighterPilot.Orders orders = new FreighterPilot.Orders(phase, autopilot.targetAltitude, autopilot.targetSpeed,
                autopilot.targetHeading, autopilot.lateral, autopilot.orbitX, autopilot.orbitZ, autopilot.orbitRadius, autopilot.landAtPin,
                legsDown, boostNow(level, autopilot), climb.firing(), slam.firing(), slam.legsDueIn());
            AutopilotBlockEntity.Phase next = pilot.fly(level, autopilot.getBlockPos(), orders, flight, radio,
                SableFlight.mass(autopilot), SableFlight.centreOfMass(autopilot));
            if (next == AutopilotBlockEntity.Phase.OFF) {
                pilot.stop(level, autopilot.getBlockPos());
                autopilot.settle(level);
            } else if (balked.watch(phase, legsDown, flight.position().y)) {
                balked.giveUp(level, autopilot, flight, pilot);
            } else {
                autopilot.advance(next, AutopilotBlockEntity.Phase.DESCENT);
            }
            noGroundNow = pilot.noGroundAtPin(orders);
            sayFarPad(level, autopilot, pilot.padFromPin(orders));
        }
        sayNoGround(level, autopilot, noGroundNow);
        slam.tick(level, autopilot, flight, pilot.middle(flight), radio, pilot.wiring().clusters(), pilot.wiring().feet(),
            heldNow(level, autopilot.getBlockPos()));
        spin.tick(autopilot, pilot, radio);
        legs.tick(level, autopilot.getBlockPos(), autopilot.phase, radio, flight.velocity().y);
        long now = level.getGameTime();
        boolean liftShown = lift.take(pilot.report().lift(), now);
        double mainsShare = pilot.mainsShare();
        boolean mainsShown = mains.take(mainsShare < MAINS_SHOWN_FROM ? 0 : mainsShare, now);
        if (liftShown || mainsShown) {
            autopilot.changed();
        }
        glow.tick(level, autopilot.getBlockPos(), pilot.wiring().grille(), lift.shown(), mains.shown(), now);
        plumes.tick(level, autopilot.getBlockPos(), pilot.wiring().clusters(), pilot.wiring().mains(), radio);
        watchArrival(autopilot, flight, radio);
        jumpTick(level, autopilot, flight);
    }

    private boolean legsDown(ServerLevel level, AutopilotBlockEntity autopilot, AutopilotBlockEntity.Phase phase) {
        boolean down = legs.down(level, autopilot.getBlockPos());
        boolean landing = phase == AutopilotBlockEntity.Phase.DESCENT || phase == AutopilotBlockEntity.Phase.LAND;
        legsAwaited = landing && !down ? legsAwaited + 1 : 0;
        return down || legsAwaited > LEGS_AWAITED_LONGEST;
    }

    private boolean systemsOut(ServerLevel level, AutopilotBlockEntity autopilot) {
        SpaceWeather weather = spaceWeather();
        boolean out = weather != null && weather.blackedOut(level);
        if (out && !systemsOut) {
            pilot.stop(level, autopilot.getBlockPos());
        }
        systemsOut = out;
        return out;
    }

    private void sayFarPad(ServerLevel level, AutopilotBlockEntity autopilot, int fromPin) {
        if (fromPin < FAR_PAD) {
            padSaid = false;
            return;
        }
        if (padSaid) {
            return;
        }
        padSaid = true;
        Component words = Component.translatable("message.skyliners.autopilot.far_pad_freighter", fromPin);
        Aboard.players(autopilot).forEach(player -> player.displayClientMessage(words, false));
        level.playSound(null, autopilot.getBlockPos(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS,
            AutopilotBlockEntity.NOTE_VOLUME, AutopilotBlockEntity.NOTE_HIGH);
    }

    private void sayNoGround(ServerLevel level, AutopilotBlockEntity autopilot, boolean noGroundNow) {
        if (noGroundNow == noGround) {
            return;
        }
        noGround = noGroundNow;
        autopilot.changed();
        if (noGround) {
            BalkedLanding.sayAboard(autopilot, SkylinersRegistry.FREIGHTER_COMPUTER_HOLDING,
                Component.translatable("message.skyliners.autopilot.no_ground_freighter", pilot.padReach()));
            level.playSound(null, autopilot.getBlockPos(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS,
                AutopilotBlockEntity.NOTE_VOLUME, AutopilotBlockEntity.NOTE_LOW);
        }
    }

    @Override
    boolean noGroundAtPin() {
        return noGround;
    }

    @Override
    void stop(ServerLevel level, AutopilotBlockEntity autopilot) {
        pilot.stop(level, autopilot.getBlockPos());
    }

    @Override
    void landHere(AutopilotBlockEntity autopilot, SableFlight.State state) {
        pilot.landHere(state);
        autopilot.targetHeading = state.heading();
    }

    @Override
    Component offInTheAir(AutopilotBlockEntity autopilot, SableFlight.State state) {
        balked.offOnceDown();
        return super.offInTheAir(autopilot, state);
    }

    @Override
    void goAround() {
        balked.calledOff();
    }

    @Override
    double radio(Level level, AutopilotBlockEntity autopilot, double radio) {
        return balked.resting() ? 0 : super.radio(level, autopilot, radio);
    }

    @Override
    String comingDownKey() {
        return "message.skyliners.autopilot.coming_down_freighter";
    }

    @Override
    String offOnceDownKey() {
        return "message.skyliners.autopilot.off_once_down_freighter";
    }

    @Override
    int climb() {
        return CLIMB;
    }

    @Override
    double cruise() {
        return CRUISE;
    }

    @Override
    double feetOverGround(Level level, AutopilotBlockEntity autopilot) {
        return pilot.feetOverGround(level, autopilot.getBlockPos());
    }
}
