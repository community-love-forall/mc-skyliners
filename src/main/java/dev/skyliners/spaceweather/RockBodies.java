package dev.skyliners.spaceweather;

import com.mojang.logging.LogUtils;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.slf4j.Logger;

final class RockBodies {
    private static final double REAL_WITHIN = 240;
    private static final double LET_GO_PAST = 50;
    private static final int MOST_AT_ONCE = 24;
    private static final double SHOWN_MARGIN = 30;
    private static final double SHAPED_AHEAD = 5;
    private static final int LAID_A_TICK = 5000;
    private static final double ROOM_ROUND_HER = 30;
    private static final int RETOLD_EVERY = 40;
    private static final double STRUCK_BY = 2.5;
    private static final double MET_HER_WITHIN = 8;
    private static final double DRIFTS_OFF = 8;
    private static final double WORN_THROUGH_SHARE = 0.2;
    private static final double LIGHTEST_PIECE = 1.5;
    private static final int PIECE_LASTS = 300;
    private static final double CRACKS_FROM = 500;
    private static final double CRACK_OFF_MIDDLE = 0.35;
    private static final double CRACK_CENTRED = 1;
    private static final double CRACK_WIDE = 3;
    private static final double APART = 20;
    private static final double TUMBLE = 25;
    private static final int CRACK_SETTLES = 5;
    private static final double LAID_ABOVE = 1000;
    private static final double LAID_APART = 100;
    private static final int PIECE_NUMBERS = 20_000;

    record Flight(int id, long seed, double size, Vec3 at, Vec3 velocity, Quaternionf turned, Vec3 spin) {
    }

    interface Told {
        void real(RockReal told);

        void wornThrough(ServerLevel level, int id, int rock, Vec3 at, Vec3 way);
    }

    private static final class Body {
        final int id;
        final int rock;
        final UUID body;
        double size;
        double wholeMass;
        double ownMass;
        Vec3 velocity;
        boolean struck;
        boolean cracking;
        int settling;
        boolean metHer;
        Vec3 metAt = Vec3.ZERO;
        boolean landed;
        Vec3 shotWay = Vec3.ZERO;
        Vec3 lastCentre;

        Body(int id, int rock, UUID body, double size, Vec3 velocity) {
            this.id = id;
            this.rock = rock;
            this.body = body;
            this.size = size;
            this.velocity = velocity;
        }

        RockReal told(long startedAt, RockReal.Stage stage) {
            return new RockReal(startedAt, id, body, stage, (float) size);
        }

        Body side(int number, UUID side, double across, double mass, Vec3 moving) {
            Body made = new Body(number, rock, side, across, moving);
            made.wholeMass = wholeMass;
            made.ownMass = mass;
            made.struck = true;
            made.landed = landed;
            made.shotWay = shotWay;
            made.settling = CRACK_SETTLES;
            return made;
        }
    }

    private record Crack(Body body, SableFlight.Halves halves, SableFlight.RockMaking kept, SableFlight.RockMaking broken, Vec3 out,
                         Vec3 along) {
    }

    private static final class Making {
        final SableFlight.RockMaking making;
        Flight flight;

        Making(SableFlight.RockMaking making, Flight flight) {
            this.making = making;
            this.flight = flight;
        }
    }

    private record Piece(UUID body, long lastsUntil) {
    }

    private static final Logger LOGGER = LogUtils.getLogger();

    private final Told told;
    private final long startedAt;
    private final Map<Integer, Body> bodies = new HashMap<>();
    private final Map<Integer, CompletableFuture<Map<BlockPos, BlockState>>> shaping = new HashMap<>();
    private final Map<Integer, Making> making = new HashMap<>();
    private final Set<Integer> done = new HashSet<>();
    private final List<Piece> pieces = new ArrayList<>();
    private final List<Crack> cracks = new ArrayList<>();
    private final Set<UUID> notRock = new HashSet<>();
    private int laidLeft;
    private int nextPiece = PIECE_NUMBERS;
    private double farthestMade;
    private boolean over;

    RockBodies(Told told, long startedAt) {
        this.told = told;
        this.startedAt = startedAt;
    }

    private static double shapedWithin(double speed) {
        return REAL_WITHIN + speed * SHAPED_AHEAD;
    }

    private static double letGoBeyond() {
        return Math.min(REAL_WITHIN + LET_GO_PAST, SableFlight.bodiesShownWithin() - SHOWN_MARGIN);
    }

    private static double realWithin(double herReach) {
        double limit = letGoBeyond() - LET_GO_PAST;
        return limit > herReach + ROOM_ROUND_HER ? limit : 0;
    }

    boolean wanted(int id, Vec3 at, double speed, Vec3 herMiddle) {
        return !done.contains(id) && !bodies.containsKey(id) && at.distanceTo(herMiddle) < shapedWithin(speed);
    }

    void approach(ServerLevel level, Vec3 herMiddle, double herReach, Flight flight) {
        Making laying = making.get(flight.id());
        if (laying != null) {
            laying.flight = flight;
            return;
        }
        if (!shaping.containsKey(flight.id())) {
            shaping.put(flight.id(), CompletableFuture.supplyAsync(() -> RockCells.of(flight.size(), flight.seed()), Util.backgroundExecutor()));
        }
        if (flight.at().distanceTo(herMiddle) >= realWithin(herReach) || bodies.size() + making.size() >= MOST_AT_ONCE) {
            return;
        }
        CompletableFuture<Map<BlockPos, BlockState>> shape = shaping.get(flight.id());
        if (shape.isCompletedExceptionally()) {
            LOGGER.warn("A space rock's shape could not be worked out, so it is only drawn");
            shaping.remove(flight.id());
            done.add(flight.id());
        } else if (shape.isDone()) {
            farthestMade = Math.max(farthestMade, flight.at().distanceTo(herMiddle));
            start(level, flight, shape.join());
        }
    }

    double farthestMade() {
        return farthestMade;
    }

    private void start(ServerLevel level, Flight flight, Map<BlockPos, BlockState> blocks) {
        shaping.remove(flight.id());
        SableFlight.RockMaking laying = SableFlight.makeRock(level, flight.at(), blocks);
        if (laying == null) {
            done.add(flight.id());
            return;
        }
        Making started = new Making(laying, flight);
        laidLeft -= laying.lay(Math.max(1, laidLeft));
        if (laying.laid()) {
            release(level, started);
        } else {
            making.put(flight.id(), started);
        }
    }

    void tick(ServerLevel level, AABB herBox, Vec3 herMiddle, long now) {
        pieces(level, herMiddle, now);
        lay(level);
        crackOn(level);
        Iterator<Body> each = bodies.values().iterator();
        while (each.hasNext()) {
            Body body = each.next();
            if (!coast(level, herBox, body) || !wearing(level, body) || letGo(level, herMiddle, body)) {
                each.remove();
            }
        }
        if (now % RETOLD_EVERY == 0) {
            retell();
        }
    }

    private void retell() {
        for (Body body : bodies.values()) {
            told.real(body.told(startedAt, RockReal.Stage.BODY));
        }
    }

    private void lay(ServerLevel level) {
        laidLeft = LAID_A_TICK;
        Iterator<Making> each = making.values().iterator();
        while (each.hasNext() && laidLeft > 0) {
            Making laying = each.next();
            laidLeft -= laying.making.lay(laidLeft);
            if (laying.making.laid()) {
                each.remove();
                release(level, laying);
            }
        }
    }

    private void release(ServerLevel level, Making laying) {
        Flight flight = laying.flight;
        UUID body = laying.making.release(flight.at(), new Quaterniond(flight.turned()), flight.velocity(), flight.spin());
        if (body == null) {
            done.add(flight.id());
            return;
        }
        Body made = new Body(flight.id(), flight.id(), body, flight.size(), flight.velocity());
        made.wholeMass = SableFlight.massOf(level, body);
        made.ownMass = made.wholeMass;
        bodies.put(flight.id(), made);
        told.real(made.told(startedAt, RockReal.Stage.BODY));
    }

    private boolean coast(ServerLevel level, AABB herBox, Body body) {
        Vec3 middle = SableFlight.rockCentre(level, body.body);
        if (middle == null) {
            vanished(level, body);
            return false;
        }
        body.lastCentre = middle;
        Vec3 velocity = SableFlight.rockVelocity(level, body.body);
        if (body.settling > 0) {
            body.settling--;
            body.velocity = velocity;
        } else if (velocity.distanceTo(body.velocity) > STRUCK_BY) {
            body.struck = true;
            met(body, herBox, middle);
            body.velocity = velocity;
        }
        if (body.struck && nearHer(herBox, body, middle)) {
            if (!over) {
                body.velocity = velocity;
                return SableFlight.holdUpRock(level, body.body);
            }
            body.velocity = offHer(herBox, middle);
        }
        SableFlight.setRockVelocity(level, body.body, body.velocity);
        return true;
    }

    private static Vec3 offHer(AABB herBox, Vec3 middle) {
        Vec3 away = middle.subtract(herBox.getCenter());
        return (away.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : away.normalize()).scale(DRIFTS_OFF);
    }

    private static boolean nearHer(AABB herBox, Body body, Vec3 middle) {
        return herBox.inflate(body.size / 2 + MET_HER_WITHIN).contains(middle);
    }

    private static void met(Body body, AABB herBox, Vec3 middle) {
        if (!body.landed && !body.metHer && nearHer(herBox, body, middle)) {
            body.metHer = true;
            body.metAt = body.velocity;
        }
    }

    private void vanished(ServerLevel level, Body body) {
        done.add(body.id);
        if (body.struck && body.lastCentre != null) {
            told.wornThrough(level, body.id, body.rock, body.lastCentre, body.shotWay);
        } else {
            told.real(body.told(startedAt, RockReal.Stage.GONE));
        }
    }

    private boolean wearing(ServerLevel level, Body body) {
        double mass = SableFlight.massOf(level, body.body);
        if (!body.struck || !(body.ownMass > 0) || Double.isNaN(mass) || mass > body.ownMass * WORN_THROUGH_SHARE) {
            return true;
        }
        Vec3 middle = SableFlight.rockCentre(level, body.body);
        SableFlight.removeRock(level, body.body);
        done.add(body.id);
        if (middle != null) {
            told.wornThrough(level, body.id, body.rock, middle, body.shotWay);
        }
        return false;
    }

    private boolean letGo(ServerLevel level, Vec3 herMiddle, Body body) {
        Vec3 middle = SableFlight.rockCentre(level, body.body);
        if (middle != null && middle.distanceTo(herMiddle) < letGoBeyond()) {
            return false;
        }
        SableFlight.removeRock(level, body.body);
        done.add(body.id);
        told.real(body.told(startedAt, body.struck ? RockReal.Stage.GONE : RockReal.Stage.DRAWN));
        return true;
    }

    private void pieces(ServerLevel level, Vec3 herMiddle, long now) {
        for (UUID piece : SableFlight.rockPieces(level, ids(), notRock)) {
            if (SableFlight.massOf(level, piece) < LIGHTEST_PIECE) {
                SableFlight.removeRock(level, piece);
            } else {
                SableFlight.markRock(level, piece);
                pieces.add(new Piece(piece, now + PIECE_LASTS));
            }
        }
        pieces.removeIf(piece -> pieceOver(level, herMiddle, piece, now));
    }

    private boolean pieceOver(ServerLevel level, Vec3 herMiddle, Piece piece, long now) {
        Vec3 middle = SableFlight.rockCentre(level, piece.body());
        boolean over = middle == null || now >= piece.lastsUntil() || middle.distanceTo(herMiddle) > letGoBeyond();
        if (over) {
            SableFlight.removeRock(level, piece.body());
            return true;
        }
        SableFlight.holdUpRock(level, piece.body());
        return false;
    }

    Set<UUID> ids() {
        Set<UUID> all = new HashSet<>();
        for (Body body : bodies.values()) {
            all.add(body.body);
        }
        for (Piece piece : pieces) {
            all.add(piece.body());
        }
        for (Making laying : making.values()) {
            all.add(laying.making.id());
        }
        for (Crack crack : cracks) {
            all.add(crack.kept().id());
            all.add(crack.broken().id());
        }
        return all;
    }

    boolean real(int rock) {
        for (Body body : bodies.values()) {
            if (body.rock == rock) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    Integer landing(int rock) {
        for (Body body : bodies.values()) {
            if (body.rock == rock && body.metHer && !body.landed) {
                body.metHer = false;
                body.landed = true;
                return body.id;
            }
        }
        return null;
    }

    Vec3 metAt(int id) {
        Body body = bodies.get(id);
        return body == null ? Vec3.ZERO : body.metAt;
    }

    boolean allLanded(int rock) {
        for (Body body : bodies.values()) {
            if (body.rock == rock && !body.landed) {
                return false;
            }
        }
        return true;
    }

    int rockOf(int id) {
        Body body = bodies.get(id);
        return body == null ? id : body.rock;
    }

    double massShare(ServerLevel level, int id) {
        Body body = bodies.get(id);
        double mass = body == null ? Double.NaN : SableFlight.massOf(level, body.body);
        return Double.isNaN(mass) || !(body.wholeMass > 0) ? 1 : Mth.clamp(mass / body.wholeMass, 0, 1);
    }

    @Nullable
    Vec3 centre(ServerLevel level, int id) {
        Body body = bodies.get(id);
        return body == null ? null : SableFlight.rockCentre(level, body.body);
    }

    double size(int id) {
        Body body = bodies.get(id);
        return body == null ? 0 : body.size;
    }

    Vec3 velocity(int id) {
        Body body = bodies.get(id);
        return body == null ? Vec3.ZERO : body.velocity;
    }

    int count() {
        return bodies.size();
    }

    Set<Integer> numbers() {
        return Set.copyOf(bodies.keySet());
    }

    @Nullable
    UUID body(int id) {
        Body body = bodies.get(id);
        return body == null ? null : body.body;
    }

    void aimAt(ServerLevel level, int id, Vec3 spot, double speed, Vec3 herVelocity) {
        Body body = bodies.get(id);
        if (body == null || body.struck) {
            return;
        }
        Vec3 middle = SableFlight.rockCentre(level, body.body);
        if (middle == null || spot.distanceToSqr(middle) < 1) {
            return;
        }
        Vec3 velocity = spot.subtract(middle).normalize().scale(speed).add(herVelocity);
        SableFlight.setRockVelocity(level, body.body, velocity);
        body.velocity = velocity;
    }

    boolean crack(ServerLevel level, UUID rock, Vec3 at, Vec3 way, RandomSource random) {
        Body body = byBody(rock);
        Vec3 middle = SableFlight.rockCentre(level, rock);
        double mass = SableFlight.massOf(level, rock);
        if (body == null || body.cracking || middle == null || !(mass >= CRACKS_FROM)) {
            return false;
        }
        Vec3 along = way.normalize();
        Vec3 off = at.subtract(middle);
        Vec3 aside = off.subtract(along.scale(off.dot(along)));
        Vec3 across = aside.length() > CRACK_CENTRED ? aside.normalize() : anyAcross(along, random);
        Vec3 through = middle.add(across.scale(Math.min(aside.length(), body.size / 2 * CRACK_OFF_MIDDLE)));
        SableFlight.Halves halves = SableFlight.rockHalves(level, rock, through, across, CRACK_WIDE);
        Vec3 laidAt = middle.add(0, LAID_ABOVE, 0);
        SableFlight.RockMaking kept = halves == null ? null : SableFlight.makeRock(level, laidAt, halves.kept());
        SableFlight.RockMaking broken = kept == null ? null : SableFlight.makeRock(level, laidAt.add(LAID_APART, 0, 0), halves.broken());
        if (broken == null) {
            if (kept != null) {
                SableFlight.removeRock(level, kept.id());
            }
            return false;
        }
        kept.lay(1);
        broken.lay(1);
        body.cracking = true;
        cracks.add(new Crack(body, halves, kept, broken, across.scale(halves.side()), along));
        return true;
    }

    private void crackOn(ServerLevel level) {
        Iterator<Crack> each = cracks.iterator();
        while (each.hasNext()) {
            Crack crack = each.next();
            laidLeft -= crack.kept().lay(Math.max(0, laidLeft));
            laidLeft -= crack.broken().lay(Math.max(0, laidLeft));
            if (crack.kept().laid() && crack.broken().laid()) {
                each.remove();
                split(level, crack);
            }
        }
    }

    private void split(ServerLevel level, Crack crack) {
        Body body = crack.body();
        Vec3 middle = SableFlight.rockCentre(level, body.body);
        Quaterniond turned = SableFlight.rockTurned(level, body.body);
        if (bodies.get(body.id) != body || middle == null || turned == null) {
            SableFlight.removeRock(level, crack.kept().id());
            SableFlight.removeRock(level, crack.broken().id());
            return;
        }
        Vec3 moving = SableFlight.rockVelocity(level, body.body);
        Vec3 spin = SableFlight.rockSpin(level, body.body);
        Vec3 keptAt = SableFlight.toWorld(level, Vec3.atLowerCornerOf(crack.halves().keptMiddle()));
        Vec3 brokenAt = SableFlight.toWorld(level, Vec3.atLowerCornerOf(crack.halves().brokenMiddle()));
        double brokenShare = crack.halves().broken().size() / (double) (crack.halves().broken().size() + crack.halves().kept().size());
        Vec3 tumble = crack.out().cross(crack.along()).normalize().scale(Math.toRadians(TUMBLE));
        Vec3 keptMoving = moving.add(spin.cross(keptAt.subtract(middle))).add(crack.out().scale(-APART * brokenShare));
        Vec3 brokenMoving = moving.add(spin.cross(brokenAt.subtract(middle))).add(crack.out().scale(APART * (1 - brokenShare)));
        double mass = SableFlight.massOf(level, body.body);
        SableFlight.removeRock(level, body.body);
        UUID kept = crack.kept().release(keptAt, turned, keptMoving, spin.subtract(tumble));
        UUID broken = crack.broken().release(brokenAt, turned, brokenMoving, spin.add(tumble));
        bodies.remove(body.id);
        if (kept == null && broken == null) {
            done.add(body.id);
            told.real(body.told(startedAt, RockReal.Stage.GONE));
        }
        if (kept != null) {
            sideMade(body.side(body.id, kept, crack.halves().keptSize(), mass * (1 - brokenShare), keptMoving));
        }
        if (broken != null) {
            sideMade(body.side(nextPiece++, broken, crack.halves().brokenSize(), mass * brokenShare, brokenMoving));
        }
    }

    private void sideMade(Body side) {
        bodies.put(side.id, side);
        told.real(side.told(startedAt, RockReal.Stage.BODY));
    }

    private static Vec3 anyAcross(Vec3 along, RandomSource random) {
        Vec3 side = Math.abs(along.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 first = along.cross(side).normalize();
        Vec3 second = along.cross(first);
        double turned = random.nextDouble() * Mth.TWO_PI;
        return first.scale(Math.cos(turned)).add(second.scale(Math.sin(turned)));
    }

    @Nullable
    private Body byBody(UUID rock) {
        for (Body body : bodies.values()) {
            if (body.body.equals(rock)) {
                return body;
            }
        }
        return null;
    }

    void shot(UUID rock, Vec3 way) {
        Body body = byBody(rock);
        if (body != null) {
            body.struck = true;
            body.shotWay = way;
        }
    }

    void over() {
        over = true;
    }

    boolean any() {
        return !bodies.isEmpty() || !making.isEmpty() || !cracks.isEmpty() || !pieces.isEmpty();
    }

    void clear(ServerLevel level) {
        bodies.values().forEach(body -> told.real(body.told(startedAt, RockReal.Stage.GONE)));
        SableFlight.rockPieces(level, ids(), notRock).forEach(piece -> SableFlight.removeRock(level, piece));
        ids().forEach(rock -> SableFlight.removeRock(level, rock));
        shaping.values().forEach(shape -> shape.cancel(false));
        bodies.clear();
        pieces.clear();
        making.clear();
        cracks.clear();
        shaping.clear();
        done.clear();
    }
}
