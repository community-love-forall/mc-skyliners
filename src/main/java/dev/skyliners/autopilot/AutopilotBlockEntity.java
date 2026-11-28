package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import dev.skyliners.airframe.AirframeGlue;
import dev.skyliners.airframe.Livery;
import dev.skyliners.block.Announcement;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.block.Control;
import dev.skyliners.block.GearLeverBlockEntity;
import dev.skyliners.block.Loaded;
import dev.skyliners.block.ParkingBrakeBlock;
import dev.skyliners.block.PilotSeatBlock;
import dev.skyliners.block.Relays;
import dev.skyliners.block.RetractableLegBlockEntity;
import dev.skyliners.block.Stowing;
import dev.skyliners.block.ThrustLeverBlock;
import dev.skyliners.block.ThrustRelayBlock;
import dev.skyliners.block.TillerBlock;
import dev.skyliners.block.Turning;
import dev.skyliners.block.VillageSpotter;
import dev.skyliners.cabin.AirPockets;
import dev.skyliners.cabin.Decompression;
import dev.skyliners.cabin.LightningStrikes;
import dev.skyliners.cabin.Turbulence;
import dev.skyliners.compat.PhysicsAssembler;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.impact.Impacts;
import dev.skyliners.spaceweather.SpaceWeather;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

public class AutopilotBlockEntity extends BlockEntity {
    public enum Channel {
        ENGINE_1, ENGINE_2, ENGINE_3, ENGINE_4, PITCH_UP, PITCH_DOWN, ROLL_LEFT, ROLL_RIGHT, STEER_LEFT, STEER_RIGHT, BRAKES;

        boolean synced() {
            return this != PITCH_UP && this != PITCH_DOWN && this != ROLL_LEFT && this != ROLL_RIGHT;
        }
    }

    public enum Phase {
        OFF, TAKEOFF, CLIMB, DESCENT, CRUISE, LAND, ROLLOUT
    }

    public enum Lateral {
        HEADING, ORBIT_LEFT, ORBIT_RIGHT, DESTINATION
    }

    public enum CircleSize {
        TIGHT(ORBIT_BANK), GENTLE(ORBIT_BANK / 2);

        public final double bank;

        CircleSize(double bank) {
            this.bank = bank;
        }

        public double radius(double speed, double gravity) {
            double tight = turning(speed, gravity, TIGHT.bank);
            if (this == TIGHT) {
                return tight;
            }
            return Math.max(tight * GENTLE_WIDER, Math.min(turning(speed, gravity, bank), GENTLE_WIDEST));
        }

        private static double turning(double speed, double gravity, double bank) {
            return Math.max(MIN_RADIUS, speed * speed / (Math.max(1, gravity) * Math.tan(Math.toRadians(bank))));
        }
    }

    public enum Button {
        ENGAGE, SPEED, HEADING, ALTITUDE, TIGHT_LEFT(Lateral.ORBIT_LEFT, CircleSize.TIGHT), GENTLE_LEFT(Lateral.ORBIT_LEFT, CircleSize.GENTLE),
        STRAIGHT(Lateral.HEADING, CircleSize.TIGHT), GENTLE_RIGHT(Lateral.ORBIT_RIGHT, CircleSize.GENTLE), TIGHT_RIGHT(Lateral.ORBIT_RIGHT, CircleSize.TIGHT);

        @Nullable
        public final Lateral way;
        @Nullable
        public final CircleSize size;

        Button() {
            this(null, null);
        }

        Button(@Nullable Lateral way, @Nullable CircleSize size) {
            this.way = way;
            this.size = size;
        }

        public boolean flies(Lateral lateral, CircleSize circle) {
            return way != null && way == lateral && (way == Lateral.HEADING || size == circle);
        }
    }

    public record Settings(int speed, int altitude, int heading, Lateral lateral, CircleSize circle, BlockPos destination, boolean landAtPin) {
        public static final StreamCodec<FriendlyByteBuf, Settings> STREAM_CODEC = NeoForgeStreamCodecs.composite(
            ByteBufCodecs.VAR_INT, Settings::speed,
            ByteBufCodecs.VAR_INT, Settings::altitude,
            ByteBufCodecs.VAR_INT, Settings::heading,
            NeoForgeStreamCodecs.enumCodec(Lateral.class), Settings::lateral,
            NeoForgeStreamCodecs.enumCodec(CircleSize.class), Settings::circle,
            BlockPos.STREAM_CODEC, Settings::destination,
            ByteBufCodecs.BOOL, Settings::landAtPin,
            Settings::new
        );

        Settings withSpeed(int to) {
            return new Settings(to, altitude, heading, lateral, circle, destination, landAtPin);
        }

        Settings withAltitude(int to) {
            return new Settings(speed, to, heading, lateral, circle, destination, landAtPin);
        }

        Settings withHeading(int to) {
            return new Settings(speed, altitude, to, Lateral.HEADING, circle, destination, landAtPin);
        }

        Settings withCircle(Lateral way, CircleSize size) {
            return new Settings(speed, altitude, heading, way, size, destination, landAtPin);
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Speed", speed);
            tag.putInt("Altitude", altitude);
            tag.putInt("Heading", heading);
            tag.putString("Lateral", lateral.name());
            tag.putString("Circle", circle.name());
            tag.putLong("Destination", destination.asLong());
            tag.putBoolean("LandAtPin", landAtPin);
            return tag;
        }

        static Settings load(CompoundTag tag) {
            return new Settings(tag.getInt("Speed"), tag.getInt("Altitude"), tag.getInt("Heading"),
                parse(Lateral.class, tag.getString("Lateral"), Lateral.HEADING), parse(CircleSize.class, tag.getString("Circle"), CircleSize.TIGHT),
                BlockPos.of(tag.getLong("Destination")), tag.getBoolean("LandAtPin"));
        }
    }

    record Plan(Phase phase, double runway, double altitude, double speed, double heading) {
    }

    private static final double PROTECT_CLIMB = 25;
    private static final double PROTECT_DIVE = 20;
    private static final double PROTECT_BANK = 35;
    private static final double HAND_PITCH_LOWEST = -5;
    private static final double HAND_PITCH_HIGHEST = 10;
    private static final double HAND_HELD_FROM = 1.4;
    private static final double HAND_LET_GO_BELOW = 1.3;
    private static final double MAX_SAFE_SPEED = 90;
    private static final int CEILING_MARGIN = 30;
    private static final double ROTATION_PITCH = 9;
    static final double HEIGHT_GAIN = 0.2;
    static final double MAX_CLIMB_RATE = 8;
    static final double MAX_SINK_RATE = 6;
    private static final double MIN_PITCH = -15;
    private static final double MAX_PITCH = 20;
    private static final double CRUISE_THRUST = 6;
    private static final double SPEED_GAIN = 0.6;
    private static final double THRUST_TRIM_RATE = 0.005;
    private static final double THRUST_TRIM_LIMIT = 5;
    private static final double BANK_GAIN = 0.8;
    private static final double TURN_DAMPING = 1.0;
    static final double MAX_BANK = 25;
    private static final double ORBIT_BANK = 20;
    public static final double MAX_ACCELERATION = 3;
    private static final double YAW_GAIN = 0.4;
    private static final double YAW_DAMPING = 0.5;
    private static final int YAW_SPLIT = 4;
    private static final double STEER_GAIN = 3;
    private static final double ORBIT_CAPTURE = 2;
    private static final double APPROACH = 1.3;
    static final double AIRBORNE = 3;
    private static final double LEVEL_OFF = 8;
    private static final double STILL_ACCELERATING = 0.4;
    private static final double APPROACH_MARGIN = 1.1;
    private static final double APPROACH_ATTITUDE = 1;
    private static final double APPROACH_SPEED_RATE = 0.005;
    private static final double APPROACH_SLOWEST = 0.75;
    static final double LANDING_SINK_RATE = 3;
    static final double FLARE_GAIN = 0.2;
    static final double FLARE_HEIGHT = LANDING_SINK_RATE / FLARE_GAIN;
    static final double TOUCHDOWN_SINK = Callouts.BUTTER_SINK / 2;
    private static final double LANDING_STEEP_HEIGHT = 60;
    private static final double LANDING_SETTLE_HEIGHT = 30;
    private static final double LANDING_FAST_SINK = 4.5;
    private static final double BANK_PER_BLOCK = 0.5;
    private static final double TURN_HEIGHT = 30;
    private static final double GEAR_UP_HEIGHT = 10;
    private static final int GEAR_WAIT = 20 * 20;
    private static final int ASSEMBLER_SEARCH = 12;
    private static final int ASSEMBLY_WAIT = 10 * 20;
    private static final double STOPPED = 0.5;
    private static final int UNATTENDED = 60 * 20;
    private static final int UNATTENDED_FAR_OFF = 10 * 20;
    static final int ABOARD_LOOK = 20;
    public static final double FLIGHT_DECK = 24;
    private static final Loaded<AutopilotBlockEntity> LOADED = new Loaded<>(AutopilotBlockEntity.class, true);
    private static final List<BiConsumer<ServerLevel, AutopilotBlockEntity>> ARRIVALS = new CopyOnWriteArrayList<>();
    public static final int HEADING_STEP = 5;
    public static final int ALTITUDE_STEP = 10;
    public static final int SPEED_STEP = 5;
    public static final int MIN_SPEED = 30;
    public static final int MAX_SPEED = 120;
    public static final int MIN_RADIUS = 150;
    private static final double GENTLE_WIDEST = 2500;
    private static final double GENTLE_WIDER = 1.3;
    private static final double DEFAULT_RADIUS = 600;
    private static final int LOWEST_ABOVE_RUNWAY = 40;
    public static final float NOTE_LOW = 0.6F;
    public static final float NOTE_HIGH = 1.8F;
    private static final float THUD_PITCH = 0.6F;
    static final float NOTE_VOLUME = 0.5F;
    private static final float WHOOSH_VOLUME = 0.5F;
    private static final float THUD_VOLUME = 0.8F;
    private static final Channel[] ENGINES = {Channel.ENGINE_1, Channel.ENGINE_2, Channel.ENGINE_3, Channel.ENGINE_4};
    private static final int JET_STEADY = 1;
    private static final double ENGINE_HOLD = 0.75;
    private static final int NO_LEVERS = -1;

    private Map<Channel, List<BlockPos>> relays = new EnumMap<>(Channel.class);
    private final Map<Channel, Integer> jetSignals = new EnumMap<>(Channel.class);
    private final Map<Channel, Integer> engineTotals = new EnumMap<>(Channel.class);
    private final EngineSpool spool = new EngineSpool();
    private boolean engineWinding;
    private final LandingAssist landingAssist = new LandingAssist();
    private double handPitch = Double.NaN;
    private List<BlockPos> controls = List.of();
    @Nullable
    private BlockPos frameFrom;
    @Nullable
    private BlockPos frameTo;
    private boolean linksChecked;
    @Nullable
    private BlockPos gearLever;
    private boolean gearRaised;
    private long gearWaitUntil;
    @Nullable
    private BlockPos assembler;
    @Nullable
    private Settings flyOnceAboard;
    private long assemblingSince = Long.MIN_VALUE;
    @Nullable
    private UUID flyOnceAboardFor;
    @Nullable
    private BlockPos flyOnceAboardSeat;
    Phase phase = Phase.OFF;
    Lateral lateral = Lateral.HEADING;
    double targetHeading;
    double targetAltitude;
    double targetSpeed;
    double runwayAltitude;
    private double runwayHeading;
    double orbitX;
    double orbitZ;
    double orbitRadius = DEFAULT_RADIUS;
    CircleSize circle = CircleSize.TIGHT;
    private double thrustTrim = CRUISE_THRUST;
    private final ClimbHold climbHold = new ClimbHold();
    private double lastPitch;
    private double lastRoll;
    private double lastSpeed;
    private double lastClimb;
    private double lastHeading;
    private int slowTicks;
    private double speedCommand;
    private boolean climbingOut;
    private boolean primed;
    int wheelsBelow;
    private boolean governing;
    private boolean heldOnBrake;
    private boolean awaitingClearance;
    private boolean flown;
    private int unattended;
    final Airtime airtime = new Airtime();
    private final Callouts callouts = new Callouts(airtime);
    final CabinAnnouncements announcements = new CabinAnnouncements(airtime, callouts);
    private final AtcRadio atc = new AtcRadio(airtime, callouts);
    private final Turbulence turbulence = new Turbulence();
    private final AirPockets airPockets = new AirPockets();
    final LightningStrikes lightning = new LightningStrikes();
    private final Impacts impacts = new Impacts();
    private final Stowing stowing = new Stowing();
    private final Hop hop = new Hop();
    private final ControlSurfaces surfaces = new ControlSurfaces();
    private boolean stuck;
    boolean landAtPin;
    private final PinLanding pinLanding = new PinLanding();
    private Livery livery = Livery.SILVER;
    private Livery repaintedFrom = Livery.SILVER;
    private long repaintStart = -1;
    private CraftFlight flight = Craft.AIRLINER.flight(airtime);
    private boolean keptLoaded;
    @Nullable
    private Boolean keptUnderWay;

    public AutopilotBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.AUTOPILOT_ENTITY.get(), pos, state);
    }

    public void configure(Map<Channel, List<BlockPos>> relays, List<BlockPos> controls, int wheelsBelow) {
        this.wheelsBelow = wheelsBelow;
        this.relays = new EnumMap<>(Channel.class);
        this.relays.putAll(relays);
        this.controls = List.copyOf(controls);
        linksChecked = true;
        setChanged();
    }

    public <T extends CraftFlight> T wire(Class<T> kind, int wheelsBelow) {
        T wired = kind.cast(Craft.flying(kind).flight(airtime));
        flight = wired;
        this.wheelsBelow = wheelsBelow;
        linksChecked = true;
        changed();
        return wired;
    }

    @Nullable
    public <T extends CraftFlight> T flight(Class<T> kind) {
        return kind.isInstance(flight) ? kind.cast(flight) : null;
    }

    private Component unwired() {
        return Component.translatable(flight.unwiredKey());
    }

    public Craft craft() {
        return flight.craft();
    }

    public Holder<SoundEvent> says(Holder<SoundEvent> announcement) {
        return flight.says(announcement);
    }

    @Nullable
    public SpaceWeather spaceWeather() {
        return flight.spaceWeather();
    }

    public Livery livery() {
        return livery;
    }

    public Livery repaintedFrom() {
        return repaintedFrom;
    }

    public long repaintStart() {
        return repaintStart;
    }

    private boolean repainting() {
        return repaintStart >= 0 && level != null && level.getGameTime() - repaintStart < Livery.REPAINT_TICKS;
    }

    public void paint(Livery to) {
        livery = to;
        repaintedFrom = to;
        repaintStart = -1;
        changed();
    }

    public void repaint(Livery to) {
        if (level == null || to == livery && !repainting()) {
            return;
        }
        repaintedFrom = livery;
        livery = to;
        repaintStart = level.getGameTime();
        changed();
    }

    public static List<AutopilotBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public void wireGear(@Nullable BlockPos lever) {
        gearLever = lever;
        setChanged();
    }

    public void wireAssembler(@Nullable BlockPos at) {
        assembler = at;
        setChanged();
    }

    public void frame(BlockPos from, BlockPos to) {
        frameFrom = from;
        frameTo = to;
        setChanged();
    }

    public void wireSurfaces(Map<Channel, List<BlockPos>> blocks, List<ControlSurfaces.Panel> panels) {
        surfaces.wire(blocks, panels);
        changed();
    }

    public ControlSurfaces surfaces() {
        return surfaces;
    }

    public static boolean framing(Level level, BlockPos pos) {
        for (AutopilotBlockEntity autopilot : LOADED.in(level)) {
            BoundingBox frame = autopilot.frame();
            if (frame != null && frame.isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public static AutopilotBlockEntity shipOf(BlockEntity blockEntity) {
        Level level = blockEntity.getLevel();
        if (level == null) {
            return null;
        }
        for (AutopilotBlockEntity autopilot : LOADED.in(level)) {
            BoundingBox frame = autopilot.frame();
            if ((frame != null && frame.isInside(blockEntity.getBlockPos())) || SableFlight.sameAirliner(autopilot, blockEntity)) {
                return autopilot;
            }
        }
        return null;
    }

    @Nullable
    public BoundingBox frame() {
        return built() ? BoundingBox.fromCorners(worldPosition.offset(frameFrom), worldPosition.offset(frameTo)) : null;
    }

    public Phase phase() {
        return phase;
    }

    public boolean built() {
        return frameFrom != null && frameTo != null;
    }

    public Lateral lateral() {
        return lateral;
    }

    public boolean landAtPin() {
        return landAtPin;
    }

    public boolean noGroundAtPin() {
        return flight.noGroundAtPin();
    }

    public double targetHeading() {
        return targetHeading;
    }

    public double targetAltitude() {
        return targetAltitude;
    }

    public double targetSpeed() {
        return targetSpeed;
    }

    public double runwayAltitude() {
        return runwayAltitude;
    }

    public double orbitX() {
        return orbitX;
    }

    public double orbitZ() {
        return orbitZ;
    }

    public double orbitRadius() {
        return orbitRadius;
    }

    public CircleSize circle() {
        return circle;
    }

    public boolean stuck() {
        return stuck;
    }

    @Nullable
    public Runway runway() {
        return pinLanding.runway();
    }

    public boolean canBeWorkedBy(Player player) {
        return !player.isSpectator() && Container.stillValidBlockEntity(this, player);
    }

    public boolean enginesRunning() {
        return level != null && Stream.of(ENGINES).anyMatch(this::running);
    }

    private boolean running(Channel engine) {
        List<BlockPos> offsets = relays.getOrDefault(engine, List.of());
        if (offsets.isEmpty()) {
            return false;
        }
        BlockState relay = level.getBlockState(worldPosition.offset(offsets.get(0)));
        return relay.hasProperty(ThrustRelayBlock.POWER) && relay.getValue(ThrustRelayBlock.POWER) > 0;
    }

    @Nullable
    public static AutopilotBlockEntity zeppelinFraming(Level level, BlockPos pos) {
        return framedBy(level, pos, Craft.ZEPPELIN);
    }

    @Nullable
    public static AutopilotBlockEntity framedBy(Level level, BlockPos pos, Craft craft) {
        for (AutopilotBlockEntity autopilot : LOADED.in(level)) {
            BoundingBox frame = autopilot.craft() == craft ? autopilot.frame() : null;
            if (frame != null && frame.isInside(pos)) {
                return autopilot;
            }
        }
        return null;
    }

    @Nullable
    public static AutopilotBlockEntity nearest(Level level, BlockPos pos) {
        AutopilotBlockEntity nearest = null;
        for (AutopilotBlockEntity autopilot : LOADED.in(level)) {
            double distance = autopilot.getBlockPos().distSqr(pos);
            if (distance < FLIGHT_DECK * FLIGHT_DECK && (nearest == null || distance < nearest.getBlockPos().distSqr(pos))) {
                nearest = autopilot;
            }
        }
        return nearest;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
    }

    public boolean ask(Announcement announcement) {
        if (level == null || announcements.standing(announcement, level.getGameTime()) != Announcement.Standing.READY) {
            return false;
        }
        announcements.announce(announcement, this);
        return true;
    }

    public Announcement.Standing standing(Announcement announcement) {
        return level == null ? Announcement.Standing.READY : announcements.standing(announcement, level.getGameTime());
    }

    public boolean quiet() {
        return level == null || airtime.free(level.getGameTime()) && !announcements.waiting();
    }

    public void holdFloor(int ticks) {
        if (level != null) {
            airtime.take(level.getGameTime(), ticks);
        }
    }

    @Nullable
    public static AutopilotBlockEntity workedBy(ServerPlayer player, BlockPos pos) {
        Level level = player.level();
        if (!level.isLoaded(pos) || !level.getBlockState(pos).is(SkylinersRegistry.AUTOPILOT.get())) {
            return null;
        }
        return level.getBlockEntity(pos) instanceof AutopilotBlockEntity autopilot && autopilot.canBeWorkedBy(player) ? autopilot : null;
    }

    @Nullable
    public Component assembleToFly(ServerPlayer player, Settings settings) {
        if (!(level instanceof ServerLevel server) || SableFlight.read(this, nose()) != null) {
            return null;
        }
        if (assembling()) {
            return Component.translatable("message.skyliners.autopilot.still_assembling");
        }
        if (flight.assembledThroughSable()) {
            return assembleZeppelin(server, player, settings);
        }
        BlockPos at = assemblerAt(server);
        if (at == null) {
            return Component.translatable("message.skyliners.autopilot.not_assembled");
        }
        assemblingSince = server.getGameTime();
        flyOnceAboard = settings;
        flyOnceAboardFor = player.getUUID();
        BlockPos seat = PilotSeatBlock.seatOf(player);
        flyOnceAboardSeat = seat == null ? null : seat.subtract(worldPosition);
        setChanged();
        Component failed = assembleWith(server, at, player);
        if (failed == null) {
            return Component.translatable(flight.assemblingKey());
        }
        flyOnceAboard = null;
        flyOnceAboardFor = null;
        flyOnceAboardSeat = null;
        setChanged();
        return Component.translatable("message.skyliners.autopilot.assembly_failed", failed);
    }

    private Component assembleZeppelin(ServerLevel server, ServerPlayer player, Settings settings) {
        BoundingBox frame = frame();
        if (frame == null || !SableFlight.installed()) {
            return Component.translatable("message.skyliners.autopilot.not_assembled");
        }
        if (!flight.wired()) {
            return unwired();
        }
        assemblingSince = server.getGameTime();
        flyOnceAboard = settings;
        flyOnceAboardFor = player.getUUID();
        flyOnceAboardSeat = null;
        setChanged();
        if (assembleThroughSable(server)) {
            return Component.translatable(flight.assemblingKey());
        }
        flyOnceAboard = null;
        flyOnceAboardFor = null;
        setChanged();
        return Component.translatable("message.skyliners.autopilot.not_assembled");
    }

    private boolean assembleThroughSable(ServerLevel server) {
        BoundingBox frame = frame();
        return frame != null && SableFlight.installed()
            && SableFlight.assemble(server, worldPosition, ZeppelinAssembly.blocks(server, worldPosition, frame), frame);
    }

    public boolean startAssembly(ServerPlayer player) {
        if (!(level instanceof ServerLevel server) || SableFlight.read(this, nose()) != null || assembling()) {
            return false;
        }
        if (flight.assembledThroughSable()) {
            return assembleThroughSable(server);
        }
        BlockPos at = assemblerAt(server);
        return at != null && assembleWith(server, at, player) == null;
    }

    @Nullable
    private Component assembleWith(ServerLevel server, BlockPos assembler, ServerPlayer player) {
        Component failed = PhysicsAssembler.assemble(server, assembler, player);
        if (failed == null) {
            AirframeGlue.sweep(server, assembler, worldPosition);
        }
        return failed;
    }

    public boolean assembling() {
        return flyOnceAboard != null && level != null && level.getGameTime() - assemblingSince < ASSEMBLY_WAIT;
    }

    @Nullable
    private BlockPos assemblerAt(ServerLevel level) {
        if (assembler != null && PhysicsAssembler.is(level.getBlockState(worldPosition.offset(assembler)))) {
            return worldPosition.offset(assembler);
        }
        BlockPos from = worldPosition.offset(-ASSEMBLER_SEARCH, -ASSEMBLER_SEARCH, -ASSEMBLER_SEARCH);
        BlockPos to = worldPosition.offset(ASSEMBLER_SEARCH, ASSEMBLER_SEARCH, ASSEMBLER_SEARCH);
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            if (level.isLoaded(at) && PhysicsAssembler.is(level.getBlockState(at))) {
                assembler = at.subtract(worldPosition);
                setChanged();
                return at.immutable();
            }
        }
        return null;
    }

    private void flyOnceAboard(ServerLevel level) {
        Settings settings = flyOnceAboard;
        UUID askedBy = flyOnceAboardFor;
        BlockPos seat = flyOnceAboardSeat;
        flyOnceAboard = null;
        flyOnceAboardFor = null;
        flyOnceAboardSeat = null;
        setChanged();
        ServerPlayer asker = askedBy != null && level.getPlayerByUUID(askedBy) instanceof ServerPlayer found ? found : null;
        if (asker != null && seat != null) {
            PilotSeatBlock.sitIn(level, worldPosition.offset(seat), asker);
        }
        Component said = set(SetAutopilot.Action.FLY, settings);
        Set<ServerPlayer> told = new HashSet<>(Aboard.players(this));
        if (asker != null) {
            told.add(asker);
        }
        for (ServerPlayer player : told) {
            player.displayClientMessage(said, false);
        }
        level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6F, 1.4F);
    }

    public void press(Button button, double along, ServerPlayer player) {
        if (level == null) {
            return;
        }
        if (phase == Phase.OFF) {
            if (button == Button.ENGAGE) {
                openScreen(player);
            } else {
                thud();
            }
            return;
        }
        if (button == Button.ENGAGE) {
            player.displayClientMessage(set(SetAutopilot.Action.OFF, flying()), true);
            return;
        }
        SableFlight.State state = SableFlight.read(this, nose());
        if (state == null) {
            thud();
            return;
        }
        Settings touched = touched(button, along, flying(), state.heading());
        if (landingNow() && button != Button.ALTITUDE) {
            thud();
            player.displayClientMessage(Component.translatable("message.skyliners.autopilot.coming_in"), true);
            return;
        }
        if (refusal() != null) {
            thud();
        } else if (button == Button.SPEED || button == Button.ALTITUDE) {
            float note = Mth.lerp((float) Mth.clamp(along, 0, 1), NOTE_LOW, NOTE_HIGH);
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, NOTE_VOLUME, note);
        } else {
            level.playSound(null, worldPosition, SkylinersRegistry.PAPER_PLANE_WHOOSH.get(), SoundSource.BLOCKS, WHOOSH_VOLUME, 1.0F);
        }
        player.displayClientMessage(set(SetAutopilot.Action.FLY, touched), true);
    }

    void thud() {
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, THUD_VOLUME, THUD_PITCH);
        }
    }

    private Settings touched(Button button, double along, Settings now, double heading) {
        return switch (button) {
            case SPEED -> now.withSpeed(touchedSpeed(along));
            case ALTITUDE -> now.withAltitude(touchedAltitude(along, runwayAltitude, ceiling(level)));
            case HEADING -> now.withHeading(touchedBearing(bearing(heading), along));
            case STRAIGHT -> now.withHeading(bearing(heading));
            case TIGHT_LEFT, GENTLE_LEFT, GENTLE_RIGHT, TIGHT_RIGHT -> now.withCircle(button.way, button.size);
            case ENGAGE -> now;
        };
    }

    public static int touchedSpeed(double along) {
        return step(Mth.lerp(along, MIN_SPEED, MAX_SPEED), SPEED_STEP);
    }

    public static int touchedAltitude(double along, double runway, double highest) {
        double lowest = lowestAltitude(runway);
        int stepped = step(Mth.lerp(along, lowest, highest), ALTITUDE_STEP);
        return Mth.clamp(stepped, Mth.ceil(lowest), Mth.floor(Math.max(lowest, highest)));
    }

    public static int touchedBearing(int bearing, double along) {
        return Math.floorMod(step(bearing + along, HEADING_STEP), 360);
    }

    private static int step(double value, int step) {
        return (int) Math.round(value / step) * step;
    }

    private Settings flying() {
        SableFlight.State state = SableFlight.read(this, nose());
        double heading = lateral == Lateral.HEADING || state == null ? targetHeading : state.heading();
        return new Settings((int) Math.round(targetSpeed), (int) Math.round(targetAltitude), bearing(heading), lateral, circle,
            BlockPos.containing(orbitX, 0, orbitZ), landAtPin);
    }

    public Settings offered() {
        return level == null ? flying() : offered(offeredPlan(level, SableFlight.read(this, nose())));
    }

    private Plan offeredPlan(Level level, @Nullable SableFlight.State state) {
        if (phase == Phase.OFF) {
            return plan(level, state);
        }
        double heading = lateral == Lateral.HEADING || state == null ? targetHeading : state.heading();
        return new Plan(phase, runwayAltitude, targetAltitude, targetSpeed, heading);
    }

    Settings offered(Plan plan) {
        return new Settings((int) Math.round(plan.speed()), (int) Math.round(plan.altitude()), bearing(plan.heading()),
            phase != Phase.OFF ? lateral : Lateral.HEADING, circle, BlockPos.containing(orbitX, 0, orbitZ), landAtPin);
    }

    public void openScreen(ServerPlayer player) {
        if (level == null) {
            return;
        }
        SableFlight.State state = SableFlight.read(this, nose());
        Plan plan = offeredPlan(level, state);
        Settings settings = offered(plan);
        double floor = lowestAltitude(plan.runway());
        boolean assembles = state == null
            && (flight.assembledThroughSable() ? built() && SableFlight.installed() && flight.wired()
                : level instanceof ServerLevel server && assemblerAt(server) != null);
        double gravity = state != null ? state.gravity() : SableFlight.gravity(level, Vec3.atCenterOf(worldPosition));
        OpenAutopilotScreen.Limits limits = new OpenAutopilotScreen.Limits(Mth.ceil(floor), Mth.floor(Math.max(floor, ceiling(level))),
            craft().minSpeed, craft().maxSpeed, craft().amberFrom, craft().redFrom);
        PacketDistributor.sendToPlayer(player, new OpenAutopilotScreen(worldPosition, settings, plan.phase() == Phase.TAKEOFF, assembles, limits,
            (float) gravity));
    }

    public Component set(SetAutopilot.Action action, Settings settings) {
        SableFlight.State state = SableFlight.read(this, nose());
        if (action == SetAutopilot.Action.OFF && state != null && level != null && phase != Phase.OFF && radioAltitude(level, state) > AIRBORNE) {
            Component downFirst = flight.offInTheAir(this, state);
            if (downFirst != null) {
                return downFirst;
            }
        }
        if (action == SetAutopilot.Action.OFF) {
            if (phase != Phase.OFF) {
                disengage();
            }
            return Component.translatable(flight.offKey());
        }
        if (state == null || level == null) {
            return Component.translatable("message.skyliners.autopilot.not_assembled");
        }
        if (action == SetAutopilot.Action.LAND) {
            return land(level, state);
        }
        Component refused = refusal();
        if (refused != null) {
            return refused;
        }
        boolean goingAround = landingNow();
        if (goingAround) {
            goAround(level);
        }
        boolean engaging = phase == Phase.OFF;
        if (engaging && !flight.wired()) {
            return unwired();
        }
        if (engaging) {
            engage(level, state);
            if (phase == Phase.TAKEOFF && flight.assembledThroughSable()) {
                announcements.announce(Announcement.TAKEOFF, this);
            } else if (phase == Phase.TAKEOFF) {
                if (level instanceof ServerLevel server) {
                    stowing.start(server, worldPosition);
                    gearWaitUntil = server.getGameTime() + GEAR_WAIT;
                }
                awaitingClearance = atc.requestTakeOff(level.getGameTime());
                if (!awaitingClearance) {
                    announcements.announce(Announcement.TAKEOFF, this);
                }
            }
        }
        pinLanding.abandon();
        landAtPin = settings.landAtPin();
        targetSpeed = Mth.clamp(unlessSame(targetSpeed, settings.speed()), craft().minSpeed, craft().maxSpeed);
        double floor = lowestAltitude(runwayAltitude);
        targetAltitude = Mth.clamp(unlessSame(targetAltitude, settings.altitude()), floor, Math.max(floor, ceiling(level)));
        circle = settings.circle();
        double radius = circle.radius(targetSpeed, state.gravity());
        boolean resized = Math.abs(radius - orbitRadius) >= 1;
        orbitRadius = radius;
        int bearing = Math.floorMod(settings.heading(), 360);
        if (settings.lateral() == Lateral.HEADING) {
            if (lateral != Lateral.HEADING || bearing != bearing(targetHeading)) {
                targetHeading = Mth.wrapDegrees(bearing + 180.0);
            }
            lateral = Lateral.HEADING;
        } else if (settings.lateral() == Lateral.DESTINATION) {
            orbitX = settings.destination().getX() + 0.5;
            orbitZ = settings.destination().getZ() + 0.5;
            lateral = Lateral.DESTINATION;
        } else if (settings.lateral() != lateral || resized) {
            startOrbit(state, settings.lateral());
        }
        changed();
        String said = goingAround ? "go_around" : !engaging ? "set" : phase == Phase.TAKEOFF ? "engaged" : "holding";
        return Component.translatable("message.skyliners.autopilot." + said, Math.round(targetAltitude), Math.round(targetSpeed), modeSaid());
    }

    private Component modeSaid() {
        Component own = flight.modeSaid(this);
        if (own != null) {
            return own;
        }
        if (lateral == Lateral.HEADING) {
            return Component.translatable("message.skyliners.autopilot.mode.heading", compass(targetHeading));
        }
        if (lateral == Lateral.DESTINATION && landAtPin) {
            return Component.translatable("message.skyliners.autopilot.mode.destination_land");
        }
        return Component.translatable("message.skyliners.autopilot.mode." + lateral.name().toLowerCase(Locale.ROOT), Math.round(orbitRadius));
    }

    @Nullable
    private Component refusal() {
        if (phase == Phase.ROLLOUT) {
            return Component.translatable("message.skyliners.autopilot.rolling_out");
        }
        return null;
    }

    private boolean landingNow() {
        return comingIn() || flight.landing(phase);
    }

    void goAround(Level level) {
        callOffLanding();
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, NOTE_VOLUME, NOTE_HIGH);
    }

    void callOffLanding() {
        announcements.letGo(Announcement.LANDING);
        climbHold.forgetSink();
        phase = Phase.CLIMB;
        flight.goAround();
    }

    public boolean comingIn() {
        return phase == Phase.LAND || pinLanding.onFinal();
    }

    private Component land(Level level, SableFlight.State state) {
        double radio = radioAltitude(level, state);
        if (radio <= AIRBORNE) {
            return Component.translatable("message.skyliners.autopilot.on_ground");
        }
        if (comingIn()) {
            return Component.translatable("message.skyliners.autopilot.coming_in");
        }
        if (phase == Phase.OFF) {
            engage(level, state);
        }
        Component own = flight.comeDown(this, state);
        if (own != null) {
            return own;
        }
        if (phase != Phase.LAND && level instanceof ServerLevel serverLevel) {
            atc.approach(serverLevel, this, state, radio);
            announcements.announce(Announcement.LANDING, this);
        }
        phase = Phase.LAND;
        lateral = Lateral.HEADING;
        pinLanding.abandon();
        targetHeading = state.heading();
        targetSpeed = approachSpeed();
        changed();
        return Component.translatable("message.skyliners.autopilot.landing", compass(targetHeading));
    }

    static double approachSpeed() {
        return Mth.clamp(SkylinersConfig.AUTOPILOT_ROTATE_SPEED.get() * APPROACH_MARGIN, MIN_SPEED, MAX_SPEED);
    }

    @Nullable
    public Component unstick() {
        SableFlight.State state = SableFlight.read(this, nose());
        if (state == null || !(level instanceof ServerLevel serverLevel)) {
            return Component.translatable("message.skyliners.autopilot.not_assembled");
        }
        boolean held = hop.asked(serverLevel.getGameTime());
        if (hop.firing()) {
            hop.keep();
            return null;
        }
        Hop.Hold hold = hop.hold(stance(serverLevel, state), held);
        if (hold == Hop.Hold.NONE) {
            hop.start(serverLevel, worldPosition, state);
            offerHop(false);
        }
        return Component.translatable(hold.message());
    }

    private static double unlessSame(double target, int setting) {
        return Math.round(target) == setting ? target : setting;
    }

    private void engage(Level level, SableFlight.State state) {
        Plan plan = plan(level, state);
        phase = plan.phase();
        runwayAltitude = plan.runway();
        targetAltitude = plan.altitude();
        targetSpeed = plan.speed();
        targetHeading = plan.heading();
        runwayHeading = plan.heading();
        lateral = Lateral.HEADING;
        if (phase == Phase.CRUISE) {
            climbHold.trim = Mth.clamp(state.pitch(), MIN_PITCH, MAX_PITCH);
        }
        thrustTrim = CRUISE_THRUST;
        climbHold.pitchHold = 0;
        handPitch = Double.NaN;
        climbingOut = phase == Phase.TAKEOFF;
        flight.engage(this, state);
        gearRaised = false;
        lastPitch = state.pitch();
        lastRoll = state.roll();
        lastSpeed = state.airspeed();
        lastClimb = state.velocity().y;
        lastHeading = state.heading();
        speedCommand = state.airspeed();
        slowTicks = 0;
        primed = true;
    }

    Plan plan(Level level, @Nullable SableFlight.State state) {
        if (state != null) {
            double radio = radioAltitude(level, state);
            if (radio > AIRBORNE) {
                return new Plan(Phase.CRUISE, state.position().y - radio, Math.round(state.position().y),
                    Math.round(Mth.clamp(state.airspeed(), craft().minSpeed, craft().maxSpeed)), state.heading());
            }
        }
        double runway = state != null ? state.position().y : Vec3.atCenterOf(worldPosition).y;
        double heading = state != null ? state.heading() : nose().toYRot();
        Craft craft = flight.craft();
        double cruise = Mth.clamp(flight.cruise(), craft.minSpeed, craft.maxSpeed);
        return new Plan(Phase.TAKEOFF, runway, Math.min(runway + flight.climb(), ceiling(level)), cruise,
            heading);
    }

    public static double lowestAltitude(double runway) {
        return runway + LOWEST_ABOVE_RUNWAY;
    }

    private void startOrbit(SableFlight.State state, Lateral orbit) {
        double side = orbit == Lateral.ORBIT_RIGHT ? 1 : -1;
        Vec3 forward = new Vec3(state.nose().x, 0, state.nose().z).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        orbitX = state.position().x + right.x * side * orbitRadius;
        orbitZ = state.position().z + right.z * side * orbitRadius;
        lateral = orbit;
    }

    Direction nose() {
        return getBlockState().getValue(AutopilotBlock.FACING);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AutopilotBlockEntity autopilot) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        autopilot.announcements.tick(autopilot);
        SableFlight.State flight = SableFlight.read(autopilot, autopilot.nose());
        autopilot.impacts.tick(serverLevel, autopilot);
        if (flight == null) {
            if (autopilot.phase != Phase.OFF) {
                autopilot.disengage();
            }
            Decompression.stop(autopilot);
            if (autopilot.hop.stop()) {
                autopilot.setJets(serverLevel, 0, 0);
            }
            autopilot.offerHop(false);
            autopilot.surfaces.rest(serverLevel, pos);
            autopilot.showSurfaces(serverLevel);
            return;
        }
        if (autopilot.flyOnceAboard != null) {
            autopilot.flyOnceAboard(serverLevel);
        }
        autopilot.flight.tick(serverLevel, autopilot, flight);
    }

    void airlinerTick(ServerLevel level, SableFlight.State flight) {
        engineWinding = spool.takeWinding();
        callouts.watch(level, flight, wheelsBelow, () -> Aboard.players(this));
        double radio = radioAltitude(level, flight);
        turbulence.tick(level, this, flight.position(), radio, flight.airspeed());
        airPockets.tick(level, this, flight.position(), radio, flight.airspeed());
        lightning.tick(level, this, flight.position(), radio);
        Decompression.tick(level, this, nose(), flight, radio);
        VillageSpotter.tick(level, this, flight.position());
        boolean clear = radio + flight.apex() - flight.position().y > AIRBORNE;
        boolean landing = phase == Phase.LAND || phase == Phase.ROLLOUT;
        keepLoadedUnderWay(level, (clear || landing) && flight.velocity().length() >= STOPPED);
        hop.tick(flight, level.getGameTime());
        Hop.Hold hold = hop.watch(stance(level, flight));
        offerHop(hold == Hop.Hold.NONE || hold == Hop.Hold.FIRING);
        watchUnattended(level, flight, radio);
        if (flyingToLand()) {
            followPin(level, flight, radio);
        }
        if (phase != Phase.OFF) {
            fly(level, flight);
        } else {
            protect(level, flight);
        }
        watchArrival(flight, clear);
        atc.tick(level, this, flight, radio, phase);
        showSurfaces(level);
    }

    void keepLoaded(ServerLevel level, SableFlight.State flight, double radio) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), ABOARD_LOOK) != 0) {
            return;
        }
        boolean onTheGround = radio + flight.apex() - flight.position().y <= AIRBORNE;
        if (phase == Phase.OFF && onTheGround && ParkedShips.letGo(level, this)) {
            keptLoaded = false;
        } else if (!keptLoaded) {
            ParkedShips.back(level, this);
            keptLoaded = SableFlight.keepLoaded(this, true);
        }
    }

    private void keepLoadedUnderWay(ServerLevel level, boolean underWay) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), ABOARD_LOOK) != 0 || keptUnderWay != null && keptUnderWay == underWay) {
            return;
        }
        keptUnderWay = underWay;
        SableFlight.keepLoaded(this, underWay);
    }

    public void removed() {
        if (level instanceof ServerLevel server) {
            ParkedShips.back(server, this);
        }
        SableFlight.keepLoaded(this, false);
        keptLoaded = false;
    }

    private void showSurfaces(ServerLevel level) {
        if (surfaces.showMoved(level.getGameTime())) {
            changed();
        }
    }

    void watchUnattended(ServerLevel level, SableFlight.State flight, double radio) {
        if (radio <= AIRBORNE || phase == Phase.LAND || phase == Phase.ROLLOUT || pinLanding.runway() != null) {
            unattended = 0;
            return;
        }
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), ABOARD_LOOK) != 0) {
            return;
        }
        unattended = Aboard.players(this).isEmpty() ? unattended + ABOARD_LOOK : 0;
        if (unattended >= UNATTENDED || unattended >= UNATTENDED_FAR_OFF && ParkedShips.nobodyNear(level, this)) {
            unattended = 0;
            land(level, flight);
        }
    }

    void watchArrival(SableFlight.State flight, boolean airborne) {
        if (airborne) {
            flown = true;
        } else if (flown && flight.velocity().length() < STOPPED) {
            arrive();
        }
    }

    private boolean flyingToLand() {
        boolean flying = phase == Phase.CLIMB || phase == Phase.DESCENT || phase == Phase.CRUISE;
        return flying && landAtPin && lateral == Lateral.DESTINATION && !climbingOut;
    }

    private boolean guided() {
        return flyingToLand() || pinLanding.landing() && (phase == Phase.LAND || phase == Phase.ROLLOUT);
    }

    private double wheels(SableFlight.State state) {
        return state.position().y - 0.5 - wheelsBelow;
    }

    private void followPin(ServerLevel level, SableFlight.State state, double radio) {
        pinLanding.aim(Mth.floor(orbitX), Mth.floor(orbitZ), orbitRadius);
        PinLanding.Event event = pinLanding.tick(level, worldPosition, nose(), state, radio, wheels(state), approachSpeed());
        switch (event) {
            case FOUND -> foundRunway(level, state);
            case NOWHERE -> tell(level, state.position(), Component.translatable("message.skyliners.autopilot.pin.nowhere"));
            case FINAL -> turnFinal(level, state, radio);
            case FLARE -> flare();
            case MISSED -> goAroundAgain(level, state, radio);
            case NONE -> {
            }
        }
    }

    private void foundRunway(ServerLevel level, SableFlight.State state) {
        Runway runway = pinLanding.runway();
        if (runway == null) {
            return;
        }
        targetSpeed = approachSpeed();
        long fromPin = Math.round(Math.hypot(runway.x() - orbitX, runway.z() - orbitZ));
        tell(level, state.position(), Component.translatable("message.skyliners.autopilot.pin.found", fromPin, compass(runway.heading())));
        changed();
    }

    private void turnFinal(ServerLevel level, SableFlight.State state, double radio) {
        Runway runway = pinLanding.runway();
        if (runway != null) {
            targetHeading = runway.heading();
        }
        atc.approach(level, this, state, radio);
        announcements.announce(Announcement.LANDING, this);
        changed();
    }

    private void flare() {
        phase = Phase.LAND;
        changed();
    }

    private void goAroundAgain(ServerLevel level, SableFlight.State state, double radio) {
        atc.goAround(level, this, state, radio);
        tell(level, state.position(), Component.translatable("message.skyliners.autopilot.pin.go_around"));
        changed();
    }

    private void arrive() {
        flown = false;
        announcements.announce(Announcement.ARRIVAL, this);
        if (level instanceof ServerLevel server) {
            ARRIVALS.forEach(arrival -> arrival.accept(server, this));
        }
    }

    public static void whenArrived(BiConsumer<ServerLevel, AutopilotBlockEntity> arrival) {
        ARRIVALS.add(arrival);
    }

    private void protect(ServerLevel level, SableFlight.State state) {
        double pitch = state.pitch();
        double roll = state.roll();
        if (!primed) {
            lastPitch = pitch;
            lastRoll = roll;
            primed = true;
        }
        double pitchRate = (pitch - lastPitch) * 20;
        double rollRate = Mth.wrapDegrees(roll - lastRoll) * 20;
        lastPitch = pitch;
        lastRoll = roll;
        double radio = radioAltitude(level, state);
        double climb = state.velocity().y;
        boolean assisting = landingAssist.wanted(radio, leverSignal(level), state.airspeed(), climb);
        if (assisting) {
            handPitch = Double.NaN;
            assistLanding(level, state, radio, pitchRate, rollRate);
        } else {
            letGoOfLanding(level, radio);
            holdByHand(level, state, radio, pitchRate, rollRate);
        }

        double apex = state.apex();
        if (apex > highestAltitude(level)) {
            if (!governing) {
                governing = true;
                setChanged();
            }
            for (Channel engine : ENGINES) {
                drive(level, engine, 0);
            }
        } else if (governing && apex < highestAltitude(level) - CEILING_MARGIN) {
            governing = false;
            resyncControls(level);
            setChanged();
        }
        if (!assisting) {
            holdOnBrake(level, radio);
        }
        if (!governing && !heldOnBrake && !assisting) {
            followLevers(level, state.airspeed());
        }
    }

    private void letGoOfLanding(ServerLevel level, double radio) {
        if (landingAssist.on() && radio > Callouts.ON_GROUND) {
            level.playSound(null, worldPosition, SkylinersRegistry.AUTOPILOT_OFF.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        landingAssist.letGo();
    }

    private void holdByHand(ServerLevel level, SableFlight.State state, double radio, double pitchRate,
                            double rollRate) {
        double pitchCommand = 0;
        double rollCommand = 0;
        if (radio > AIRBORNE) {
            double pitch = state.pitch();
            double roll = state.roll();
            double climb = state.velocity().y;
            double rotate = SkylinersConfig.AUTOPILOT_ROTATE_SPEED.get();
            if (state.airspeed() < HAND_LET_GO_BELOW * rotate) {
                handPitch = Double.NaN;
            } else if (Double.isNaN(handPitch) && state.airspeed() >= HAND_HELD_FROM * rotate) {
                handPitch = Mth.clamp(pitch, HAND_PITCH_LOWEST, HAND_PITCH_HIGHEST);
                lastClimb = climb;
            }
            double climbRate = (climb - lastClimb) * 20;
            lastClimb = climb;
            double ceiling = state.apex() > highestAltitude(level) ? 0 : PROTECT_CLIMB;
            double rollBack = Mth.clamp(roll, -PROTECT_BANK, PROTECT_BANK) - roll;
            if (Double.isNaN(handPitch)) {
                pitchCommand = ClimbHold.pitchBack(Mth.clamp(pitch, -PROTECT_DIVE, ceiling) - pitch, pitchRate);
            } else {
                double held = Mth.clamp(ClimbHold.steadied(handPitch, climbRate), -PROTECT_DIVE, ceiling);
                pitchCommand = climbHold.pitchPush(held, pitch, pitchRate, false);
            }
            rollCommand = ClimbHold.rollPush(rollBack, rollRate);
        } else {
            handPitch = Double.NaN;
        }
        driveJets(level, state, pitchCommand, rollCommand);
    }

    private void assistLanding(ServerLevel level, SableFlight.State state, double radio, double pitchRate,
                               double rollRate) {
        if (!landingAssist.on()) {
            level.playSound(null, worldPosition, SkylinersRegistry.PA_CHIME.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            thrustTrim = CRUISE_THRUST;
        }
        GearLeverBlockEntity gear = gear(level);
        if (gear != null && !gear.down()) {
            gear.lower(level);
        }
        double speed = state.airspeed();
        double climb = state.velocity().y;
        LandingAssist.Steer steer = landingAssist.steer(landingSink(radio), state.pitch(), pitchRate, state.roll(),
            rollRate, climb, MIN_PITCH, ROTATION_PITCH, approach -> holdSpeed(speed, approach));
        driveJets(level, state, steer.pitch(), steer.roll());
        for (Channel engine : ENGINES) {
            driveEngine(level, engine, steer.thrust());
        }
    }

    private void followLevers(ServerLevel level, double speed) {
        double asked = Math.max(0, leverSignal(level));
        double thrust = Math.min(asked, holdSpeed(speed, MAX_SAFE_SPEED));
        for (Channel engine : ENGINES) {
            driveEngine(level, engine, thrust);
        }
    }

    private int leverSignal(ServerLevel level) {
        for (BlockPos offset : controls) {
            BlockState control = level.getBlockState(worldPosition.offset(offset));
            if (control.getBlock() instanceof ThrustLeverBlock) {
                return ThrustLeverBlock.power(control);
            }
        }
        return NO_LEVERS;
    }

    public static boolean spools(Level level, BlockPos lever) {
        for (AutopilotBlockEntity autopilot : LOADED.in(level)) {
            boolean among = autopilot.controls.contains(lever.subtract(autopilot.worldPosition));
            boolean assembled = SableFlight.bodyAt(level, autopilot.worldPosition) != null;
            if (among && assembled && autopilot.flight.followsLevers()) {
                return true;
            }
        }
        return false;
    }

    private void holdOnBrake(ServerLevel level, double radio) {
        if (radio <= AIRBORNE && parkingBrakeSet(level)) {
            heldOnBrake = true;
            for (Channel engine : ENGINES) {
                drive(level, engine, 0);
            }
        } else if (heldOnBrake) {
            heldOnBrake = false;
            if (!governing) {
                resyncControls(level);
            }
        }
    }

    private boolean parkingBrakeSet(ServerLevel level) {
        for (BlockPos offset : controls) {
            BlockState control = level.getBlockState(worldPosition.offset(offset));
            if (control.getBlock() instanceof ParkingBrakeBlock) {
                return control.getValue(ParkingBrakeBlock.SET);
            }
        }
        return false;
    }

    public static double highestAltitude(Level level) {
        return level.getMaxBuildHeight() - CEILING_MARGIN;
    }

    double ceiling(Level level) {
        return flight.ceiling(level, this, highestAltitude(level));
    }

    private void fly(ServerLevel level, SableFlight.State state) {
        double pitch = state.pitch();
        double roll = state.roll();
        double speed = state.airspeed();
        double climb = state.velocity().y;
        if (!primed) {
            lastPitch = pitch;
            lastRoll = roll;
            lastSpeed = speed;
            lastClimb = climb;
            lastHeading = state.heading();
            speedCommand = speed;
            primed = true;
        }
        boolean clearing = holdingForClearance(level.getGameTime());
        boolean holding = stowing.waiting(level) || clearing || phase == Phase.TAKEOFF && waitingForGear(level);
        if (holding) {
            speedCommand = speed;
        } else {
            speedCommand += Mth.clamp(targetSpeed - speedCommand, -MAX_ACCELERATION / 20, MAX_ACCELERATION / 20);
        }
        double pitchRate = (pitch - lastPitch) * 20;
        double rollRate = Mth.wrapDegrees(roll - lastRoll) * 20;
        double climbRate = (climb - lastClimb) * 20;
        double rotateSpeed = SkylinersConfig.AUTOPILOT_ROTATE_SPEED.get();
        Phase was = phase;

        double radio = radioAltitude(level, state);
        double targetPitch;
        double thrust;
        boolean takingOff = phase == Phase.TAKEOFF;
        boolean rollingOut = phase == Phase.ROLLOUT;
        boolean onGround = takingOff || rollingOut;
        if (climbingOut && !takingOff && (radio >= TURN_HEIGHT || phase == Phase.CRUISE)) {
            climbingOut = false;
        }
        double wanted = takingOff || climbingOut ? runwayHeading : targetHeading;
        PinLanding.Guide guide = guided() ? pinLanding.guide(state, radio, wheels(state), targetAltitude, onGround) : null;
        if (guide != null) {
            wanted = guide.heading();
        }
        double bank = 0;
        double wantedTurn = 0;
        double turn = Mth.wrapDegrees(state.heading() - lastHeading) * 20;
        if (takingOff) {
            boolean accelerating = speed - lastSpeed > STILL_ACCELERATING / 20;
            slowTicks = accelerating || holding || speed < 2 ? 0 : slowTicks + 1;
            boolean rotate = !holding && (speed >= rotateSpeed || slowTicks > 40);
            targetPitch = rotate ? ROTATION_PITCH : 0;
            thrust = holding ? 0 : holdSpeed(speed, speedCommand);
            if (radio > AIRBORNE) {
                phase = Phase.CLIMB;
                climbHold.trim = Mth.clamp(pitch, MIN_PITCH, MAX_PITCH);
            }
        } else if (rollingOut) {
            targetPitch = 0;
            thrust = 0;
        } else {
            boolean landing = phase == Phase.LAND;
            boolean onFinal = guide != null && guide.onFinal();
            double heightToGo = (guide != null ? guide.altitude() : targetAltitude) - state.position().y;
            double wantedClimb = wantedClimb(landing, guide, heightToGo, radio, climb);
            double climbError = wantedClimb - climb;
            double maxPitch = landing ? ROTATION_PITCH : MAX_PITCH;
            targetPitch = climbHold.pitchFor(climbError, climbRate, pitch, MIN_PITCH, maxPitch, MAX_PITCH);
            if ((landing || onFinal) && radio > FLARE_HEIGHT) {
                double horizontal = Math.max(1, Math.hypot(state.velocity().x, state.velocity().z));
                double attitude = pitch - Math.toDegrees(Math.atan2(climb, horizontal));
                targetSpeed = Mth.clamp(targetSpeed + APPROACH_SPEED_RATE * (attitude - APPROACH_ATTITUDE),
                    APPROACH_SLOWEST * rotateSpeed, MAX_SPEED);
            }
            thrust = holdSpeed(speed, speedCommand);
            if (onFinal) {
                phase = Phase.DESCENT;
            } else if (!landing) {
                phase = Math.abs(heightToGo) < LEVEL_OFF ? Phase.CRUISE : heightToGo > 0 ? Phase.CLIMB : Phase.DESCENT;
            } else if (radio < Callouts.ON_GROUND) {
                phase = Phase.ROLLOUT;
            }
            if (lateral != Lateral.HEADING && !climbingOut && guide == null) {
                double horizontal = Math.hypot(state.velocity().x, state.velocity().z);
                double gravity = Math.max(1, state.gravity());
                double tightest = horizontal * horizontal / (gravity * Math.tan(Math.toRadians(ORBIT_BANK)));
                double radius = Math.max(orbitRadius, tightest);
                if (approaching(state, radius)) {
                    wanted = approachHeading(state, radius);
                } else {
                    wanted = orbitHeading(state, radius);
                    bank = side() * Math.toDegrees(Math.atan(horizontal * horizontal / (gravity * radius)));
                    wantedTurn = side() * Math.toDegrees(horizontal / radius);
                }
            }
            double maxBank = Mth.clamp(BANK_PER_BLOCK * radio, 0, MAX_BANK);
            bank = Mth.clamp(bank + BANK_GAIN * Mth.wrapDegrees(wanted - state.heading()) - TURN_DAMPING * (turn - wantedTurn), -maxBank, maxBank);
        }

        double pitchCommand = climbHold.pitchPush(targetPitch, pitch, pitchRate, onGround);
        double rollCommand = ClimbHold.rollPush(bank - roll, rollRate);
        boolean rolls = !onGround || radio > 0.5;
        driveJets(level, state, pitchCommand, rolls ? rollCommand : 0);

        drive(level, Channel.BRAKES, rollingOut || holding ? 15 : 0);
        double headingError = Mth.wrapDegrees(wanted - state.heading());
        int steer = onGround ? Mth.clamp((int) Math.round(STEER_GAIN * headingError), -15, 15) : 0;
        drive(level, Channel.STEER_RIGHT, Math.max(0, steer));
        drive(level, Channel.STEER_LEFT, Math.max(0, -steer));

        double split = Mth.clamp(YAW_GAIN * headingError - YAW_DAMPING * (turn - wantedTurn), -YAW_SPLIT, YAW_SPLIT);
        driveEngine(level, Channel.ENGINE_1, thrust - Math.max(0, -split));
        driveEngine(level, Channel.ENGINE_2, thrust - Math.max(0, -split));
        driveEngine(level, Channel.ENGINE_3, thrust - Math.max(0, split));
        driveEngine(level, Channel.ENGINE_4, thrust - Math.max(0, split));

        workGear(level, radio, climb, guide);
        lastPitch = pitch;
        lastRoll = roll;
        lastSpeed = speed;
        lastClimb = climb;
        lastHeading = state.heading();
        if (rollingOut && state.velocity().length() < STOPPED) {
            if (pinLanding.laid()) {
                Aboard.players(this).forEach(FirstFlight.ON_THE_NUMBERS::award);
            }
            park(level);
            disengage();
            tell(level, state.position(), Component.translatable("message.skyliners.autopilot.landed"));
            arrive();
            return;
        }
        if (phase != was) {
            changed();
        } else {
            setChanged();
        }
    }

    private double wantedClimb(boolean landing, @Nullable PinLanding.Guide guide, double heightToGo, double radio, double climb) {
        if (landing) {
            double above = guide != null ? Math.min(radio, guide.aboveRunway()) : radio;
            return -climbHold.easedSink(landingSink(above), climb);
        }
        climbHold.forgetSink();
        if (guide != null && !Double.isNaN(guide.climb())) {
            return guide.climb();
        }
        return Mth.clamp(HEIGHT_GAIN * heightToGo, -MAX_SINK_RATE, MAX_CLIMB_RATE);
    }

    private static double landingSink(double above) {
        if (above > LANDING_SETTLE_HEIGHT) {
            return Mth.clampedMap(above, LANDING_SETTLE_HEIGHT, LANDING_STEEP_HEIGHT, LANDING_SINK_RATE, LANDING_FAST_SINK);
        }
        return Mth.clamp(FLARE_GAIN * above, TOUCHDOWN_SINK, LANDING_SINK_RATE);
    }

    private void workGear(ServerLevel level, double radio, double climb, @Nullable PinLanding.Guide guide) {
        GearLeverBlockEntity gear = gear(level);
        if (gear == null) {
            return;
        }
        boolean comingIn = phase == Phase.LAND || guide != null && guide.onFinal();
        if (comingIn && !gear.down()) {
            gear.lower(level);
        } else if (climbingOut && !gearRaised && radio > GEAR_UP_HEIGHT && climb > 0) {
            gearRaised = gear.raise(level);
        }
    }

    private boolean waitingForGear(ServerLevel level) {
        GearLeverBlockEntity gear = gear(level);
        if (gear == null || gear.locked() || level.getGameTime() >= gearWaitUntil) {
            return false;
        }
        gear.lower(level);
        return true;
    }

    @Nullable
    private GearLeverBlockEntity gear(Level level) {
        return gearLever != null && level.getBlockEntity(worldPosition.offset(gearLever)) instanceof GearLeverBlockEntity gear ? gear : null;
    }

    private boolean holdingForClearance(long now) {
        if (awaitingClearance && !atc.clearing(now)) {
            awaitingClearance = false;
            announcements.announce(Announcement.TAKEOFF, this);
        }
        return awaitingClearance;
    }

    private double side() {
        return lateral == Lateral.ORBIT_LEFT ? -1 : 1;
    }

    private boolean approaching(SableFlight.State state, double radius) {
        return lateral == Lateral.DESTINATION
            && Math.hypot(orbitX - state.position().x, orbitZ - state.position().z) > radius * APPROACH;
    }

    private double approachHeading(SableFlight.State state, double radius) {
        double dx = orbitX - state.position().x;
        double dz = orbitZ - state.position().z;
        double distance = Math.hypot(dx, dz);
        double toMiddle = Math.toDegrees(Math.atan2(-dx, dz));
        return toMiddle - Math.toDegrees(Math.asin(Math.min(1, radius / distance)));
    }

    private double orbitHeading(SableFlight.State state, double radius) {
        double dx = state.position().x - orbitX;
        double dz = state.position().z - orbitZ;
        double distance = Math.max(1, Math.hypot(dx, dz));
        double side = side();
        double outX = dx / distance;
        double outZ = dz / distance;
        double alongX = -outZ * side;
        double alongZ = outX * side;
        double inward = Mth.clamp(ORBIT_CAPTURE * (distance - radius) / radius, -1, 1);
        double x = alongX - outX * inward;
        double z = alongZ - outZ * inward;
        return Math.toDegrees(Math.atan2(-x, z));
    }

    private double holdSpeed(double speed, double target) {
        double error = target - speed;
        double signal = thrustTrim + SPEED_GAIN * error;
        if (signal > 0 && signal < 15 && !engineWinding) {
            thrustTrim = Mth.clamp(thrustTrim + THRUST_TRIM_RATE * Mth.clamp(error, -THRUST_TRIM_LIMIT, THRUST_TRIM_LIMIT), 0, 15);
        }
        return Mth.clamp(signal, 0, 15);
    }

    double radioAltitude(Level level, SableFlight.State state) {
        Vec3 at = state.position();
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        return flight.radio(level, this, at.y - 0.5 - wheelsBelow - ground);
    }

    double gearRadio(Level level, double radio) {
        GearLeverBlockEntity gear = gear(level);
        return gear == null || gear.locked() ? radio : Math.min(radio, gear.lowestWheels(level));
    }

    private void driveJets(ServerLevel level, SableFlight.State state, double pitch, double roll) {
        if (hop.firing()) {
            surfaces.rest(level, worldPosition);
            hopJets(level, state);
            return;
        }
        ControlSurfaces.Jets jets = surfaces.fly(level, worldPosition, nose(), state, pitch, roll, upset(state));
        setJets(level, jets.pitch(), jets.roll());
    }

    private static boolean upset(SableFlight.State state) {
        double pitch = state.pitch();
        return pitch > PROTECT_CLIMB || pitch < -PROTECT_DIVE || Math.abs(state.roll()) > PROTECT_BANK;
    }

    private void setJets(ServerLevel level, int pitch, int roll) {
        drive(level, Channel.PITCH_UP, Mth.clamp(pitch, 0, 15));
        drive(level, Channel.PITCH_DOWN, Mth.clamp(-pitch, 0, 15));
        drive(level, Channel.ROLL_RIGHT, Mth.clamp(roll, 0, 15));
        drive(level, Channel.ROLL_LEFT, Mth.clamp(-roll, 0, 15));
    }

    private void hopJets(ServerLevel level, SableFlight.State state) {
        Direction right = nose().getClockWise();
        for (Channel roll : new Channel[]{Channel.ROLL_LEFT, Channel.ROLL_RIGHT}) {
            int under = roll == Channel.ROLL_LEFT ? 1 : -1;
            Map<Boolean, List<BlockPos>> lifting = relays.getOrDefault(roll, List.of()).stream()
                .collect(Collectors.partitioningBy(relay -> Integer.signum(relay.getX() * right.getStepX() + relay.getZ() * right.getStepZ()) == under));
            Relays.drive(level, worldPosition, lifting.get(true), 15, roll.synced());
            Relays.drive(level, worldPosition, lifting.get(false), 0, roll.synced());
            jetSignals.remove(roll);
        }
        int tail = hop.tail(state.pitch());
        drive(level, Channel.PITCH_DOWN, Mth.clamp(tail, 0, 15));
        drive(level, Channel.PITCH_UP, Mth.clamp(-tail, 0, 15));
    }

    private Hop.Stance stance(ServerLevel level, SableFlight.State state) {
        return new Hop.Stance(level.getGameTime(), state.velocity().length(), powered(level, ENGINES), powered(level, Channel.BRAKES));
    }

    private boolean powered(Level level, Channel... channels) {
        for (Channel channel : channels) {
            for (BlockPos offset : relays.getOrDefault(channel, List.of())) {
                BlockState relay = level.getBlockState(worldPosition.offset(offset));
                if (relay.getBlock() instanceof ThrustRelayBlock && relay.getValue(ThrustRelayBlock.POWER) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private void offerHop(boolean offered) {
        if (offered != stuck) {
            stuck = offered;
            changed();
        }
    }

    public static String compass(double heading) {
        return String.format(Locale.ROOT, "%03d", bearing(heading));
    }

    public static int bearing(double heading) {
        return Math.floorMod(Math.round(heading) + 180, 360);
    }

    static void tell(ServerLevel level, Vec3 flightDeck, Component message) {
        level.players().stream()
            .filter(player -> player.position().distanceToSqr(flightDeck) < FLIGHT_DECK * FLIGHT_DECK)
            .forEach(player -> player.displayClientMessage(message, false));
    }

    private void park(ServerLevel level) {
        mendLinks(level);
        for (BlockPos offset : controls) {
            BlockPos at = worldPosition.offset(offset);
            BlockState control = level.getBlockState(at);
            BlockState parked = control;
            if (control.getBlock() instanceof ThrustLeverBlock) {
                parked = control.setValue(ThrustLeverBlock.THRUST, 0);
            } else if (control.getBlock() instanceof TillerBlock) {
                parked = control.setValue(TillerBlock.STEER, TillerBlock.CENTRE);
            } else if (control.getBlock() instanceof ParkingBrakeBlock) {
                parked = control.setValue(ParkingBrakeBlock.SET, true);
            }
            if (parked != control) {
                level.setBlock(at, parked, Block.UPDATE_ALL);
            }
        }
    }

    private void disengage() {
        disengage(SkylinersRegistry.AUTOPILOT_OFF.get());
    }

    void disengage(SoundEvent heard) {
        phase = Phase.OFF;
        awaitingClearance = false;
        pinLanding.abandon();
        climbHold.forgetSink();
        announcements.letGo(Announcement.LANDING);
        changed();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (Channel channel : Channel.values()) {
            drive(serverLevel, channel, 0);
        }
        flight.stop(serverLevel, this);
        resyncControls(serverLevel);
        serverLevel.playSound(null, worldPosition, heard, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private void resyncControls(ServerLevel level) {
        mendLinks(level);
        for (BlockPos offset : controls) {
            if (level.getBlockEntity(worldPosition.offset(offset)) instanceof Control control) {
                control.resync();
            }
        }
    }

    private void drive(ServerLevel level, Channel channel, int power) {
        mendLinks(level);
        if (!channel.synced() && steady(channel, power)) {
            return;
        }
        Relays.drive(level, worldPosition, relays.getOrDefault(channel, List.of()), power, channel.synced());
    }

    private void driveEngine(ServerLevel level, Channel engine, double thrust) {
        mendLinks(level);
        List<BlockPos> engineRelays = relays.getOrDefault(engine, List.of());
        double wanted = Mth.clamp(thrust, 0, 15) * engineRelays.size();
        Integer last = engineTotals.get(engine);
        int total = last != null && Math.abs(wanted - last) < ENGINE_HOLD ? last : (int) Math.round(wanted);
        engineTotals.put(engine, total);
        int shown = Relays.total(level, worldPosition, engineRelays);
        double seconds = SkylinersConfig.ENGINE_SPOOL_SECONDS.get();
        int set = spool.toward(engine, shown, total, 15 * engineRelays.size(), seconds);
        Relays.spreadEvenly(level, worldPosition, engineRelays, set, engine.synced());
    }

    private boolean steady(Channel jet, int power) {
        Integer last = jetSignals.get(jet);
        if (last != null && power != 0 && Math.abs(power - last) <= JET_STEADY) {
            return true;
        }
        jetSignals.put(jet, power);
        return false;
    }

    private void mendLinks(ServerLevel level) {
        if (!linksChecked) {
            linksChecked = true;
            List<BlockPos> links = Stream.of(relays.values().stream().flatMap(List::stream), controls.stream(), flight.links().stream())
                .flatMap(each -> each).filter(link -> !RetractableLegBlockEntity.stows(level, worldPosition.offset(link))).toList();
            Turning.mend(level, worldPosition, links, AutopilotBlockEntity::linked, this::turnLinks);
        }
    }

    private static boolean linked(BlockState state) {
        Block block = state.getBlock();
        return Relays.isRelay(state) || block instanceof ThrustLeverBlock || block instanceof TillerBlock || block instanceof ParkingBrakeBlock;
    }

    private void turnLinks(Rotation turn) {
        relays.replaceAll((channel, offsets) -> Turning.turn(offsets, turn));
        controls = Turning.turn(controls, turn);
        gearLever = Turning.turn(gearLever, turn);
        assembler = Turning.turn(assembler, turn);
        surfaces.turn(turn);
        flight.turn(turn);
        setChanged();
    }

    void advance(Phase next, Phase announced) {
        if (next == phase) {
            return;
        }
        if (next == announced) {
            announcements.announce(Announcement.LANDING, this);
        }
        phase = next;
        changed();
    }

    void settle(ServerLevel level) {
        phase = Phase.OFF;
        landAtPin = false;
        changed();
        level.playSound(null, worldPosition, SkylinersRegistry.LOOKOUT_BELL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag channels = new CompoundTag();
        relays.forEach((channel, offsets) -> channels.put(channel.name(), Relays.write(offsets)));
        tag.put("Relays", channels);
        tag.put("Controls", Relays.write(controls));
        surfaces.save(tag);
        surfaces.saveShown(tag);
        saveFrame(tag);
        Turning.save(tag, getBlockState());
        saveTargets(tag);
        tag.putDouble("Trim", climbHold.trim);
        tag.putDouble("ThrustTrim", thrustTrim);
        tag.putDouble("PitchHold", climbHold.pitchHold);
        tag.putDouble("RunwayHeading", runwayHeading);
        tag.putInt("WheelsBelow", wheelsBelow);
        if (gearLever != null) {
            tag.putLong("GearLever", gearLever.asLong());
        }
        if (assembler != null) {
            tag.putLong("Assembler", assembler.asLong());
        }
        if (flyOnceAboard != null) {
            tag.put("FlyOnceAboard", flyOnceAboard.save());
        }
        if (flyOnceAboardFor != null) {
            tag.putUUID("FlyOnceAboardFor", flyOnceAboardFor);
        }
        if (flyOnceAboardSeat != null) {
            tag.putLong("FlyOnceAboardSeat", flyOnceAboardSeat.asLong());
        }
        tag.putString("Craft", craft().name());
        flight.save(tag);
        saveLivery(tag);
        tag.putBoolean("Governing", governing);
        tag.putBoolean("ClimbingOut", climbingOut);
        tag.putBoolean("AwaitingClearance", awaitingClearance);
        tag.putBoolean("Flown", flown);
    }

    private void saveTargets(CompoundTag tag) {
        tag.putBoolean("LandAtPin", landAtPin);
        Runway runway = pinLanding.runway();
        if (runway != null) {
            runway.save(tag, "Runway");
            tag.putBoolean("LaidRunway", pinLanding.laid());
            tag.putString("Approach", pinLanding.stage().name());
        }
        tag.putString("Phase", phase.name());
        tag.putString("Lateral", lateral.name());
        tag.putDouble("TargetHeading", targetHeading);
        tag.putDouble("TargetAltitude", targetAltitude);
        tag.putDouble("TargetSpeed", targetSpeed);
        tag.putDouble("RunwayAltitude", runwayAltitude);
        tag.putDouble("OrbitX", orbitX);
        tag.putDouble("OrbitZ", orbitZ);
        tag.putDouble("OrbitRadius", orbitRadius);
        tag.putString("Circle", circle.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Craft craft = parse(Craft.class, tag.getString("Craft"), Craft.AIRLINER);
        if (craft != flight.craft()) {
            flight = craft.flight(airtime);
        }
        flight.loadShared(tag);
        livery = Livery.named(tag.getString("Livery"));
        repaintedFrom = Livery.named(tag.getString("RepaintedFrom"));
        repaintStart = tag.contains("RepaintStart") ? tag.getLong("RepaintStart") : -1;
        if (tag.contains("Relays")) {
            Rotation turn = Turning.since(tag, getBlockState());
            relays = new EnumMap<>(Channel.class);
            CompoundTag channels = tag.getCompound("Relays");
            for (Channel channel : Channel.values()) {
                relays.put(channel, Turning.turn(Relays.read(channels.getList(channel.name(), Tag.TAG_INT_ARRAY)), turn));
            }
            controls = Turning.turn(Relays.read(tag.getList(tag.contains("Controls") ? "Controls" : "Levers", Tag.TAG_INT_ARRAY)), turn);
            surfaces.load(tag, turn);
            climbHold.trim = tag.getDouble("Trim");
            thrustTrim = tag.contains("ThrustTrim") ? tag.getDouble("ThrustTrim") : CRUISE_THRUST;
            climbHold.pitchHold = tag.getDouble("PitchHold");
            runwayHeading = tag.contains("RunwayHeading") ? tag.getDouble("RunwayHeading") : tag.getDouble("TargetHeading");
            wheelsBelow = tag.getInt("WheelsBelow");
            gearLever = tag.contains("GearLever") ? Turning.turn(BlockPos.of(tag.getLong("GearLever")), turn) : null;
            assembler = tag.contains("Assembler") ? Turning.turn(BlockPos.of(tag.getLong("Assembler")), turn) : null;
            flyOnceAboard = tag.contains("FlyOnceAboard") ? Settings.load(tag.getCompound("FlyOnceAboard")) : null;
            flyOnceAboardFor = tag.hasUUID("FlyOnceAboardFor") ? tag.getUUID("FlyOnceAboardFor") : null;
            flyOnceAboardSeat = tag.contains("FlyOnceAboardSeat") ? Turning.turn(BlockPos.of(tag.getLong("FlyOnceAboardSeat")), turn) : null;
            flight.load(tag, turn);
            governing = tag.getBoolean("Governing");
            climbingOut = tag.getBoolean("ClimbingOut");
            awaitingClearance = tag.getBoolean("AwaitingClearance");
            flown = tag.getBoolean("Flown");
        }
        surfaces.loadShown(tag);
        phase = parse(Phase.class, tag.getString("Phase"), Phase.OFF);
        lateral = parse(Lateral.class, tag.getString("Lateral"), Lateral.HEADING);
        targetHeading = tag.getDouble("TargetHeading");
        runwayAltitude = tag.contains("RunwayAltitude") ? tag.getDouble("RunwayAltitude") : tag.getDouble("StartAltitude");
        targetAltitude = tag.contains("TargetAltitude") ? tag.getDouble("TargetAltitude") : runwayAltitude + SkylinersConfig.AUTOPILOT_CLIMB.get();
        targetSpeed = tag.contains("TargetSpeed") ? tag.getDouble("TargetSpeed") : tag.getDouble("CruiseSpeed");
        orbitX = tag.getDouble("OrbitX");
        orbitZ = tag.getDouble("OrbitZ");
        orbitRadius = tag.contains("OrbitRadius") ? tag.getDouble("OrbitRadius") : DEFAULT_RADIUS;
        circle = parse(CircleSize.class, tag.getString("Circle"), CircleSize.TIGHT);
        landAtPin = tag.getBoolean("LandAtPin");
        loadRunway(tag);
        stuck = tag.getBoolean("Stuck");
        flight.loadShown(tag);
        loadFrame(tag);
    }

    private void saveLivery(CompoundTag tag) {
        tag.putString("Livery", livery.name());
        if (repaintStart >= 0) {
            tag.putString("RepaintedFrom", repaintedFrom.name());
            tag.putLong("RepaintStart", repaintStart);
        }
    }

    private void saveFrame(CompoundTag tag) {
        if (frameFrom != null && frameTo != null) {
            tag.putLong("FrameFrom", frameFrom.asLong());
            tag.putLong("FrameTo", frameTo.asLong());
        }
        flight.saveShared(tag);
    }

    private void loadFrame(CompoundTag tag) {
        if (!tag.contains("FrameFrom")) {
            return;
        }
        Rotation turn = Turning.since(tag, getBlockState());
        frameFrom = Turning.turn(BlockPos.of(tag.getLong("FrameFrom")), turn);
        frameTo = Turning.turn(BlockPos.of(tag.getLong("FrameTo")), turn);
    }

    private void loadRunway(CompoundTag tag) {
        Runway runway = Runway.load(tag, "Runway");
        if (runway == null) {
            pinLanding.abandon();
            return;
        }
        PinLanding.Stage stage = parse(PinLanding.Stage.class, tag.getString("Approach"), PinLanding.Stage.ENTRY);
        pinLanding.resume(runway, tag.getBoolean("LaidRunway"), stage, Mth.floor(orbitX), Mth.floor(orbitZ));
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveTargets(tag);
        tag.putBoolean("Stuck", stuck);
        tag.putString("Craft", craft().name());
        saveLivery(tag);
        saveFrame(tag);
        Turning.save(tag, getBlockState());
        surfaces.saveShown(tag);
        flight.saveShown(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
