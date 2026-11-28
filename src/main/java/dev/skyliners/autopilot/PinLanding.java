package dev.skyliners.autopilot;

import dev.skyliners.airport.Runways;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class PinLanding {
    enum Stage {
        SEARCHING, ENTRY, FINAL, LANDING
    }

    enum Event {
        NONE, FOUND, NOWHERE, FINAL, FLARE, MISSED
    }

    record Guide(double heading, double altitude, double climb, double aboveRunway, boolean onFinal) {
    }

    private static final double THRESHOLD_MARGIN = 4;
    private static final double OVERHEAD = 150;
    private static final double SURVEY_REACH = 600;
    static final double APPROACH_HEIGHT = 60;
    private static final double TERRAIN_CLEARANCE = 40;
    private static final double LOOK_AHEAD = 200;
    private static final double LOOK_STEP = 10;
    private static final int LOOK_TICKS = 10;
    private static final double FINAL_SETTLE = 600;
    private static final double TURN_ROOM = 3;
    private static final double ENTRY_CAPTURE = 300;
    private static final double LOOKAHEAD_AIR = 300;
    private static final double LOOKAHEAD_FLARE = 150;
    private static final double LOOKAHEAD_GROUND = 60;
    private static final double MAX_INTERCEPT = 45;
    private static final double LINED_UP = RunwayCheck.CENTRE_LINE_TOLERANCE;
    private static final double LINED_UP_HEADING = 10;
    private static final double TOO_HIGH = 15;

    private final GroundSurvey ground = new GroundSurvey();
    private final AirlinerShape shape = new AirlinerShape();
    private final RunwaySearch search = new RunwaySearch();
    private Stage stage = Stage.SEARCHING;
    @Nullable
    private Runway runway;
    private int pinX = Integer.MIN_VALUE;
    private int pinZ = Integer.MIN_VALUE;
    private double circle;
    private boolean laid;
    private boolean overflown;
    private boolean outbound;
    private double outboundHeading;
    private boolean toldNowhere;
    private boolean viaTurn;
    private double turnSide;
    private double turnRoom;
    private double entryStart;
    private boolean planned;
    private double landAhead = Double.NaN;

    Stage stage() {
        return stage;
    }

    @Nullable
    Runway runway() {
        return runway;
    }

    boolean laid() {
        return laid;
    }

    boolean landing() {
        return stage == Stage.LANDING && runway != null;
    }

    boolean onFinal() {
        return stage == Stage.FINAL;
    }

    void aim(int x, int z, double radius) {
        circle = radius;
        ground.aim(x, z);
        if (x == pinX && z == pinZ) {
            return;
        }
        pinX = x;
        pinZ = z;
        overflown = false;
        outbound = false;
        abandon();
    }

    void abandon() {
        stage = Stage.SEARCHING;
        runway = null;
        laid = false;
        toldNowhere = false;
        search.restart();
    }

    void resume(Runway saved, boolean wasLaid, Stage at, int x, int z) {
        laid = wasLaid;
        pinX = x;
        pinZ = z;
        runway = saved;
        stage = at;
        planned = false;
    }

    Event tick(ServerLevel level, BlockPos autopilot, Direction nose, SableFlight.State state, double radio, double wheels, double speed) {
        shape.measure(level, autopilot, nose);
        ground.tick(level, state.position());
        if (stage == Stage.ENTRY && !planned) {
            startEntry(state, speed);
        }
        if (stage == Stage.ENTRY && level.getGameTime() % LOOK_TICKS == 0) {
            landAhead = highestAhead(level, state);
        }
        return switch (stage) {
            case SEARCHING -> landOnLaid(level, state, speed) ? Event.FOUND : search(state, speed);
            case ENTRY -> entry(state);
            case FINAL -> fin(state, radio, wheels, speed);
            case LANDING -> Event.NONE;
        };
    }

    private boolean landOnLaid(ServerLevel level, SableFlight.State state, double speed) {
        if (!shape.measured()) {
            return false;
        }
        Runways.Built built = Runways.near(level, pinX + 0.5, pinZ + 0.5, circle);
        Runway onto = built != null ? onto(built, state.heading(), speed) : null;
        if (onto == null) {
            return false;
        }
        runway = onto;
        laid = true;
        startEntry(state, speed);
        return true;
    }

    @Nullable
    private Runway onto(Runways.Built built, double heading, double speed) {
        double rollout = RunwayCheck.rollout(speed);
        double touchdown = RunwayCheck.TOUCHDOWN_SCATTER - shape.gearRear() + THRESHOLD_MARGIN;
        if (touchdown + RunwayCheck.TOUCHDOWN_SCATTER + rollout + shape.gearFront() > built.length()) {
            return null;
        }
        Direction forward = built.along();
        double toStart = Math.abs(Mth.wrapDegrees(forward.toYRot() - heading));
        boolean fromStart = toStart <= Math.abs(Mth.wrapDegrees(forward.getOpposite().toYRot() - heading));
        Direction way = fromStart ? forward : forward.getOpposite();
        int fromThreshold = fromStart ? 0 : built.length() - 1;
        double x = built.start().getX() + 0.5 + forward.getStepX() * fromThreshold + way.getStepX() * touchdown;
        double z = built.start().getZ() + 0.5 + forward.getStepZ() * fromThreshold + way.getStepZ() * touchdown;
        return new Runway(x, z, way.toYRot(), built.elevation(), rollout);
    }

    private Event search(SableFlight.State state, double speed) {
        double distance = Math.hypot(pinX + 0.5 - state.position().x, pinZ + 0.5 - state.position().z);
        if (distance < OVERHEAD && !outbound) {
            overflown = true;
            outbound = true;
            outboundHeading = state.heading();
        } else if (distance > SURVEY_REACH) {
            outbound = false;
        }
        if (!shape.measured()) {
            return Event.NONE;
        }
        RunwaySearch.Outcome outcome = search.step(ground, shape, pinX, pinZ, speed, overflown);
        if (outcome == RunwaySearch.Outcome.FOUND) {
            runway = search.found();
            startEntry(state, speed);
            return Event.FOUND;
        }
        if (outcome == RunwaySearch.Outcome.NOWHERE && !toldNowhere) {
            toldNowhere = true;
            return Event.NOWHERE;
        }
        return Event.NONE;
    }

    private void startEntry(SableFlight.State state, double speed) {
        stage = Stage.ENTRY;
        planned = true;
        Vec3 at = state.position();
        entryStart = -entryDistance(speed);
        viaTurn = runway.along(at) > entryStart;
        turnSide = runway.across(at) >= 0 ? 1 : -1;
        double radius = speed * speed / (Math.max(1, state.gravity()) * Math.tan(Math.toRadians(AutopilotBlockEntity.MAX_BANK)));
        turnRoom = TURN_ROOM * radius;
    }

    private Event entry(SableFlight.State state) {
        Vec3 at = state.position();
        if (viaTurn && runway.along(at) < entryStart - turnRoom / 2) {
            viaTurn = false;
        }
        if (viaTurn) {
            return Event.NONE;
        }
        Vec3 entry = runway.point(entryStart, 0);
        boolean near = Math.hypot(entry.x - at.x, entry.z - at.z) < ENTRY_CAPTURE;
        if (!near && runway.along(at) < entryStart) {
            return Event.NONE;
        }
        stage = Stage.FINAL;
        return Event.FINAL;
    }

    private Event fin(SableFlight.State state, double radio, double wheels, double speed) {
        Vec3 at = state.position();
        double flareStart = -horizontal(state) * flareTime();
        double along = runway.along(at);
        double above = wheels - runway.elevation();
        if (along < flareStart && Math.min(radio, above) >= AutopilotBlockEntity.FLARE_HEIGHT) {
            return Event.NONE;
        }
        boolean linedUp = Math.abs(runway.across(at)) <= LINED_UP
            && Math.abs(Mth.wrapDegrees(runway.heading() - state.heading())) <= LINED_UP_HEADING;
        boolean onTime = along > flareStart - RunwayCheck.TOUCHDOWN_SCATTER && above < AutopilotBlockEntity.FLARE_HEIGHT + TOO_HIGH;
        if (linedUp && onTime) {
            stage = Stage.LANDING;
            return Event.FLARE;
        }
        startEntry(state, speed);
        return Event.MISSED;
    }

    Guide guide(SableFlight.State state, double radio, double wheels, double cruise, boolean onGround) {
        Vec3 at = state.position();
        return switch (stage) {
            case SEARCHING -> new Guide(outbound ? outboundHeading : headingTo(at, pinX + 0.5, pinZ + 0.5), cruise, Double.NaN, Double.NaN, false);
            case ENTRY -> new Guide(entryHeading(at), entryAltitude(at.y, radio, wheels, cruise), Double.NaN, Double.NaN, false);
            case FINAL -> new Guide(centreLine(at, LOOKAHEAD_AIR), at.y, glide(state, wheels), wheels - runway.elevation(), true);
            case LANDING -> new Guide(centreLine(at, onGround ? LOOKAHEAD_GROUND : LOOKAHEAD_FLARE), cruise, Double.NaN,
                wheels - runway.elevation(), false);
        };
    }

    private double entryHeading(Vec3 at) {
        Vec3 aim = viaTurn ? runway.point(entryStart - turnRoom, turnSide * turnRoom) : runway.point(entryStart, 0);
        return headingTo(at, aim.x, aim.z);
    }

    private double entryAltitude(double y, double radio, double wheels, double cruise) {
        double wheelsUnder = y - wheels;
        double approach = runway.elevation() + APPROACH_HEIGHT + wheelsUnder;
        double land = Double.isNaN(landAhead) ? wheels - radio : Math.max(wheels - radio, landAhead);
        double terrain = land + TERRAIN_CLEARANCE + wheelsUnder;
        return Math.max(Math.min(cruise, approach), terrain);
    }

    private static double highestAhead(ServerLevel level, SableFlight.State state) {
        Vec3 way = new Vec3(state.velocity().x, 0, state.velocity().z);
        if (way.lengthSqr() < 1) {
            return Double.NaN;
        }
        way = way.normalize();
        double highest = Double.NaN;
        for (double ahead = LOOK_STEP; ahead <= LOOK_AHEAD; ahead += LOOK_STEP) {
            Vec3 at = state.position().add(way.scale(ahead));
            BlockPos column = BlockPos.containing(at.x, 0, at.z);
            if (level.hasChunkAt(column)) {
                double top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
                highest = Double.isNaN(highest) ? top : Math.max(highest, top);
            }
        }
        return highest;
    }

    private double glide(SableFlight.State state, double wheels) {
        double speed = horizontal(state);
        double flareStart = -speed * flareTime();
        double toFlare = Math.max(0, flareStart - runway.along(state.position()));
        double slope = AutopilotBlockEntity.FLARE_HEIGHT + toFlare * AutopilotBlockEntity.LANDING_SINK_RATE / speed;
        double path = Math.min(slope, APPROACH_HEIGHT);
        double sinking = slope < APPROACH_HEIGHT ? AutopilotBlockEntity.LANDING_SINK_RATE : 0;
        double above = wheels - runway.elevation();
        return Mth.clamp(AutopilotBlockEntity.HEIGHT_GAIN * (path - above) - sinking,
            -AutopilotBlockEntity.MAX_SINK_RATE, AutopilotBlockEntity.MAX_CLIMB_RATE);
    }

    private double centreLine(Vec3 at, double lookahead) {
        double intercept = Math.toDegrees(Math.atan2(runway.across(at), lookahead));
        return runway.heading() - Mth.clamp(intercept, -MAX_INTERCEPT, MAX_INTERCEPT);
    }

    private static double headingTo(Vec3 at, double x, double z) {
        return Math.toDegrees(Math.atan2(-(x - at.x), z - at.z));
    }

    private static double horizontal(SableFlight.State state) {
        return Math.max(1, Math.hypot(state.velocity().x, state.velocity().z));
    }

    private static double entryDistance(double speed) {
        double glide = (APPROACH_HEIGHT - AutopilotBlockEntity.FLARE_HEIGHT) / AutopilotBlockEntity.LANDING_SINK_RATE;
        return speed * (flareTime() + glide) + FINAL_SETTLE;
    }

    static double flareTime() {
        double knee = AutopilotBlockEntity.TOUCHDOWN_SINK / AutopilotBlockEntity.FLARE_GAIN;
        double steady = knee / AutopilotBlockEntity.TOUCHDOWN_SINK;
        return steady + Math.log(AutopilotBlockEntity.FLARE_HEIGHT / knee) / AutopilotBlockEntity.FLARE_GAIN;
    }

    static double wheelHeight(double before, double speed) {
        double seconds = before / Math.max(1, speed);
        double knee = AutopilotBlockEntity.TOUCHDOWN_SINK / AutopilotBlockEntity.FLARE_GAIN;
        double steady = knee / AutopilotBlockEntity.TOUCHDOWN_SINK;
        if (seconds <= steady) {
            return AutopilotBlockEntity.TOUCHDOWN_SINK * seconds;
        }
        double flare = flareTime();
        if (seconds <= flare) {
            return knee * Math.exp(AutopilotBlockEntity.FLARE_GAIN * (seconds - steady));
        }
        return AutopilotBlockEntity.FLARE_HEIGHT + AutopilotBlockEntity.LANDING_SINK_RATE * (seconds - flare);
    }
}
