package dev.skyliners.turret;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.impact.ShipHits;
import dev.skyliners.spaceweather.SpaceRocks;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class CannonRocket extends Projectile {
    private static final double LAUNCH_SPEED = 0.5;
    private static final double TOP_SPEED = 3.0;
    private static final double THRUST = 0.2;
    private static final double DRIFT_KEPT = 0.9;
    public static final int BURN_TICKS = 80;
    private static final double TURN = 6;
    private static final double FUSE = 1.5;
    private static final double ROCK_TURN = 10;
    private static final double GRAZE = 0.3;
    private static final int PASSES_THROUGH = 8;
    private static final double PAST_HER = 0.75;
    private static final double BACK_OFF = 0.2;
    private static final double BLAST_SEEN = 160;
    private static final float BLAST_VOLUME = 6;
    private static final double DRAWN = 160;
    private static final int CARRIED_PAST_BURN = 20;

    private Vec3 heading = new Vec3(0, 0, 1);
    private double speed = LAUNCH_SPEED;
    private Vec3 drift = Vec3.ZERO;
    @Nullable
    private Entity target;
    @Nullable
    private SpaceRocks.Target rock;
    @Nullable
    private LaserCannonBlockEntity cannon;
    @Nullable
    private UUID her;
    private int flown;

    public static Consumer<CannonRocket> clientTicker = rocket -> { };

    public CannonRocket(EntityType<? extends CannonRocket> type, Level level) {
        super(type, level);
    }

    static void launch(ServerLevel level, LaserCannonBlockEntity cannon, @Nullable Entity gunner, Vec3 at, Vec3 way, Vec3 drift,
        @Nullable Entity target, @Nullable SpaceRocks.Target rock) {
        CannonRocket rocket = new CannonRocket(SkylinersRegistry.CANNON_ROCKET.get(), level);
        rocket.setOwner(gunner);
        rocket.cannon = cannon;
        rocket.her = SableFlight.bodyAt(level, cannon.getBlockPos());
        rocket.target = target;
        rocket.rock = rock;
        rocket.heading = way.normalize();
        rocket.drift = drift;
        rocket.setPos(at);
        rocket.setDeltaMovement(rocket.heading.scale(LAUNCH_SPEED).add(drift));
        rocket.face(rocket.heading);
        rocket.yRotO = rocket.getYRot();
        rocket.xRotO = rocket.getXRot();
        level.addFreshEntity(rocket);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        flown++;
        if (level().isClientSide) {
            if (burning()) {
                setPos(position().add(getDeltaMovement()));
            }
            clientTicker.accept(this);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        Vec3 from = position();
        home();
        speed = Math.min(TOP_SPEED, speed + THRUST);
        drift = drift.scale(DRIFT_KEPT);
        Vec3 step = heading.scale(speed).add(drift);
        Vec3 to = from.add(step);
        if (flown > BURN_TICKS || !level.isPositionEntityTicking(BlockPos.containing(to))) {
            goOff(from);
            return;
        }
        BlockHitResult wall = wallAhead(from, to);
        Vec3 mob = mobAhead(from, wall == null ? to : wall.getLocation());
        if (mob != null) {
            goOff(mob);
            return;
        }
        SpaceRocks.Hit struck = rockAhead(level, from, wall == null ? to : wall.getLocation());
        if (struck != null) {
            goOff(struck.at());
            SpaceRocks.blast(level, struck, step);
            return;
        }
        if (wall != null) {
            goOff(wall.getLocation().subtract(step.normalize().scale(BACK_OFF)));
            ShipHits.struck(level, wall.getBlockPos(), wall.getLocation(), step, ShipHits.Shot.ROCKET, her);
            SpaceRocks.blast(level, wall.getBlockPos(), wall.getLocation(), step);
            return;
        }
        setDeltaMovement(step);
        setPos(to);
        face(heading);
    }

    private void home() {
        if (rock != null) {
            homeOnRock();
            return;
        }
        if (target == null) {
            return;
        }
        if (!target.isAlive() || target.level() != level()) {
            target = null;
            return;
        }
        Vec3 toward = target.getBoundingBox().getCenter().subtract(position());
        if (toward.lengthSqr() > Mth.EPSILON) {
            heading = turned(heading, toward.normalize(), Math.toRadians(TURN));
        }
    }

    private void homeOnRock() {
        Vec3 middle = rock.centre((ServerLevel) level());
        if (middle == null) {
            rock = null;
            return;
        }
        Vec3 toward = middle.subtract(position());
        if (toward.lengthSqr() > Mth.EPSILON) {
            heading = turned(heading, toward.normalize(), Math.toRadians(ROCK_TURN));
        }
    }

    @Nullable
    private SpaceRocks.Hit rockAhead(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 step = to.subtract(from);
        double length = step.length();
        SpaceRocks.Hit met = length < Mth.EPSILON ? null : SpaceRocks.along(level, from, step, length);
        if (met != null || rock == null) {
            return met;
        }
        Vec3 middle = rock.centre(level);
        if (middle == null) {
            return null;
        }
        Vec3 nearest = nearestAlong(from, to, middle);
        return nearest.distanceTo(middle) <= rock.reach() + FUSE ? new SpaceRocks.Hit(rock.weather(), rock.rock(), nearest, from.distanceTo(nearest)) : null;
    }

    static Vec3 turned(Vec3 way, Vec3 toward, double most) {
        double angle = Math.acos(Mth.clamp(way.dot(toward), -1, 1));
        if (angle <= most) {
            return toward;
        }
        Vec3 axis = way.cross(toward);
        if (axis.lengthSqr() < Mth.EPSILON) {
            return way;
        }
        axis = axis.normalize();
        return way.scale(Math.cos(most)).add(axis.cross(way).scale(Math.sin(most))).normalize();
    }

    @Nullable
    private BlockHitResult wallAhead(Vec3 from, Vec3 to) {
        Vec3 at = from;
        for (int pass = 0; pass < PASSES_THROUGH; pass++) {
            BlockHitResult met = level().clip(new ClipContext(at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (met.getType() == HitResult.Type.MISS) {
                return null;
            }
            Vec3 there = SableFlight.toWorld(level(), met.getLocation());
            if (her == null || !her.equals(SableFlight.bodyAt(level(), met.getBlockPos()))) {
                return new BlockHitResult(there, met.getDirection(), met.getBlockPos(), met.isInside());
            }
            at = there.add(to.subtract(from).normalize().scale(PAST_HER));
            if (to.subtract(at).dot(to.subtract(from)) <= 0) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private Vec3 mobAhead(Vec3 from, Vec3 to) {
        AABB swept = new AABB(from, to).inflate(Math.max(GRAZE, FUSE) + 1);
        Vec3 nearest = null;
        for (Entity mob : level().getEntities(this, swept, this::strikes)) {
            Vec3 met = meets(mob, from, to);
            if (met != null && (nearest == null || from.distanceToSqr(met) < from.distanceToSqr(nearest))) {
                nearest = met;
            }
        }
        return nearest;
    }

    @Nullable
    private Vec3 meets(Entity mob, Vec3 from, Vec3 to) {
        AABB box = mob.getBoundingBox().inflate(GRAZE);
        if (box.contains(from)) {
            return from;
        }
        Optional<Vec3> entered = box.clip(from, to);
        if (entered.isPresent()) {
            return entered.get();
        }
        if (mob != target) {
            return null;
        }
        Vec3 nearest = nearestAlong(from, to, box.getCenter());
        return nearest.distanceTo(box.getCenter()) <= FUSE ? nearest : null;
    }

    private static Vec3 nearestAlong(Vec3 from, Vec3 to, Vec3 point) {
        Vec3 way = to.subtract(from);
        double length = way.lengthSqr();
        double along = length < Mth.EPSILON ? 0 : Mth.clamp(point.subtract(from).dot(way) / length, 0, 1);
        return from.add(way.scale(along));
    }

    private boolean strikes(Entity entity) {
        boolean mob = entity instanceof Enemy && entity.isAlive() && !entity.isSpectator() && notAboard(entity);
        return mob || TurretBlast.throwsPlayer(entity, this::notAboard);
    }

    private boolean notAboard(Entity entity) {
        return cannon == null || cannon.isRemoved() || !Aboard.isAboard(entity, cannon);
    }

    private void goOff(Vec3 at) {
        ServerLevel level = (ServerLevel) level();
        setPos(at);
        TurretBlast.rocket(level, this, at, this::notAboard, SkylinersConfig.FREIGHTER_TURRET_BLASTS.get());
        level.playSound(null, at.x, at.y, at.z, SkylinersRegistry.CANNON_ROCKET_BLAST.get(), SoundSource.BLOCKS, BLAST_VOLUME,
            0.9F + random.nextFloat() * 0.2F);
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, BLAST_SEEN, new RocketBlast(at));
        discard();
    }

    private void face(Vec3 way) {
        setYRot((float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
        setXRot((float) (Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    public float flown(float partialTick) {
        return flown + partialTick;
    }

    public boolean burning() {
        return flown <= BURN_TICKS + CARRIED_PAST_BURN;
    }

    public Vec3 nose(float partialTick) {
        double turn = Math.toRadians(Mth.rotLerp(partialTick, yRotO, getYRot()));
        double tilt = Math.toRadians(Mth.lerp(partialTick, xRotO, getXRot()));
        return new Vec3(Math.sin(turn) * Math.cos(tilt), Math.sin(tilt), Math.cos(turn) * Math.cos(tilt));
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
        setDeltaMovement(x, y, z);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < DRAWN * DRAWN;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }
}
