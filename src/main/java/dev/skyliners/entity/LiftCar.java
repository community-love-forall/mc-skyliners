package dev.skyliners.entity;

import dev.skyliners.block.LiftFloorBlock;
import dev.skyliners.block.LiftMachineBlockEntity;
import dev.skyliners.compat.SableFlight;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.util.thread.EffectiveSide;

public class LiftCar extends Entity {
    public static final double SPEED = 0.6;
    public static final int EASE = 25;
    public static final double FLOOR_HALF = 1.5;
    public static final double STANDING = 0.1;
    public static final double SUNK = 1.5;
    private static final double REACH = 8;
    private static final int MACHINE_LOST = 40;
    public static Consumer<LiftCar> clientTicker = car -> {
    };
    private static long clientTicks;
    private static final Set<LiftCar> SERVER_CARS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Set<LiftCar> CLIENT_CARS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private static final EntityDataAccessor<BlockPos> MACHINE = SynchedEntityData.defineId(LiftCar.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Float> FROM = SynchedEntityData.defineId(LiftCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TO = SynchedEntityData.defineId(LiftCar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(LiftCar.class, EntityDataSerializers.LONG);

    private long heldAt;
    private long rideStartedAt;

    public LiftCar(EntityType<? extends LiftCar> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MACHINE, BlockPos.ZERO);
        builder.define(FROM, 0F);
        builder.define(TO, 0F);
        builder.define(START, 0L);
    }

    public static void clientTick() {
        clientTicks++;
    }

    public static List<LiftCar> cars(Level level) {
        Set<LiftCar> side = level.isClientSide ? CLIENT_CARS : SERVER_CARS;
        synchronized (side) {
            return side.stream().filter(car -> car.level() == level && !car.isRemoved()).toList();
        }
    }

    @Nullable
    public static LiftCar inShaft(BlockGetter blocks, BlockPos cell) {
        Level level = blocks instanceof Level found ? found : null;
        boolean client = level != null ? level.isClientSide : EffectiveSide.get().isClient();
        Set<LiftCar> side = client ? CLIENT_CARS : SERVER_CARS;
        synchronized (side) {
            for (LiftCar car : side) {
                if ((level == null || car.level() == level) && !car.isRemoved() && car.shaftHolds(cell)) {
                    return car;
                }
            }
        }
        return null;
    }

    private boolean shaftHolds(BlockPos cell) {
        BlockPos machine = machine();
        return cell.getY() < machine.getY() && Math.abs(cell.getX() - machine.getX()) <= 1 && Math.abs(cell.getZ() - machine.getZ()) <= 1;
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        (level().isClientSide ? CLIENT_CARS : SERVER_CARS).add(this);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        (level().isClientSide ? CLIENT_CARS : SERVER_CARS).remove(this);
    }

    public BlockPos machine() {
        return entityData.get(MACHINE);
    }

    public void hold(ServerLevel level, BlockPos machine) {
        entityData.set(MACHINE, machine);
        heldAt = level.getGameTime();
        follow();
    }

    public void ride(ServerLevel level, double to) {
        entityData.set(FROM, (float) depth(0));
        entityData.set(TO, (float) to);
        entityData.set(START, level.getGameTime());
    }

    public void standAt(double depth) {
        entityData.set(FROM, (float) depth);
        entityData.set(TO, (float) depth);
        entityData.set(START, 0L);
        follow();
    }

    public boolean arrived() {
        double distance = Math.abs(entityData.get(TO) - entityData.get(FROM));
        return riding(0) >= duration(distance);
    }

    public double depth(float partialTick) {
        return depthAfter(riding(partialTick));
    }

    private double depthAfter(double ticks) {
        double from = entityData.get(FROM);
        double to = entityData.get(TO);
        return from + Math.signum(to - from) * travelled(Math.abs(to - from), Math.max(0, ticks));
    }

    public double floorTop() {
        return machine().getY() - depth(0);
    }

    public double rose() {
        double ticks = riding(0);
        return depthAfter(ticks - 1) - depthAfter(ticks);
    }

    private double riding(float partialTick) {
        long ticks = level().isClientSide ? clientTicks - rideStartedAt : level().getGameTime() - entityData.get(START);
        return ticks + partialTick;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == START && level().isClientSide) {
            boolean firstHeard = tickCount == 0;
            rideStartedAt = clientTicks - (firstHeard ? Math.max(0, level().getGameTime() - entityData.get(START)) : 0);
        }
    }

    public int heading() {
        return arrived() ? 0 : (int) Math.signum(entityData.get(TO) - entityData.get(FROM));
    }

    public static double travelled(double length, double ticks) {
        double rate = SPEED / EASE;
        double total = duration(length);
        if (ticks >= total) {
            return length;
        }
        double ease = Math.min(EASE, total / 2);
        if (ticks < ease) {
            return rate * ticks * ticks / 2;
        }
        double left = total - ticks;
        if (left < ease) {
            return length - rate * left * left / 2;
        }
        return rate * ease * ease / 2 + SPEED * (ticks - ease);
    }

    public static double duration(double length) {
        if (length >= SPEED * EASE) {
            return length / SPEED + EASE;
        }
        return 2 * Math.sqrt(length * EASE / SPEED);
    }

    public VoxelShape floorIn(BlockPos cell, CollisionContext context) {
        double top = floorTop() - cell.getY();
        if (top <= 0 || top > 1) {
            return Shapes.empty();
        }
        VoxelShape floor = Shapes.box(0, 0, 0, 1, top, 1);
        if (level().isClientSide) {
            return floor;
        }
        boolean player = context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Player;
        return arrived() && (!player || context.isAbove(floor, cell, false)) ? floor : Shapes.empty();
    }

    public double standing(Vec3 feet) {
        BlockPos machine = machine();
        double floor = floorTop();
        double rose = rose();
        double before = floor - rose;
        boolean over = Math.abs(feet.x - machine.getX() - 0.5) < FLOOR_HALF && Math.abs(feet.z - machine.getZ() - 0.5) < FLOOR_HALF;
        if (!over || feet.y > Math.max(before, floor) + STANDING || feet.y < floor - SUNK) {
            return Double.NaN;
        }
        double carried = Math.abs(feet.y - before) <= STANDING ? feet.y + rose : feet.y;
        return Math.max(carried, floor);
    }

    @Override
    public void tick() {
        super.tick();
        follow();
        if (level().isClientSide) {
            clientTicker.accept(this);
            return;
        }
        if (level().getGameTime() - heldAt > MACHINE_LOST) {
            discard();
            return;
        }
        if (rose() != 0) {
            carry((ServerLevel) level());
        }
    }

    private void carry(ServerLevel level) {
        Vec3 middle = SableFlight.toWorld(level, position());
        AABB around = new AABB(middle, middle).inflate(FLOOR_HALF + 1, REACH, FLOOR_HALF + 1);
        for (Entity inside : level.getEntities(this, around, entity -> !entity.isPassenger() && !entity.noPhysics)) {
            carry(level, inside, SableFlight.toPlot(level, machine(), inside.position(), false));
        }
    }

    private void carry(ServerLevel level, Entity inside, Vec3 feet) {
        BlockPos machine = machine();
        double floor = floorTop();
        boolean over = Math.abs(feet.x - machine.getX() - 0.5) < FLOOR_HALF && Math.abs(feet.z - machine.getZ() - 0.5) < FLOOR_HALF;
        if (!over || feet.y < floor - SUNK || feet.y > machine.getY()) {
            return;
        }
        inside.resetFallDistance();
        double stand = standing(feet);
        if (inside instanceof Player || Double.isNaN(stand) || stand == feet.y) {
            return;
        }
        inside.setPos(SableFlight.toWorld(level, new Vec3(feet.x, stand, feet.z)));
        inside.setDeltaMovement(inside.getDeltaMovement().multiply(1, 0, 1));
    }

    private void follow() {
        BlockPos machine = machine();
        setPos(machine.getX() + 0.5, machine.getY() - depth(0), machine.getZ() + 0.5);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return false;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        NbtUtils.readBlockPos(tag, "Machine").ifPresent(pos -> entityData.set(MACHINE, pos));
        float depth = tag.getFloat("Depth");
        entityData.set(FROM, depth);
        entityData.set(TO, depth);
        entityData.set(START, 0L);
        heldAt = level().getGameTime();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Machine", NbtUtils.writeBlockPos(machine()));
        tag.putFloat("Depth", (float) depth(0));
    }
}
