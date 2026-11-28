package dev.skyliners.spaceweather;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.block.LedPanelBlockEntity;
import dev.skyliners.cabin.TurbulencePayload;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.impact.ImpactJolt;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SpaceWeather {
    public static final int FROM = 1500;
    private static final int LEFT_BY = 100;
    private static final int WARNING_TICKS = 200;
    private static final int VOICE_AFTER = 50;
    private static final int LINGER_TICKS = 40;
    private static final int QUIET_TICKS = 60 * 20;
    private static final int ROCKS_FLY_ON_MOST = 2 * 60 * 20;
    private static final double TICKS_PER_MINUTE = 60 * 20;
    private static final int ABOARD_LOOK = 20;
    private static final double SHOWN_WITHIN = 256;
    private static final double STRIKE_SEEN = 128;
    private static final double SPREAD = 0.6;
    private static final double SPARK_SPEED = 0.35;
    private static final double SMOKE_SPEED = 0.04;
    private static final double SENT_PER_VOLUME = 16;
    private static final float PITCH_WANDER = 0.1F;
    private static final double JOLT_FULL_WITHIN = 8;
    private static final double JOLT_FADES_OVER = 50;
    private static final float JOLT_LEAST = 0.5F;
    private static final double WAY_WANDER = 30;
    private static final double MOST_STEEP = 0.35;
    private static final double ACROSS_SHARE = 0.8;
    private static final double UPRIGHT_SHARE = 0.4;
    private static final double TALL_ACROSS_SHARE = 0.1;
    private static final double TALL_UPRIGHT_SHARE = 0.85;
    private static final int AIM_TRIES = 4;
    private static final double SLOT_MARGIN = 0.15;
    private static final double FLARE_WIND = 0.04;
    public static final int BLACKOUT_AFTER = 30;
    private static final int ALL_CLEAR_AFTER_BLACKOUT = 40;
    public static BooleanSupplier clientBlackedOut = () -> false;
    private static final int CRACKLE_EVERY = 30;
    private static final int RUMBLE_TICKS = 30;
    private static final double REFERENCE_MASS = 2500;
    private static final double LIGHTEST_SHARE = 1.5;
    private static final double HEAVIEST_SHARE = 0.5;
    private static final double FULL_STRENGTH = 100;
    private static final double SEEN_FROM = 820;
    private static final long AIM_MARGIN = 1;
    private static final int STRIKE_NUMBERS = 10_000;
    private static final double GIANT_SPEED = 35;
    private static final double GIANT_SMALLEST = 30;
    private static final double GIANT_BIGGEST = 40;
    private static final double GIANT_COMES = 0.7;
    private static final double GIANT_SHOVE = 30;
    private static final double GIANT_TURN = 150;
    private static final double GIANT_SPIN = 110;
    private static final double GIANT_TIP = 30;
    private static final double GIANT_HEARD = 400;
    private static final float GIANT_PITCH = 0.55F;
    private static final int GIANT_DEBRIS = 4;
    private static final float GIANT_RUMBLE = 5F;
    private static final int GIANT_RUMBLE_TICKS = 120;
    private static final int BRACED_TICKS = 100;
    private static final int GIANT_BRACED_TICKS = 600;
    private static final double CRATER_AS_IT_LANDS = 0.3;
    private static final double CONTACT_STEP = 0.5;
    private static final int FLIES_ON_TICKS = 100;
    private static final float JOLT_SHOT_LEAST = 0.25F;
    private static final double CHIPS_BACK = 0.5;
    private static final double CHIPS_SEEN = 320;
    private static final int CHIP_SPARKS = 14;
    private static final int CHIP_STONES = 10;
    private static final double CHIPS_SPREAD = 0.4;
    private static final double CRACK_SPREAD = 0.2;
    private static final int CRACK_BLASTS = 8;
    private static final int CRACK_EMBERS = 30;
    private static final int CRACK_SMOKE = 40;
    private static final int CRACK_SPARKS = 40;
    private static final int CRACK_CHIPS = 80;
    private static final float CRACK_PITCH = 0.45F;
    private static final ParticleOptions STONE_CHIP = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TUFF.defaultBlockState());
    private static final double TICKS = 20;

    public enum Kind implements StringRepresentable {
        METEOR_SHOWER(500, 6, 9, 3.0, 12, 0.5F, 0, 160, 0, 0, SkylinersRegistry.ANNOUNCEMENT_METEORS, SkylinersRegistry.SPACE_METEOR_STRIKE, 64,
            1.2F, 3),
        ASTEROID_STORM(600, 3, 5, 9.0, 30, 1.0F, 2.2F, 55, 3, 6, SkylinersRegistry.ANNOUNCEMENT_ASTEROIDS, SkylinersRegistry.SPACE_ASTEROID_STRIKE,
            192, 1.0F, 3),
        SOLAR_FLARE(300, 0, 0, 0, 0, 0, 0, 0, 0, 0, SkylinersRegistry.ANNOUNCEMENT_FLARE, SkylinersRegistry.SPACE_METEOR_STRIKE, 0, 1, 3),
        GIANT_ASTEROID(700, 2, 3, 9.0, 30, 1.0F, 2.2F, 55, 3, 6, SkylinersRegistry.ANNOUNCEMENT_ASTEROIDS,
            SkylinersRegistry.SPACE_ASTEROID_STRIKE, 192, 1.0F, 1);

        final int stormTicks;
        final int fewest;
        final int most;
        final double shove;
        final double turn;
        final float jolt;
        final float rumble;
        final double speed;
        final double smallest;
        final double biggest;
        final Holder<SoundEvent> warning;
        final Supplier<SoundEvent> struck;
        final double heard;
        final float pitch;
        final int weight;

        Kind(int stormTicks, int fewest, int most, double shove, double turn, float jolt, float rumble, double speed, double smallest, double biggest,
            Holder<SoundEvent> warning, Supplier<SoundEvent> struck, double heard, float pitch, int weight) {
            this.stormTicks = stormTicks;
            this.fewest = fewest;
            this.most = most;
            this.shove = shove;
            this.turn = turn;
            this.jolt = jolt;
            this.rumble = rumble;
            this.speed = speed;
            this.smallest = smallest;
            this.biggest = biggest;
            this.warning = warning;
            this.struck = struck;
            this.heard = heard;
            this.pitch = pitch;
            this.weight = weight;
        }

        public static Kind of(int index) {
            Kind[] kinds = values();
            return index >= 0 && index < kinds.length ? kinds[index] : kinds[0];
        }

        static Kind random(RandomSource random) {
            int total = 0;
            for (Kind kind : values()) {
                total += kind.weight;
            }
            int picked = random.nextInt(total);
            for (Kind kind : values()) {
                picked -= kind.weight;
                if (picked < 0) {
                    return kind;
                }
            }
            return METEOR_SHOWER;
        }

        public boolean rocky() {
            return this == ASTEROID_STORM || this == GIANT_ASTEROID;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Answer {
        COMING,
        BUSY,
        NOT_FLYING,
        TOO_LOW,
        NOBODY_ABOARD,
        SWITCHED_OFF,
        NO_SHIP
    }

    private static final class Strike {
        final int id;
        final boolean giant;
        long at;
        @Nullable
        BlockPos block;
        @Nullable
        Vec3 onHer;
        @Nullable
        Vec3 way;
        double size;
        long seed;
        double speed;
        boolean aimed;
        boolean real;
        int landings;
        boolean shot;

        Strike(int id, long at, boolean giant) {
            this.id = id;
            this.at = at;
            this.giant = giant;
        }

        boolean flying() {
            return onHer != null;
        }

        Vec3 position(Vec3 target, double now) {
            return target.subtract(way.scale((at - now) / TICKS * speed + size / 2));
        }
    }

    @Nullable
    private Kind kind;
    private long startedAt;
    private long blackoutEnds = Long.MIN_VALUE;
    private float from;
    private long seed;
    @Nullable
    private SpaceWeatherShown told;
    private List<RockField.Rock> rocks = List.of();
    private long overAt = Long.MAX_VALUE;
    private final BitSet burst = new BitSet();
    private Vec3 herLastVelocity = Vec3.ZERO;
    private RockBodies bodies = new RockBodies(new NothingTold(), 0);
    @Nullable
    private AutopilotBlockEntity autopilot;
    private final List<Strike> strikes = new ArrayList<>();
    private long quietUntil;
    private final List<ServerPlayer> braced = new ArrayList<>();
    private long bracedUntil;
    private int landed;
    private long lastLanded = -1;
    private double lastShare = 1;
    private boolean lastGiant;
    private int shotDown;
    private int missed;

    public void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        if (level.getGameTime() == blackoutEnds) {
            sayBlackout(level, autopilot, SkylinersRegistry.FREIGHTER_COMPUTER_SYSTEMS_BACK);
        }
        long now = level.getGameTime();
        brace(autopilot, now);
        double height = flight.position().y;
        if (kind != null) {
            blow(level, autopilot, height, now);
            return;
        }
        if (told != null) {
            flyOn(level, autopilot, now);
            return;
        }
        if (!SkylinersConfig.SPACE_WEATHER.get() || height < FROM || now < quietUntil) {
            return;
        }
        double every = SkylinersConfig.SPACE_WEATHER_EVERY.get() * TICKS_PER_MINUTE;
        if (level.getRandom().nextDouble() * every < 1 && !Aboard.players(autopilot).isEmpty()) {
            begin(level, autopilot, Kind.random(level.getRandom()), now);
        }
    }

    public static Answer ask(ServerLevel level, @Nullable AutopilotBlockEntity autopilot, Kind asked) {
        SpaceWeather weather = autopilot == null ? null : autopilot.spaceWeather();
        if (weather == null) {
            return Answer.NO_SHIP;
        }
        SableFlight.State state = SableFlight.read(autopilot, autopilot.getBlockState().getValue(AutopilotBlock.FACING));
        return state == null ? Answer.NOT_FLYING : weather.ask(level, autopilot, asked, state.position().y);
    }

    private Answer ask(ServerLevel level, AutopilotBlockEntity autopilot, Kind asked, double height) {
        if (!SkylinersConfig.SPACE_WEATHER.get()) {
            return Answer.SWITCHED_OFF;
        }
        if (kind != null) {
            return Answer.BUSY;
        }
        if (SableFlight.body(autopilot) == null) {
            return Answer.NOT_FLYING;
        }
        if (height < FROM) {
            return Answer.TOO_LOW;
        }
        if (Aboard.players(autopilot).isEmpty()) {
            return Answer.NOBODY_ABOARD;
        }
        begin(level, autopilot, asked, level.getGameTime());
        return Answer.COMING;
    }

    public boolean blowing() {
        return kind != null;
    }

    public boolean flyingOn() {
        return kind == null && told != null;
    }

    public String blowingNamed() {
        return kind == null ? "none" : kind.getSerializedName();
    }

    public float from() {
        return from;
    }

    public int landed() {
        return landed;
    }

    public long lastLanded() {
        return lastLanded;
    }

    public double lastShare() {
        return lastShare;
    }

    public boolean lastGiant() {
        return lastGiant;
    }

    public int shotDown() {
        return shotDown;
    }

    public int missed() {
        return missed;
    }

    public double realFarthest() {
        return bodies.farthestMade();
    }

    public List<Coming> coming(ServerLevel level) {
        List<Coming> coming = new ArrayList<>();
        long now = level.getGameTime();
        for (Strike strike : strikes) {
            if (strike.flying() && strike.size > 0 && strike.at > now) {
                Vec3 target = SableFlight.toWorld(level, strike.onHer);
                Vec3 at = strike.position(target, now);
                coming.add(new Coming(strike.id, at, strike.way.scale(strike.speed), strike.size, strike.at, strike.giant, target));
            }
        }
        coming.sort(Comparator.comparingLong(Coming::lands));
        return coming;
    }

    public List<Real> realRocks(ServerLevel level) {
        List<Real> real = new ArrayList<>();
        for (int id : bodies.numbers()) {
            Vec3 at = bodies.centre(level, id);
            if (at != null) {
                real.add(new Real(id, at, bodies.velocity(id), SableFlight.massOf(level, bodies.body(id)), bodies.size(id), bodies.rockOf(id) >= STRIKE_NUMBERS));
            }
        }
        real.sort(Comparator.comparing(Real::coming, Comparator.reverseOrder()).thenComparing(Real::mass, Comparator.reverseOrder()));
        return real;
    }

    public record Real(int id, Vec3 at, Vec3 velocity, double mass, double size, boolean coming) {
    }

    public record Coming(int id, Vec3 at, Vec3 velocity, double size, long lands, boolean giant, Vec3 target) {
    }

    private void begin(ServerLevel level, AutopilotBlockEntity autopilot, Kind told, long now) {
        SableFlight.Body body = SableFlight.body(autopilot);
        if (body == null) {
            return;
        }
        if (this.told != null) {
            letGoOfRocks(level);
        }
        RandomSource random = level.getRandom();
        kind = told;
        startedAt = now;
        from = random.nextFloat() * 360;
        seed = random.nextLong();
        this.autopilot = autopilot;
        strikes.clear();
        int count = told.fewest + (told.most > told.fewest ? random.nextInt(told.most - told.fewest + 1) : 0);
        long first = Math.max(WARNING_TICKS, lead(told.speed) + AIM_MARGIN);
        double slot = Math.max(0, WARNING_TICKS + told.stormTicks - first) / (double) Math.max(1, count);
        for (int i = 0; i < count; i++) {
            double within = SLOT_MARGIN + random.nextDouble() * (1 - 2 * SLOT_MARGIN);
            strikes.add(new Strike(STRIKE_NUMBERS + i, now + first + (long) ((i + within) * slot), false));
        }
        if (told == Kind.GIANT_ASTEROID) {
            long giantAt = Math.max(lead(GIANT_SPEED) + AIM_MARGIN, WARNING_TICKS + (long) (told.stormTicks * GIANT_COMES));
            strikes.add(new Strike(STRIKE_NUMBERS + count, now + giantAt, true));
            strikes.sort(Comparator.comparingLong(strike -> strike.at));
        }
        this.told = new SpaceWeatherShown(told, startedAt, WARNING_TICKS, told.stormTicks, seed, from, body.centre(), body.velocity(), false);
        rocks = RockField.of(this.told);
        burst.clear();
        bodies = new RockBodies(new WeatherTold(level), startedAt);
        SpaceRocks.blowing(this);
        show(level, body, this.told);
        List<ServerPlayer> aboard = Aboard.players(autopilot);
        say(level, aboard, SkylinersRegistry.SPACE_WEATHER_ALARM, SoundSource.BLOCKS);
        autopilot.holdFloor(WARNING_TICKS);
    }

    private static long lead(double speed) {
        return speed <= 0 ? 0 : (long) Math.ceil(SEEN_FROM / speed * TICKS);
    }

    private void blow(ServerLevel level, AutopilotBlockEntity autopilot, double height, long now) {
        long into = now - startedAt;
        if (into % ABOARD_LOOK == 0 && Aboard.players(autopilot).isEmpty()) {
            end(level, autopilot, now, false);
            return;
        }
        if (into == VOICE_AFTER) {
            say(level, Aboard.players(autopilot), autopilot.says(kind.warning), SoundSource.VOICE);
        }
        boolean on = into >= WARNING_TICKS && into < WARNING_TICKS + kind.stormTicks;
        if (on && kind == Kind.SOLAR_FLARE) {
            flare(level, autopilot, into);
            blackout(level, autopilot, into);
        }
        if (kind.rocky()) {
            rocksTick(level, autopilot, now);
        }
        strikes.removeIf(strike -> strikeTick(level, autopilot, strike, now));
        herLastVelocity = herVelocity(autopilot);
        boolean passed = into >= WARNING_TICKS + kind.stormTicks + LINGER_TICKS && strikes.isEmpty();
        boolean systemsBack = now >= blackoutEnds + ALL_CLEAR_AFTER_BLACKOUT;
        if (systemsBack && (height < FROM - LEFT_BY || passed)) {
            end(level, autopilot, now, true);
        }
    }

    private boolean strikeTick(ServerLevel level, AutopilotBlockEntity autopilot, Strike strike, long now) {
        if (!strike.aimed && now >= strike.at - lead(strike.giant ? GIANT_SPEED : kind.speed)) {
            strike.aimed = true;
            aim(level, autopilot, strike, now);
        }
        if (bodies.real(strike.id)) {
            strike.real = true;
            return realStrikeTick(level, autopilot, strike, now);
        }
        if (strike.real) {
            countMissed(strike);
            return true;
        }
        if (now < strike.at) {
            return false;
        }
        if (strike.block != null) {
            land(level, autopilot, strike, null);
        }
        return true;
    }

    private boolean realStrikeTick(ServerLevel level, AutopilotBlockEntity autopilot, Strike strike, long now) {
        for (Integer body = bodies.landing(strike.id); body != null; body = bodies.landing(strike.id)) {
            land(level, autopilot, strike, body);
            strike.landings++;
        }
        boolean flownPast = now >= strike.at + FLIES_ON_TICKS;
        if (flownPast) {
            countMissed(strike);
        }
        return flownPast || bodies.allLanded(strike.id);
    }

    private void countMissed(Strike strike) {
        missed += strike.landings == 0 && !strike.shot ? 1 : 0;
    }

    private void rocksTick(ServerLevel level, AutopilotBlockEntity autopilot, long now) {
        SableFlight.Body ship = SableFlight.body(autopilot);
        if (ship == null) {
            return;
        }
        bodies.tick(level, ship.bounds(), ship.centre(), now);
        double since = now - startedAt;
        Vec3 anchor = told.anchor(since);
        for (RockField.Rock rock : rocks) {
            streamingBy(level, ship, rock, anchor, since);
        }
        for (Strike strike : strikes) {
            comingIn(level, ship, strike, now);
        }
    }

    private double herSpeedGained(AutopilotBlockEntity autopilot) {
        return herVelocity(autopilot).subtract(herLastVelocity).length();
    }

    private static Vec3 herVelocity(AutopilotBlockEntity autopilot) {
        SableFlight.Body ship = SableFlight.body(autopilot);
        return ship == null ? Vec3.ZERO : ship.velocity();
    }

    private static double herReach(SableFlight.Body ship) {
        return Math.max(ship.bounds().getXsize(), ship.bounds().getZsize()) / 2;
    }

    private void streamingBy(ServerLevel level, SableFlight.Body ship, RockField.Rock rock, Vec3 anchor, double since) {
        if (burst.get(rock.id()) || !setOut(rock) || !rock.flying(since) || !bodies.wanted(rock.id(), rock.at(anchor, since), rock.speed(), ship.centre())) {
            return;
        }
        RockShape.Look look = RockShape.look(rock.seed());
        bodies.approach(level, ship.centre(), herReach(ship), new RockBodies.Flight(rock.id(), rock.seed(), rock.size(), rock.at(anchor, since),
            rock.way().scale(rock.speed()).add(told.velocity()), look.turned(since / TICKS), look.spin()));
    }

    private void comingIn(ServerLevel level, SableFlight.Body ship, Strike strike, long now) {
        if (!strike.flying() || strike.size <= 0) {
            return;
        }
        Vec3 target = SableFlight.toWorld(level, strike.onHer);
        if (bodies.real(strike.id)) {
            bodies.aimAt(level, strike.id, target, strike.speed, ship.velocity());
            return;
        }
        Vec3 at = strike.position(target, now);
        if (bodies.wanted(strike.id, at, strike.speed, ship.centre())) {
            RockShape.Look look = RockShape.look(strike.seed);
            bodies.approach(level, ship.centre(), herReach(ship), new RockBodies.Flight(strike.id, strike.seed, strike.size, at, strike.way.scale(strike.speed).add(ship.velocity()),
                look.turned((strike.at - now) / TICKS), look.spin()));
        }
    }

    private void aim(ServerLevel level, AutopilotBlockEntity autopilot, Strike strike, long now) {
        SableFlight.Body body = SableFlight.body(autopilot);
        strike.at = Math.max(strike.at, now + 1);
        if (body == null) {
            return;
        }
        RandomSource random = level.getRandom();
        Vec3 out = toward(from + (float) ((random.nextDouble() * 2 - 1) * WAY_WANDER));
        Vec3 way = new Vec3(-out.x, (random.nextDouble() * 2 - 1) * MOST_STEEP, -out.z).normalize();
        UUID her = SableFlight.bodyAt(level, autopilot.getBlockPos());
        for (int i = 0; i < AIM_TRIES && strike.block == null && her != null; i++) {
            trace(level, body, her, way, random, strike);
        }
        if (strike.block == null) {
            return;
        }
        strike.seed = seed ^ strike.at;
        strike.speed = strike.giant ? GIANT_SPEED : kind.speed;
        double smallest = strike.giant ? GIANT_SMALLEST : kind.smallest;
        double biggest = strike.giant ? GIANT_BIGGEST : kind.biggest;
        strike.size = Mth.lerp(random.nextDouble(), smallest, biggest);
        show(level, body, incoming(strike));
    }

    private IncomingStrike incoming(Strike strike) {
        return new IncomingStrike(kind, strike.id, strike.onHer, strike.way, strike.at, strike.seed, (float) strike.size, (float) strike.speed);
    }

    private static void trace(ServerLevel level, SableFlight.Body body, UUID her, Vec3 way, RandomSource random, Strike strike) {
        AABB box = body.bounds();
        Vec3 across = new Vec3(-way.z, 0, way.x).normalize();
        boolean tall = box.getYsize() > Math.max(box.getXsize(), box.getZsize());
        double halfWide = Math.min(box.getXsize(), box.getZsize()) / 2 * (tall ? TALL_ACROSS_SHARE : ACROSS_SHARE);
        double halfHigh = box.getYsize() / 2 * (tall ? TALL_UPRIGHT_SHARE : UPRIGHT_SHARE);
        Vec3 through = body.centre().add(across.scale((random.nextDouble() * 2 - 1) * halfWide)).add(0, (random.nextDouble() * 2 - 1) * halfHigh, 0);
        double reach = box.getSize() + box.getXsize() + box.getZsize();
        Vec3 start = through.subtract(way.scale(reach));
        BlockHitResult hit = level.clip(new ClipContext(start, through.add(way.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
            CollisionContext.empty()));
        if (hit.getType() != HitResult.Type.BLOCK || !her.equals(SableFlight.bodyAt(level, hit.getBlockPos()))) {
            return;
        }
        strike.block = hit.getBlockPos();
        strike.onHer = SableFlight.toPlot(level, hit.getBlockPos(), SableFlight.toWorld(level, hit.getLocation()), false);
        strike.way = way;
    }

    private void land(ServerLevel level, AutopilotBlockEntity autopilot, Strike strike, @Nullable Integer body) {
        Contact contact = body == null ? null : contact(level, autopilot, body);
        BlockPos block = contact == null ? strike.block : contact.block();
        Vec3 at = contact == null ? strike.onHer : contact.onHer();
        Vec3 way = contact == null ? strike.way : contact.way();
        Vec3 inWorld = SableFlight.toWorld(level, at);
        double mass = SableFlight.mass(autopilot);
        double heavy = mass > 0 ? Math.sqrt(REFERENCE_MASS / mass) : 1;
        double weight = strike.giant ? heavy : Mth.clamp(heavy, HEAVIEST_SHARE, LIGHTEST_SHARE);
        double share = body == null ? 1 : bodies.massShare(level, body);
        double strength = SkylinersConfig.SPACE_WEATHER_STRENGTH.get() / FULL_STRENGTH * weight * share;
        double shove = strike.giant ? GIANT_SHOVE : kind.shove;
        double turn = strike.giant ? GIANT_TURN : kind.turn;
        double given = body != null && strike.giant ? herSpeedGained(autopilot) : 0;
        double shoveLeft = Math.max(0, shove * strength - given);
        if (strength > 0 && shoveLeft > 0) {
            SableFlight.strike(level, block, inWorld, way.scale(shoveLeft), Math.toRadians(turn * strength));
        }
        if (body != null) {
            SpaceRocks.crater(level, bodies.body(body), inWorld, bodies.size(body) * CRATER_AS_IT_LANDS);
        }
        if (strength > 0 && strike.giant) {
            SableFlight.spin(level, block, giantSpin(way, level.getRandom()).scale(strength));
        }
        landed++;
        lastLanded = level.getGameTime();
        lastShare = share;
        lastGiant = strike.giant;
        float pitch = (strike.giant ? GIANT_PITCH : kind.pitch) * (1 + (level.getRandom().nextFloat() * 2 - 1) * PITCH_WANDER);
        double heard = strike.giant ? GIANT_HEARD : kind.heard;
        level.playSound(null, at.x, at.y, at.z, kind.struck.get(), SoundSource.BLOCKS, (float) (heard / SENT_PER_VOLUME), pitch);
        burst(level, at, inWorld, strike.giant ? GIANT_DEBRIS : 1);
        List<ServerPlayer> aboard = Aboard.players(autopilot);
        float jolt = strike.giant ? 1 : kind.jolt * (float) Math.max(share, JOLT_SHOT_LEAST);
        for (ServerPlayer player : aboard) {
            double away = player.getEyePosition().distanceTo(inWorld);
            float fade = (float) Mth.lerp(Mth.clamp((away - JOLT_FULL_WITHIN) / JOLT_FADES_OVER, 0, 1), 1, JOLT_LEAST);
            PacketDistributor.sendToPlayer(player, new ImpactJolt(jolt * fade));
            if (kind.rumble > 0) {
                float rumble = strike.giant ? GIANT_RUMBLE : kind.rumble;
                PacketDistributor.sendToPlayer(player, new TurbulencePayload(rumble, strike.giant ? GIANT_RUMBLE_TICKS : RUMBLE_TICKS));
            }
        }
        if (strike.size > 0) {
            braceAll(level, aboard, strike.giant ? GIANT_BRACED_TICKS : BRACED_TICKS);
        }
    }

    @Nullable
    private Contact contact(ServerLevel level, AutopilotBlockEntity autopilot, int body) {
        SableFlight.Body ship = SableFlight.body(autopilot);
        Vec3 from = bodies.centre(level, body);
        UUID her = SableFlight.bodyAt(level, autopilot.getBlockPos());
        if (ship == null || from == null || her == null) {
            return null;
        }
        Vec3 start = SableFlight.toPlot(level, autopilot.getBlockPos(), from, false);
        Vec3 end = SableFlight.toPlot(level, autopilot.getBlockPos(), ship.centre(), false);
        Vec3 unit = end.subtract(start).normalize();
        double far = start.distanceTo(end);
        for (double along = 0; along < far; along += CONTACT_STEP) {
            Vec3 point = start.add(unit.scale(along));
            BlockPos block = BlockPos.containing(point);
            if (!level.getBlockState(block).isAir() && her.equals(SableFlight.bodyAt(level, block))) {
                Vec3 against = bodies.metAt(body).subtract(herLastVelocity);
                return new Contact(block, point, against.lengthSqr() < 1 ? ship.centre().subtract(from).normalize() : against.normalize());
            }
        }
        return null;
    }

    private record Contact(BlockPos block, Vec3 onHer, Vec3 way) {
    }

    private static Vec3 giantSpin(Vec3 way, RandomSource random) {
        Vec3 across = new Vec3(way.z, 0, -way.x).normalize();
        double round = Math.toRadians(GIANT_SPIN) * (random.nextBoolean() ? 1 : -1);
        return new Vec3(0, round, 0).add(across.scale(Math.toRadians(GIANT_TIP)));
    }

    private void braceAll(ServerLevel level, List<ServerPlayer> aboard, int ticks) {
        long until = level.getGameTime() + ticks;
        bracedUntil = Math.max(bracedUntil, until);
        for (ServerPlayer player : aboard) {
            Braced.brace(player, until);
            if (!braced.contains(player)) {
                braced.add(player);
            }
        }
    }

    private void brace(AutopilotBlockEntity autopilot, long now) {
        if (braced.isEmpty()) {
            return;
        }
        braced.removeIf(Entity::isRemoved);
        if (now > bracedUntil) {
            braced.clear();
            return;
        }
        for (ServerPlayer player : braced) {
            Braced.keep(player, Aboard.isAboard(player, autopilot));
        }
    }

    private void burst(ServerLevel level, Vec3 at, Vec3 inWorld, int times) {
        boolean rock = kind.rocky();
        double spread = SPREAD * times;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceTo(inWorld) > STRIKE_SEEN) {
                continue;
            }
            particles(level, player, ParticleTypes.FLASH, at, times, spread, 0);
            particles(level, player, ParticleTypes.ELECTRIC_SPARK, at, (rock ? 30 : 24) * times, spread, SPARK_SPEED);
            particles(level, player, ParticleTypes.LAVA, at, (rock ? 16 : 5) * times, spread, 0);
            particles(level, player, rock ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, at, (rock ? 24 : 10) * times, spread, SMOKE_SPEED);
            if (rock) {
                particles(level, player, ParticleTypes.EXPLOSION, at, 3 * times, spread, 0);
                particles(level, player, STONE_CHIP, at, 40 * times, spread * 2, SPARK_SPEED);
            }
        }
    }

    private static void particles(ServerLevel level, ServerPlayer player, ParticleOptions kind, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(player, kind, true, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    @Nullable
    SpaceRocks.Hit along(ServerLevel level, Vec3 from, Vec3 unit, double reach) {
        if (told == null || autopilot == null || autopilot.getLevel() != level) {
            return null;
        }
        SpaceRocks.Hit nearest = null;
        for (int id : bodies.numbers()) {
            nearest = nearer(level, id, from, unit, nearest == null ? reach : nearest.distance(), nearest);
        }
        return nearest;
    }

    @Nullable
    private SpaceRocks.Hit nearer(ServerLevel level, int id, Vec3 from, Vec3 unit, double within, @Nullable SpaceRocks.Hit nearest) {
        Vec3 middle = rockCentre(level, id);
        double met = middle == null ? -1 : SpaceRocks.meets(from, unit, middle, rockSize(id) / 2 + SpaceRocks.GRACE, within);
        return met < 0 ? nearest : new SpaceRocks.Hit(this, id, from.add(unit.scale(met)), met);
    }

    boolean hasBodies(ServerLevel level) {
        return autopilot != null && autopilot.getLevel() == level && bodies.count() > 0;
    }

    Set<UUID> bodies() {
        return bodies.ids();
    }

    boolean stale() {
        return autopilot == null || autopilot.isRemoved();
    }

    @Nullable
    Vec3 rockCentre(ServerLevel level, int id) {
        return told == null ? null : bodies.centre(level, id);
    }

    double rockSize(int id) {
        return bodies.size(id);
    }

    @Nullable
    private Strike strike(int id) {
        for (Strike strike : strikes) {
            if (strike.id == id) {
                return strike;
            }
        }
        return null;
    }

    @Nullable
    UUID rockBody(int id) {
        return bodies.body(id);
    }

    double sizeOf(@Nullable UUID rock) {
        for (int id : bodies.numbers()) {
            if (rock != null && rock.equals(bodies.body(id))) {
                return bodies.size(id);
            }
        }
        return 0;
    }

    void shotAt(UUID rock, Vec3 way) {
        bodies.shot(rock, way);
    }

    private void wornThrough(ServerLevel level, int id, int rock, Vec3 at, Vec3 way) {
        Strike strike = strike(rock);
        if (strike != null) {
            strike.shot = true;
        } else if (rock >= 0 && rock < rocks.size()) {
            burst.set(rock);
        }
        bursts(level, id, at, way);
    }

    void crack(ServerLevel level, UUID rock, Vec3 at, Vec3 way) {
        double size = sizeOf(rock);
        if (told != null && autopilot != null && autopilot.getLevel() == level && size > 0 && bodies.crack(level, rock, at, way, level.getRandom())) {
            cracked(level, at, way.normalize(), size);
        }
    }

    private static void cracked(ServerLevel level, Vec3 at, Vec3 way, double size) {
        double spread = size * CRACK_SPREAD;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceTo(at) <= CHIPS_SEEN) {
                particles(level, player, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
                particles(level, player, ParticleTypes.EXPLOSION, at, CRACK_BLASTS, spread, 0);
                particles(level, player, ParticleTypes.LAVA, at, CRACK_EMBERS, spread, 0);
                particles(level, player, ParticleTypes.LARGE_SMOKE, at, CRACK_SMOKE, spread, SMOKE_SPEED);
                particles(level, player, ParticleTypes.ELECTRIC_SPARK, at.subtract(way.scale(CHIPS_BACK)), CRACK_SPARKS, spread, SPARK_SPEED);
                particles(level, player, STONE_CHIP, at, CRACK_CHIPS, spread, SPARK_SPEED);
            }
        }
        level.playSound(null, at.x, at.y, at.z, SkylinersRegistry.SPACE_ASTEROID_STRIKE.get(), SoundSource.BLOCKS, (float) (GIANT_HEARD / SENT_PER_VOLUME),
            CRACK_PITCH);
    }

    static void chips(ServerLevel level, Vec3 at, Vec3 way, BlockState stone) {
        Vec3 back = at.subtract(way.scale(CHIPS_BACK));
        ParticleOptions chip = new BlockParticleOption(ParticleTypes.BLOCK, stone);
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceTo(at) <= CHIPS_SEEN) {
                particles(level, player, ParticleTypes.ELECTRIC_SPARK, back, CHIP_SPARKS, CHIPS_SPREAD, SPARK_SPEED);
                particles(level, player, chip, back, CHIP_STONES, CHIPS_SPREAD, SPARK_SPEED);
            }
        }
    }

    private void bursts(ServerLevel level, int id, Vec3 at, Vec3 way) {
        shotDown++;
        SableFlight.Body body = autopilot == null ? null : SableFlight.body(autopilot);
        if (body != null) {
            show(level, body, new RockBurst(startedAt, id, at, way));
        }
    }

    private void flare(ServerLevel level, AutopilotBlockEntity autopilot, long into) {
        double strength = SkylinersConfig.SPACE_WEATHER_STRENGTH.get() / FULL_STRENGTH;
        SableFlight.jolt(autopilot, toward(from).reverse().scale(FLARE_WIND * strength));
        if (into % CRACKLE_EVERY == 0) {
            say(level, Aboard.players(autopilot), SkylinersRegistry.RADIO_CRACKLE, SoundSource.BLOCKS);
        }
    }

    private void blackout(ServerLevel level, AutopilotBlockEntity autopilot, long into) {
        int ticks = blackoutTicks();
        if (into - WARNING_TICKS - BLACKOUT_AFTER == 0 && ticks > 0) {
            blackoutEnds = level.getGameTime() + ticks;
            lightsOut(level, autopilot, ticks);
            sayBlackout(level, autopilot, SkylinersRegistry.FREIGHTER_COMPUTER_BLACKOUT);
        }
    }

    private static void sayBlackout(ServerLevel level, AutopilotBlockEntity autopilot, Holder<SoundEvent> line) {
        Holder<SoundEvent> sound = autopilot.craft() == Craft.FREIGHTER ? line : SkylinersRegistry.RADIO_CRACKLE;
        say(level, Aboard.players(autopilot), sound, SoundSource.VOICE);
    }

    private static void lightsOut(ServerLevel level, AutopilotBlockEntity autopilot, int ticks) {
        BoundingBox frame = autopilot.frame();
        for (LedPanelBlockEntity panel : LedPanelBlockEntity.loaded(level)) {
            if (frame != null && frame.isInside(panel.getBlockPos())) {
                int was = panel.next().brightness();
                panel.change(setting -> setting.withBrightness(0), 0);
                panel.change(setting -> setting.withBrightness(was), ticks);
            }
        }
    }

    public static int blackoutTicks() {
        return (int) (SkylinersConfig.SPACE_WEATHER_BLACKOUT.get() * TICKS);
    }

    public boolean blackedOut(ServerLevel level) {
        return level.getGameTime() < blackoutEnds;
    }

    public void leftBehind(ServerLevel level, AutopilotBlockEntity autopilot) {
        if (kind != null) {
            end(level, autopilot, level.getGameTime(), false);
        }
        if (overAt != Long.MAX_VALUE) {
            letGoOfRocks(level);
        }
    }

    private void end(ServerLevel level, AutopilotBlockEntity autopilot, long now, boolean allClear) {
        SableFlight.Body body = SableFlight.body(autopilot);
        if (body != null) {
            show(level, body, new SpaceWeatherShown(kind, startedAt, WARNING_TICKS, kind.stormTicks, seed, from, body.centre(), body.velocity(), true));
        }
        if (allClear) {
            say(level, Aboard.players(autopilot), autopilot.says(SkylinersRegistry.ANNOUNCEMENT_ALL_CLEAR), SoundSource.VOICE);
        }
        kind = null;
        strikes.clear();
        quietUntil = now + QUIET_TICKS;
        overAt = now;
        bodies.over();
        if (!rocksFlying(now)) {
            letGoOfRocks(level);
        }
    }

    private void flyOn(ServerLevel level, AutopilotBlockEntity autopilot, long now) {
        rocksTick(level, autopilot, now);
        if (now - overAt > ROCKS_FLY_ON_MOST || !rocksFlying(now)) {
            letGoOfRocks(level);
        }
    }

    private boolean setOut(RockField.Rock rock) {
        return kind != null || rock.born() <= overAt - startedAt;
    }

    private boolean rocksFlying(long now) {
        if (bodies.any()) {
            return true;
        }
        double since = now - startedAt;
        return rocks.stream().anyMatch(rock -> setOut(rock) && !burst.get(rock.id()) && rock.age(since) < 1);
    }

    private void letGoOfRocks(ServerLevel level) {
        bodies.clear(level);
        told = null;
        rocks = List.of();
        burst.clear();
        autopilot = null;
        overAt = Long.MAX_VALUE;
        SpaceRocks.over(this);
    }

    public static Vec3 toward(float bearing) {
        double turned = Math.toRadians(bearing);
        return new Vec3(-Math.sin(turned), 0, Math.cos(turned));
    }

    private static final class NothingTold implements RockBodies.Told {
        @Override
        public void real(RockReal told) {
        }

        @Override
        public void wornThrough(ServerLevel level, int id, int rock, Vec3 at, Vec3 way) {
        }
    }

    private final class WeatherTold implements RockBodies.Told {
        private final ServerLevel level;

        WeatherTold(ServerLevel level) {
            this.level = level;
        }

        @Override
        public void real(RockReal told) {
            SableFlight.Body body = autopilot == null ? null : SableFlight.body(autopilot);
            if (body != null) {
                show(level, body, told);
            }
        }

        @Override
        public void wornThrough(ServerLevel level, int id, int rock, Vec3 at, Vec3 way) {
            SpaceWeather.this.wornThrough(level, id, rock, at, way);
        }
    }

    private static void show(ServerLevel level, SableFlight.Body body, CustomPacketPayload shown) {
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceTo(body.centre()) <= SHOWN_WITHIN) {
                PacketDistributor.sendToPlayer(player, shown);
            }
        }
    }

    private static void say(ServerLevel level, List<ServerPlayer> aboard, Holder<SoundEvent> sound, SoundSource source) {
        long soundSeed = level.getRandom().nextLong();
        for (ServerPlayer player : aboard) {
            player.connection.send(new ClientboundSoundEntityPacket(sound, source, player, 1.0F, 1.0F, soundSeed));
        }
    }
}
