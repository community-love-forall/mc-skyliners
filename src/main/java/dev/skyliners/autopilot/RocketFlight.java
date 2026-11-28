package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Announcement;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.spaceweather.SpaceWeather;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

public final class RocketFlight extends StandingFlight {
    private boolean systemsOut;
    private static final float COUNTDOWN_LOWEST = 0.5F;
    private static final float COUNTDOWN_VOLUME = 0.4F;
    private static final float RATCHET_VOLUME = 0.9F;
    private static final float KEY_VOLUME = 0.9F;
    private static final int BOOST_CALL_LONGEST = 50;
    private static final RocketControls UNTOUCHED = new RocketControls();

    private final RocketPilot pilot = new RocketPilot();
    private final RocketLaunchBlast launchBlast = new RocketLaunchBlast();
    private int countHeard;
    private final RocketSounds rocketSounds;
    private final LaunchCallouts launchCallouts = new LaunchCallouts();
    private int[] stories = new int[0];
    private boolean rooms = true;

    RocketFlight(Airtime airtime) {
        rocketSounds = new RocketSounds(airtime);
    }

    @Override
    public Craft craft() {
        return Craft.ROCKET;
    }

    public void configure(List<List<BlockPos>> bells, RocketPilot.Jets top, RocketPilot.Jets bottom, int[] stories,
                          boolean rooms) {
        this.stories = stories.clone();
        this.rooms = rooms;
        pilot.configure(bells, top, bottom);
    }

    public int[] stories() {
        return stories.clone();
    }

    public boolean rooms() {
        return rooms;
    }

    public RocketPilot.Report report() {
        return pilot.report();
    }

    public static float thrustOf(AutopilotBlockEntity autopilot) {
        RocketFlight rocket = autopilot.flight(RocketFlight.class);
        return rocket == null ? 0 : rocket.thrust();
    }

    public static RocketControls controlsOf(AutopilotBlockEntity autopilot) {
        RocketFlight rocket = autopilot.flight(RocketFlight.class);
        return rocket == null ? UNTOUCHED : rocket.controls();
    }

    public static int[] storiesOf(AutopilotBlockEntity autopilot) {
        RocketFlight rocket = autopilot.flight(RocketFlight.class);
        return rocket == null ? new int[0] : rocket.stories();
    }

    public static boolean roomsOf(AutopilotBlockEntity autopilot) {
        RocketFlight rocket = autopilot.flight(RocketFlight.class);
        return rocket == null || rocket.rooms();
    }

    public float thrust() {
        return rocketSounds.thrust();
    }

    public RocketControls controls() {
        return pilot.controls();
    }

    public RocketControls.Panel panel(AutopilotBlockEntity autopilot) {
        Level level = autopilot.getLevel();
        if (level == null) {
            return RocketControls.Panel.NONE;
        }
        AutopilotBlockEntity.Phase phase = autopilot.phase;
        boolean abortable = phase != AutopilotBlockEntity.Phase.OFF && RocketControls.abortable(phase, pilot.radio());
        boolean on = phase != AutopilotBlockEntity.Phase.OFF;
        return pilot.controls().panel(level.getGameTime(), phase, pilot.counted(), light(), abortable, on);
    }

    public static boolean control(AutopilotBlockEntity autopilot, RocketControls.Control control, ServerPlayer player) {
        RocketFlight rocket = autopilot.flight(RocketFlight.class);
        if (!(autopilot.getLevel() instanceof ServerLevel server) || rocket == null) {
            autopilot.thud();
            player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.not_rocket"), true);
            return false;
        }
        return rocket.work(server, autopilot, control, player);
    }

    private boolean work(ServerLevel server, AutopilotBlockEntity autopilot, RocketControls.Control control, ServerPlayer player) {
        AutopilotBlockEntity.Phase phase = autopilot.phase;
        BlockPos origin = autopilot.getBlockPos();
        SableFlight.State state = SableFlight.read(autopilot, autopilot.nose());
        boolean taken = switch (control) {
            case BOOST -> pilot.controls().boost(server, origin, player, phase, pilot.counted(), light());
            case STABILITY -> pilot.controls().stability(server, origin, player, phase, pilot.radio(), RocketPilot.across(state));
            case MODE -> pilot.controls().turn(server, origin, player, phase);
            case ABORT -> abort(server, autopilot, player, state);
            case KEY -> key(server, autopilot, player, state);
        };
        if (taken && control == RocketControls.Control.BOOST) {
            callBoost(server, autopilot, state);
        }
        if (pilot.controls().takeChanged()) {
            autopilot.changed();
        }
        return taken;
    }

    private void callBoost(ServerLevel level, AutopilotBlockEntity autopilot, @Nullable SableFlight.State state) {
        if (state != null && autopilot.quiet() && SkylinersConfig.ROCKET_CALLOUTS.get()) {
            autopilot.holdFloor(VoiceLength.ticks(SkylinersRegistry.LAUNCH_BOOST, BOOST_CALL_LONGEST));
            RocketSounds.overTheRadio(level, state.position(), SkylinersRegistry.LAUNCH_BOOST);
        }
    }

    private boolean abort(ServerLevel level, AutopilotBlockEntity autopilot, ServerPlayer player, @Nullable SableFlight.State state) {
        AutopilotBlockEntity.Phase phase = autopilot.phase;
        if (state == null || phase == AutopilotBlockEntity.Phase.OFF || !RocketControls.abortable(phase, pilot.radio())) {
            autopilot.thud();
            player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.abort_nothing"), true);
            return false;
        }
        if (phase == AutopilotBlockEntity.Phase.TAKEOFF && pilot.counted() < RocketPilot.COUNTDOWN) {
            return scrub(autopilot, player);
        }
        level.playSound(null, autopilot.getBlockPos(), SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.BLOCKS, RATCHET_VOLUME, 1.0F);
        boolean landing = phase == AutopilotBlockEntity.Phase.DESCENT || phase == AutopilotBlockEntity.Phase.LAND;
        pilot.landHere(state);
        autopilot.lateral = AutopilotBlockEntity.Lateral.HEADING;
        autopilot.landAtPin = false;
        if (landing) {
            autopilot.goAround(level);
        } else {
            pilot.holdHere();
            double floor = AutopilotBlockEntity.lowestAltitude(autopilot.runwayAltitude);
            autopilot.targetAltitude = Mth.clamp(RocketPilot.coastsTo(state), floor, Math.max(floor, autopilot.ceiling(level)));
            level.playSound(null, autopilot.getBlockPos(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, AutopilotBlockEntity.NOTE_VOLUME,
                AutopilotBlockEntity.NOTE_HIGH);
        }
        autopilot.changed();
        String said = landing ? "message.skyliners.rocket_controls.abort_go_around" : "message.skyliners.rocket_controls.abort_hold";
        player.displayClientMessage(Component.translatable(said, Math.round(autopilot.targetAltitude)), true);
        return true;
    }

    private boolean key(ServerLevel level, AutopilotBlockEntity autopilot, ServerPlayer player, @Nullable SableFlight.State state) {
        AutopilotBlockEntity.Phase phase = autopilot.phase;
        if (phase == AutopilotBlockEntity.Phase.TAKEOFF && pilot.counted() < RocketPilot.COUNTDOWN) {
            return scrub(autopilot, player);
        }
        boolean grounded = state == null || autopilot.radioAltitude(level, state) <= AutopilotBlockEntity.AIRBORNE;
        if (phase != AutopilotBlockEntity.Phase.OFF || !grounded) {
            autopilot.thud();
            player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.key_stuck"), true);
            return false;
        }
        level.playSound(null, autopilot.getBlockPos(), SoundEvents.VAULT_INSERT_ITEM, SoundSource.BLOCKS, KEY_VOLUME, 1.0F);
        AutopilotBlockEntity.Settings settings = keyed(level, autopilot, state);
        Component assembling = autopilot.assembleToFly(player, settings);
        player.displayClientMessage(assembling != null ? assembling : autopilot.set(SetAutopilot.Action.FLY, settings), true);
        return autopilot.phase != AutopilotBlockEntity.Phase.OFF || autopilot.assembling();
    }

    private boolean scrub(AutopilotBlockEntity autopilot, ServerPlayer player) {
        autopilot.disengage(SkylinersRegistry.ROCKET_SCRUB.get());
        player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.scrubbed"), true);
        return true;
    }

    private static AutopilotBlockEntity.Settings keyed(Level level, AutopilotBlockEntity autopilot, @Nullable SableFlight.State state) {
        AutopilotBlockEntity.Plan plan = autopilot.plan(level, state);
        AutopilotBlockEntity.Settings fresh = autopilot.offered(plan);
        boolean pinned = autopilot.lateral == AutopilotBlockEntity.Lateral.DESTINATION;
        int altitude = autopilot.targetAltitude >= AutopilotBlockEntity.lowestAltitude(plan.runway()) ? (int) Math.round(autopilot.targetAltitude)
            : fresh.altitude();
        return new AutopilotBlockEntity.Settings(fresh.speed(), altitude, fresh.heading(),
            pinned ? AutopilotBlockEntity.Lateral.DESTINATION : AutopilotBlockEntity.Lateral.HEADING, autopilot.circle,
            pinned ? BlockPos.containing(autopilot.orbitX, 0, autopilot.orbitZ) : fresh.destination(), false);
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
        return "message.skyliners.autopilot.no_engines";
    }

    @Override
    String assemblingKey() {
        return "message.skyliners.autopilot.assembling_rocket";
    }

    @Override
    String offKey() {
        return "message.skyliners.autopilot.off_rocket";
    }

    @Override
    List<BlockPos> links() {
        return pilot.links();
    }

    @Override
    void turn(Rotation turn) {
        pilot.turn(turn);
    }

    @Override
    void save(CompoundTag tag) {
        tag.put("Rocket", pilot.save());
    }

    @Override
    void load(CompoundTag tag, Rotation turn) {
        pilot.load(tag.getCompound("Rocket"), turn);
    }

    @Override
    void saveShared(CompoundTag tag) {
        if (stories.length > 0) {
            tag.putIntArray("RocketStories", stories);
            tag.putBoolean("RocketRooms", rooms);
        }
    }

    @Override
    void loadShared(CompoundTag tag) {
        stories = tag.getIntArray("RocketStories");
        rooms = !tag.contains("RocketRooms") || tag.getBoolean("RocketRooms");
    }

    @Override
    void saveShown(CompoundTag tag) {
        rocketSounds.saveShown(tag);
        pilot.controls().saveShown(tag);
    }

    @Override
    void loadShown(CompoundTag tag) {
        rocketSounds.loadShown(tag);
        pilot.controls().loadShown(tag);
    }

    @Override
    void engage(AutopilotBlockEntity autopilot, SableFlight.State state) {
        pilot.begin(state);
        countHeard = -1;
        launchCallouts.begin();
    }

    @Override
    void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        BlockPos origin = autopilot.getBlockPos();
        int wheelsBelow = autopilot.wheelsBelow;
        double radio = aloft(level, autopilot, flight);
        RocketPlumes.tick(level, flight, radio, wheelsBelow, pilot.report().thrust());
        RocketGroundFire.tick(level, flight, radio, wheelsBelow, pilot.report().thrust());
        RocketScorch.tick(level, flight, radio, wheelsBelow, pilot.report().thrust());
        launchBlast.tick(level, autopilot, flight, radio, wheelsBelow, pilot.report().thrust());
        if (systemsOut(level, autopilot)) {
            return;
        }
        AutopilotBlockEntity.Phase phase = autopilot.phase;
        boolean held = rocketSounds.holdsCountdown(phase, pilot.counted(), autopilot.quiet())
            || RocketPilot.countdownHeld(level, origin, phase, pilot.counted());
        if (phase != AutopilotBlockEntity.Phase.OFF && !held) {
            boolean toPin = autopilot.lateral == AutopilotBlockEntity.Lateral.DESTINATION;
            RocketPilot.Orders orders = new RocketPilot.Orders(phase, autopilot.targetAltitude, toPin, autopilot.orbitX, autopilot.orbitZ,
                spaceWeather().blowing());
            AutopilotBlockEntity.Phase next = pilot.fly(level, origin, orders, flight, radio, SableFlight.mass(autopilot));
            countDown(level, autopilot, flight);
            launchCallouts.watch(level, autopilot, phase, next, flight, radio);
            if (next == AutopilotBlockEntity.Phase.OFF) {
                pilot.stop(level, origin);
                autopilot.settle(level);
            } else {
                autopilot.advance(next, AutopilotBlockEntity.Phase.LAND);
            }
        }
        boolean shown = rocketSounds.tick(level, origin, pilot, autopilot.phase, autopilot);
        if (pilot.controls().takeChanged() || shown) {
            autopilot.changed();
        }
        watchArrival(autopilot, flight, radio);
    }

    private void countDown(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        int counted = pilot.counted();
        boolean second = counted == 1 || counted % SharedConstants.TICKS_PER_SECOND == 0;
        if (autopilot.phase != AutopilotBlockEntity.Phase.TAKEOFF || counted == countHeard || !second) {
            return;
        }
        countHeard = counted;
        if (counted == 1) {
            autopilot.announcements.letGo(Announcement.TAKEOFF);
        }
        rocketSounds.count(level, flight.position(), counted);
        float rising = (float) counted / RocketPilot.COUNTDOWN;
        BlockPos origin = autopilot.getBlockPos();
        if (counted >= RocketPilot.COUNTDOWN) {
            level.playSound(null, origin, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        } else if (counted > 0) {
            level.playSound(null, origin, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, COUNTDOWN_VOLUME, COUNTDOWN_LOWEST + rising);
        }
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

    @Override
    void stop(ServerLevel level, AutopilotBlockEntity autopilot) {
        pilot.stop(level, autopilot.getBlockPos());
    }

    @Override
    void landHere(AutopilotBlockEntity autopilot, SableFlight.State state) {
        pilot.landHere(state);
    }

    @Override
    String comingDownKey() {
        return "message.skyliners.autopilot.coming_down_rocket";
    }

    @Override
    String offOnceDownKey() {
        return "message.skyliners.autopilot.off_once_down_rocket";
    }

    @Override
    void goAround() {
        pilot.holdHere();
    }

    @Override
    Holder<SoundEvent> says(Holder<SoundEvent> announcement) {
        boolean arrival = announcement == SkylinersRegistry.ANNOUNCEMENT_ARRIVAL;
        return arrival ? SkylinersRegistry.ANNOUNCEMENT_ARRIVAL_ROCKET : announcement;
    }

    @Override
    Component modeSaid(AutopilotBlockEntity autopilot) {
        if (autopilot.lateral != AutopilotBlockEntity.Lateral.DESTINATION && pilot.holding()) {
            return Component.translatable("message.skyliners.autopilot.mode.rocket_hold");
        }
        return Component.translatable(autopilot.lateral == AutopilotBlockEntity.Lateral.DESTINATION ? "message.skyliners.autopilot.mode.rocket_pin"
            : "message.skyliners.autopilot.mode.rocket_back");
    }

    @Override
    int climb() {
        return SkylinersConfig.AUTOPILOT_CLIMB.get();
    }

    @Override
    double cruise() {
        return SkylinersConfig.AUTOPILOT_CRUISE_SPEED.get();
    }

    @Override
    double feetOverGround(Level level, AutopilotBlockEntity autopilot) {
        return RocketPilot.feetOverGround(level, autopilot.frame(), autopilot.wheelsBelow);
    }
}
