package dev.skyliners.entity;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.RoverBayBlockEntity;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.item.RoverRemoteItem;
import dev.skyliners.rover.RoverRoute;
import dev.skyliners.rover.RoverRoute.Leg;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class Rover extends Entity {
    public enum State {
        STOWED, LOWERING, OUT, HOISTING;

        static State named(String name) {
            for (State state : values()) {
                if (state.name().equals(name)) {
                    return state;
                }
            }
            return STOWED;
        }
    }

    public static final double RANGE = 96;
    public static final double DRIVER_REACH = 160;
    private static final double DRIVER_MARGIN = 24;
    private static final double SHORTEST_RANGE = 32;
    private static final int RANGE_LOOK = 100;

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Rover.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> LEG = SynchedEntityData.defineId(Rover.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<BlockPos> BAY = SynchedEntityData.defineId(Rover.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Float> HOOK = SynchedEntityData.defineId(Rover.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> MOVING = SynchedEntityData.defineId(Rover.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> RANGE_NOW = SynchedEntityData.defineId(Rover.class, EntityDataSerializers.FLOAT);

    public static final double TOP_SPEED = 0.3;
    private static final double REVERSE_SPEED = 0.15;
    private static final double ACCELERATION = 0.015;
    private static final double BRAKING = 0.04;
    private static final double TURN_RATE = 4.5;
    private static final double IN_WATER = 0.5;
    private static final double BUMPED = 0.5;
    private static final double GRAVITY = 0.08;
    private static final double AIR = 0.98;
    private static final double FASTEST_FALL = 2;
    private static final float STEP_UP = 1.0F;
    private static final double STILL = 0.01;
    private static final double NOT_TURNING = 0.1;
    private static final int INPUT_TIMEOUT = 10;
    private static final int HONK_TICKS = 12;
    private static final int LEFT_ALONE_LOOK = 20;
    private static final int HELD = 2;
    private static final int BAY_LOST = 40;
    private static final int ORPHAN_TICKS = 100;
    private static final int GONE_TICKS = 60 * 20;
    private static final double LOWERING = 0.2;
    private static final double HOISTING = 0.2;
    private static final double FETCHING = 0.4;
    private static final int LONGEST_DROP = 400;
    private static final int FEWEST_FETCH = 10;
    private static final int FEWEST_HOIST = 20;
    private static final double ARRIVED = 1.5;
    private static final double FULL_LOCK = 25;
    private static final double SLOW_DOWN = 4;
    private static final double CREEP_OFF = 60;
    private static final double CREEP = 0.15;
    private static final double LEAST_HOMING = 0.25;
    private static final int STUCK_LOOK = 20;
    private static final double PROGRESS = 0.3;
    private static final int STUCK_LOOKS = 4;
    private static final int HOMING_LIMIT = 60 * 20;
    private static final double GROUND_BELOW = 256;
    private static final double SNAP = 8;
    public static final double WHEEL_RADIUS = 0.3125;
    private static final float STEERING = 0.25F;

    public static Consumer<Rover> clientTicker = rover -> { };

    @Nullable
    private Direction out;
    private double open;
    @Nullable
    private Vec3 home;
    private int unheld;
    private int orphaned;
    private long tickedAt = Long.MIN_VALUE;
    private int legTicks;
    private int legLength;
    @Nullable
    private List<Vec3> hoistPath;
    private float hoistYaw;
    private boolean snapping;

    private float forward;
    private float turn;
    private boolean honk;
    private long heardAt = Long.MIN_VALUE;
    @Nullable
    private UUID driver;
    private boolean driven;
    private boolean honkHeld;
    private long honkReady;
    private double speed;
    private boolean homing;
    private boolean forced;
    private boolean homeOnceDown;
    private int homingTicks;
    private int stuckLooks;
    private double lastDistance = Double.MAX_VALUE;

    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private float lerpYRot;
    private int lerpSteps;
    private float wheelTurn;
    private float lastWheelTurn;
    private float steer;
    private float lastSteer;

    public Rover(EntityType<? extends Rover> type, Level level) {
        super(type, level);
    }

    public static Rover stowedIn(Level level, BlockPos bay, Direction out) {
        Rover rover = new Rover(SkylinersRegistry.ROVER.get(), level);
        rover.entityData.set(BAY, bay);
        rover.out = out;
        rover.moveTo(RoverRoute.cradle(bay, out), out.toYRot(), 0);
        return rover;
    }

    @Nullable
    public static Rover find(Level level, @Nullable UUID id) {
        return id != null && level instanceof ServerLevel server && server.getEntity(id) instanceof Rover rover && !rover.isRemoved() ? rover : null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, (byte) State.STOWED.ordinal());
        builder.define(LEG, (byte) Leg.WAIT_DOOR.ordinal());
        builder.define(BAY, BlockPos.ZERO);
        builder.define(HOOK, -1F);
        builder.define(MOVING, false);
        builder.define(RANGE_NOW, (float) RANGE);
    }

    public State state() {
        return State.values()[Mth.clamp(entityData.get(STATE), 0, State.values().length - 1)];
    }

    private void setState(State state) {
        entityData.set(STATE, (byte) state.ordinal());
    }

    public Leg leg() {
        return Leg.values()[Mth.clamp(entityData.get(LEG), 0, Leg.values().length - 1)];
    }

    private void setLeg(Leg leg) {
        entityData.set(LEG, (byte) leg.ordinal());
        legTicks = 0;
        legLength = 0;
    }

    public BlockPos bay() {
        return entityData.get(BAY);
    }

    public float hook() {
        return entityData.get(HOOK);
    }

    public boolean moving() {
        return entityData.get(MOVING);
    }

    public boolean withinReach(Player player) {
        double reach = driverReach();
        return player.position().distanceToSqr(SableFlight.toWorld(level(), position())) <= reach * reach;
    }

    public double range() {
        return entityData.get(RANGE_NOW);
    }

    private double driverReach() {
        return level().getServer() == null ? DRIVER_REACH : Math.min(DRIVER_REACH, level().getServer().getPlayerList().getViewDistance() * 16.0);
    }

    private void lookAtRange(ServerLevel level) {
        int chunks = Math.min(level.getServer().getPlayerList().getViewDistance(), level.getServer().getPlayerList().getSimulationDistance());
        entityData.set(RANGE_NOW, (float) Mth.clamp((chunks - 1) * 16.0 - DRIVER_MARGIN, SHORTEST_RANGE, RANGE));
    }

    public boolean onTheHook() {
        return (state() == State.LOWERING || state() == State.HOISTING) && leg().hooked();
    }

    public float wheelTurn(float partialTick) {
        return Mth.lerp(partialTick, lastWheelTurn, wheelTurn);
    }

    public float steer(float partialTick) {
        return Mth.lerp(partialTick, lastSteer, steer);
    }

    public void hold(ServerLevel level, BlockPos bay, Direction out, double open) {
        entityData.set(BAY, bay);
        this.out = out;
        this.open = open;
        home = SableFlight.toWorld(level, RoverRoute.hinge(bay));
        unheld = 0;
        orphaned = 0;
    }

    public boolean deploy() {
        if (state() != State.STOWED) {
            return false;
        }
        setState(State.LOWERING);
        setLeg(Leg.WAIT_DOOR);
        homeOnceDown = false;
        return true;
    }

    public void comeHome(boolean forced) {
        if (state() == State.LOWERING) {
            homeOnceDown = true;
            this.forced |= forced;
            return;
        }
        if (state() != State.OUT) {
            return;
        }
        if (!homing) {
            homingTicks = 0;
            stuckLooks = 0;
            lastDistance = Double.MAX_VALUE;
        }
        homing = true;
        this.forced |= forced;
    }

    public void release() {
        forced = false;
    }

    public void stowNow() {
        setState(State.STOWED);
        homing = false;
        forced = false;
        homeOnceDown = false;
        placeStowed();
    }

    public boolean ticking(ServerLevel level) {
        return level.getGameTime() - tickedAt <= HELD;
    }

    public void drive(ServerPlayer player, float forward, float turn, boolean honk) {
        this.forward = forward;
        this.turn = turn;
        this.honk = honk;
        heardAt = level().getGameTime();
        driver = player.getUUID();
        if (state() != State.OUT) {
            return;
        }
        if (!driven) {
            driven = true;
            heard(SkylinersRegistry.ROVER_START.get());
        }
        if (homing && !forced && (forward != 0 || turn != 0)) {
            homing = false;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientTick();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        tickedAt = level.getGameTime();
        if (tickCount % RANGE_LOOK == 1) {
            lookAtRange(level);
        }
        if (snapping) {
            snap(level);
        }
        unheld++;
        if (unheld > BAY_LOST) {
            letDown(level);
        }
        boolean held = out != null && unheld <= HELD;
        switch (state()) {
            case STOWED -> {
                if (held) {
                    placeStowed();
                }
            }
            case LOWERING, HOISTING -> {
                if (held) {
                    followRoute(level);
                }
            }
            case OUT -> drive(level);
        }
    }

    private void letDown(ServerLevel level) {
        if (state() != State.OUT) {
            becomeOut();
        }
        watchForBay(level);
    }

    private void placeStowed() {
        Vec3 cradle = RoverRoute.cradle(bay(), out);
        if (!position().equals(cradle)) {
            setPos(cradle);
        }
        setYRot(out.toYRot());
        setDeltaMovement(Vec3.ZERO);
        entityData.set(HOOK, -1F);
        entityData.set(MOVING, false);
    }

    private void watchForBay(ServerLevel level) {
        BlockPos bay = bay();
        boolean another = level.isLoaded(bay) && !ownedBy(level, bay);
        boolean gone = SableFlight.inPlotGrid(level, bay) && SableFlight.bodyAt(level, bay) == null;
        if (!another && !gone) {
            orphaned = 0;
            return;
        }
        if (++orphaned > (another ? ORPHAN_TICKS : GONE_TICKS)) {
            discard();
        }
    }

    private boolean ownedBy(ServerLevel level, BlockPos bay) {
        return level.getBlockEntity(bay) instanceof RoverBayBlockEntity own && getUUID().equals(own.roverId());
    }

    private void snap(ServerLevel level) {
        snapping = false;
        Leg leg = leg();
        boolean inBay = leg == Leg.WAIT_DOOR || leg == Leg.ROLL_OUT || leg == Leg.HOOK_ON || leg.ordinal() >= Leg.TROLLEY_IN.ordinal();
        if (inBay) {
            setState(State.STOWED);
            entityData.set(HOOK, -1F);
            return;
        }
        becomeOut();
        HitResult ground = level.clip(new ClipContext(position(), position().subtract(0, GROUND_BELOW, 0), ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, this));
        if (ground.getType() == HitResult.Type.BLOCK) {
            setPos(ground.getLocation());
        }
    }

    private void followRoute(ServerLevel level) {
        Leg leg = leg();
        legTicks++;
        double share = leg.ticks > 0 ? (double) legTicks / leg.ticks : 0;
        boolean done = switch (leg) {
            case WAIT_DOOR -> waitForDoor(level);
            case LOWER -> lower(level);
            case UNHOOK -> letHookUp(share);
            case FETCH -> fetch(level);
            case HOIST -> hoist(level);
            default -> alongBoard(level, leg, share);
        };
        if (done) {
            nextLeg(level, leg);
        }
    }

    private boolean waitForDoor(ServerLevel level) {
        placeIn(level, RoverRoute.cradle(bay(), out));
        setYRot(outward(level));
        return open >= 1;
    }

    private float outward(ServerLevel level) {
        Vec3 hinge = SableFlight.toWorld(level, RoverRoute.hinge(bay()));
        Vec3 way = SableFlight.toWorld(level, RoverRoute.at(bay(), out, 1, 0)).subtract(hinge);
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    private boolean alongBoard(ServerLevel level, Leg leg, double share) {
        double[] at = RoverRoute.onBoard(leg, share);
        placeIn(level, RoverRoute.at(bay(), out, at[0], at[1]));
        setYRot(outward(level));
        float hook = switch (leg) {
            case HOOK_ON -> (float) (1 - RoverRoute.ease(share));
            case LET_GO -> (float) RoverRoute.ease(share);
            case ROLL_OUT, ROLL_IN -> -1F;
            default -> 0F;
        };
        entityData.set(HOOK, hook);
        entityData.set(MOVING, leg == Leg.ROLL_OUT || leg == Leg.ROLL_IN);
        return share >= 1;
    }

    private void placeIn(ServerLevel level, Vec3 aboard) {
        Vec3 at = SableFlight.toWorld(level, aboard);
        if (!position().equals(at)) {
            setPos(at);
        }
        setDeltaMovement(Vec3.ZERO);
    }

    private boolean lower(ServerLevel level) {
        Vec3 over = SableFlight.toWorld(level, RoverRoute.at(bay(), out, RoverRoute.OVERHANG, RoverRoute.DECK + RoverRoute.LIFT));
        if (legTicks == 1) {
            setPos(over);
        }
        setPos(over.x, getY(), over.z);
        move(MoverType.SELF, new Vec3(0, -LOWERING, 0));
        entityData.set(HOOK, 0F);
        return onGround() || legTicks > LONGEST_DROP;
    }

    private boolean letHookUp(double share) {
        entityData.set(HOOK, (float) RoverRoute.ease(share));
        return share >= 1;
    }

    private boolean fetch(ServerLevel level) {
        if (legTicks == 1) {
            Vec3 pulley = SableFlight.toWorld(level, RoverRoute.at(bay(), out, RoverRoute.OVERHANG, RoverRoute.PULLEY));
            legLength = Math.max(FEWEST_FETCH, (int) Math.ceil(pulley.distanceTo(position()) / FETCHING));
        }
        double share = (double) legTicks / legLength;
        entityData.set(HOOK, (float) (1 - RoverRoute.ease(share)));
        return share >= 1;
    }

    private boolean hoist(ServerLevel level) {
        if (legTicks == 1 || hoistPath == null) {
            Vec3 from = position();
            Vec3 to = SableFlight.toWorld(level, RoverRoute.at(bay(), out, RoverRoute.OVERHANG, RoverRoute.DECK + RoverRoute.LIFT));
            double top = Math.max(from.y, to.y);
            hoistPath = List.of(from, new Vec3(from.x, top, from.z), new Vec3(to.x, top, to.z), to);
            hoistYaw = getYRot();
            legLength = Math.max(FEWEST_HOIST, (int) Math.ceil(length(hoistPath) / HOISTING));
        }
        double share = Math.min(1, (double) legTicks / legLength);
        double eased = RoverRoute.ease(share);
        setPos(along(hoistPath, eased * length(hoistPath)));
        setYRot(Mth.rotLerp((float) eased, hoistYaw, outward(level)));
        setDeltaMovement(Vec3.ZERO);
        entityData.set(HOOK, 0F);
        return share >= 1;
    }

    private static double length(List<Vec3> path) {
        double length = 0;
        for (int i = 1; i < path.size(); i++) {
            length += path.get(i).distanceTo(path.get(i - 1));
        }
        return length;
    }

    private static Vec3 along(List<Vec3> path, double distance) {
        double left = distance;
        for (int i = 1; i < path.size(); i++) {
            Vec3 from = path.get(i - 1);
            double step = path.get(i).distanceTo(from);
            if (left <= step && step > 0) {
                return from.lerp(path.get(i), left / step);
            }
            left -= step;
        }
        return path.getLast();
    }

    private void nextLeg(ServerLevel level, Leg leg) {
        Leg next = leg.next();
        if (next == null && leg == Leg.UNHOOK) {
            becomeOut();
        } else if (next == null) {
            setState(State.STOWED);
            placeStowed();
        } else {
            setLeg(next);
        }
    }

    private void becomeOut() {
        setState(State.OUT);
        entityData.set(HOOK, -1F);
        entityData.set(MOVING, false);
        speed = 0;
        hoistPath = null;
        homing = false;
        if (homeOnceDown) {
            homeOnceDown = false;
            comeHome(forced);
        }
    }

    private void startHoist() {
        setState(State.HOISTING);
        setLeg(Leg.FETCH);
        homing = false;
        forced = false;
        speed = 0;
        hoistPath = null;
        setDeltaMovement(Vec3.ZERO);
        entityData.set(MOVING, false);
    }

    private void drive(ServerLevel level) {
        long now = level.getGameTime();
        boolean heard = now - heardAt <= INPUT_TIMEOUT;
        if (driven && !heard) {
            driven = false;
            heard(SkylinersRegistry.ROVER_STOP.get());
        }
        double ahead = heard && !forced ? forward : 0;
        double right = heard && !forced ? turn : 0;
        if (homing && out != null) {
            double[] steering = steerHome(level);
            if (steering == null) {
                return;
            }
            ahead = steering[0];
            right = steering[1];
        }
        roll(ahead, right);
        honk(level, heard && honk && !forced);
        if (now % LEFT_ALONE_LOOK == 0 && !homing && !heard && level.getNearestPlayer(this, driverReach()) == null) {
            comeHome(false);
        }
    }

    private void roll(double ahead, double right) {
        double wanted = ahead * (ahead >= 0 ? TOP_SPEED : REVERSE_SPEED) * (isInWater() ? IN_WATER : 1);
        boolean gathering = Math.abs(wanted) > Math.abs(speed) && Math.signum(wanted) * Math.signum(speed) >= 0;
        speed = approach(speed, wanted, gathering ? ACCELERATION : BRAKING);
        float turning = (float) (right * TURN_RATE);
        setYRot(getYRot() + turning);
        double yaw = Math.toRadians(getYRot());
        Vec3 across = withinRange(new Vec3(-Math.sin(yaw) * speed, 0, Math.cos(yaw) * speed));
        double fall = onGround() ? -GRAVITY : Math.max(-FASTEST_FALL, (getDeltaMovement().y - GRAVITY) * AIR);
        move(MoverType.SELF, new Vec3(across.x, fall, across.z));
        setDeltaMovement(across.x, onGround() ? 0 : fall, across.z);
        if (horizontalCollision) {
            speed *= BUMPED;
        }
        fallDistance = 0;
        entityData.set(MOVING, Math.abs(speed) > STILL || Math.abs(turning) > NOT_TURNING);
    }

    private static double approach(double from, double to, double step) {
        return from < to ? Math.min(to, from + step) : Math.max(to, from - step);
    }

    private Vec3 withinRange(Vec3 step) {
        if (home == null) {
            return step;
        }
        double dx = getX() + step.x - home.x;
        double dz = getZ() + step.z - home.z;
        double away = Math.hypot(dx, dz);
        if (away <= range()) {
            return step;
        }
        Vec3 outward = new Vec3(dx / away, 0, dz / away);
        double going = step.dot(outward);
        return going > 0 ? step.subtract(outward.scale(going)) : step;
    }

    @Nullable
    private double[] steerHome(ServerLevel level) {
        Vec3 spot = SableFlight.toWorld(level, RoverRoute.at(bay(), out, RoverRoute.OVERHANG, 0));
        double dx = spot.x - getX();
        double dz = spot.z - getZ();
        double distance = Math.hypot(dx, dz);
        homingTicks++;
        if (distance < ARRIVED || homingTicks > HOMING_LIMIT || stuck(distance)) {
            startHoist();
            return null;
        }
        double off = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)) - getYRot());
        double ahead = Math.abs(off) < CREEP_OFF ? Mth.clamp(distance / SLOW_DOWN, LEAST_HOMING, 1) : CREEP;
        return new double[]{ahead, Mth.clamp(off / FULL_LOCK, -1, 1)};
    }

    private boolean stuck(double distance) {
        if (homingTicks % STUCK_LOOK != 0) {
            return false;
        }
        stuckLooks = lastDistance - distance < PROGRESS ? stuckLooks + 1 : 0;
        lastDistance = distance;
        return stuckLooks >= STUCK_LOOKS;
    }

    private void honk(ServerLevel level, boolean held) {
        if (held && !honkHeld && level.getGameTime() >= honkReady) {
            heard(SkylinersRegistry.ROVER_HORN.get());
            honkReady = level.getGameTime() + HONK_TICKS;
        }
        honkHeld = held;
    }

    private void heard(SoundEvent sound) {
        Player except = driver == null ? null : level().getPlayerByUUID(driver);
        level().playSound(except, getX(), getY(), getZ(), sound, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    private void clientTick() {
        if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps, lerpX, lerpY, lerpZ, lerpYRot, getXRot());
            lerpSteps--;
        }
        lastWheelTurn = wheelTurn;
        lastSteer = steer;
        Vec3 moved = position().subtract(xo, yo, zo);
        if (moved.lengthSqr() < SNAP * SNAP) {
            double yaw = Math.toRadians(getYRot());
            double rolled = -moved.x * Math.sin(yaw) + moved.z * Math.cos(yaw);
            wheelTurn += (float) (rolled / WHEEL_RADIUS);
        }
        float turned = Mth.wrapDegrees(getYRot() - yRotO);
        steer += (Mth.clamp(turned / (float) TURN_RATE, -1, 1) - steer) * STEERING;
        clientTicker.accept(this);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (distanceToSqr(x, y, z) > SNAP * SNAP) {
            lerpSteps = 0;
            setPos(x, y, z);
            setYRot(yRot);
            setOldPosAndRot();
            return;
        }
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYRot = yRot;
        lerpSteps = Math.max(1, steps);
    }

    @Override
    public double lerpTargetX() {
        return lerpSteps > 0 ? lerpX : getX();
    }

    @Override
    public double lerpTargetY() {
        return lerpSteps > 0 ? lerpY : getY();
    }

    @Override
    public double lerpTargetZ() {
        return lerpSteps > 0 ? lerpZ : getZ();
    }

    @Override
    public float lerpTargetYRot() {
        return lerpSteps > 0 ? lerpYRot : getYRot();
    }

    @Override
    public float maxUpStep() {
        return STEP_UP;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(SkylinersRegistry.ROVER_REMOTE.get())) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            RoverRemoteItem.pair(held, this, server);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return state() == State.STOWED || state() == State.OUT;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("State", state().name());
        tag.putString("Leg", leg().name());
        tag.put("Bay", NbtUtils.writeBlockPos(bay()));
        tag.putBoolean("Homing", homing);
        tag.putBoolean("Forced", forced);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        State state = State.named(tag.getString("State"));
        setState(state);
        entityData.set(LEG, (byte) Leg.named(tag.getString("Leg"), Leg.WAIT_DOOR).ordinal());
        NbtUtils.readBlockPos(tag, "Bay").ifPresent(pos -> entityData.set(BAY, pos));
        homing = state == State.OUT && tag.getBoolean("Homing");
        forced = homing && tag.getBoolean("Forced");
        snapping = state == State.LOWERING || state == State.HOISTING;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(SkylinersRegistry.ROVER_REMOTE.get());
    }
}
