package dev.skyliners.entity;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.EvacuationSlide;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import org.joml.Vector3f;

public class SlideRide extends Entity {
    private static final float SET_OFF = 0.15F;
    private static final float SPEED_UP = 0.03F;
    private static final float TOP_SPEED = 0.6F;
    private static final float SLOW_DOWN = 0.06F;
    private static final float LEAST_SPEED = 0.15F;
    private static final double SET_DOWN = 0.4;
    private static final double PUSH_ON = 0.2;
    private static final float LOOK_ROUND = 105;
    private static final EntityDataAccessor<BlockPos> ANCHOR = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Vector3f> OFFSET = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> OUT = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> UP = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> ANGLE = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TOE_Y = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TOE = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> FROM = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(SlideRide.class, EntityDataSerializers.LONG);

    @Nullable
    private float[] course;
    @Nullable
    private EvacuationSlide.Path path;
    private boolean arrived;
    private long ownTicks;

    public SlideRide(EntityType<? extends SlideRide> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void carry(ServerLevel level, LivingEntity rider, Vec3 seat, Vec3 out, Vec3 up, EvacuationSlide.Plan plan, float from) {
        SlideRide ride = new SlideRide(SkylinersRegistry.SLIDE_RIDE.get(), level);
        BlockPos anchor = BlockPos.containing(seat);
        ride.entityData.set(ANCHOR, anchor);
        ride.entityData.set(OFFSET, seat.subtract(Vec3.atLowerCornerOf(anchor)).toVector3f());
        ride.entityData.set(OUT, out.toVector3f());
        ride.entityData.set(UP, up.toVector3f());
        ride.entityData.set(ANGLE, plan.angle());
        ride.entityData.set(TOE_Y, plan.toeY());
        ride.entityData.set(TOE, plan.toe());
        ride.entityData.set(FROM, from);
        ride.entityData.set(START, level.getGameTime());
        ride.moveTo(seat.x, seat.y, seat.z, (float) Math.toDegrees(Math.atan2(-out.x, out.z)), 0);
        level.addFreshEntity(ride);
        rider.startRiding(ride, true);
        rider.resetFallDistance();
        level.playSound(null, seat.x, seat.y, seat.z, SkylinersRegistry.SLIDE_WHOOSH.get(), SoundSource.NEUTRAL, 1.0F, 0.9F + level.random.nextFloat() * 0.2F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ANCHOR, BlockPos.ZERO);
        builder.define(OFFSET, new Vector3f());
        builder.define(OUT, new Vector3f(0, 0, 1));
        builder.define(UP, new Vector3f(0, 1, 0));
        builder.define(ANGLE, 35F);
        builder.define(TOE_Y, -2F);
        builder.define(TOE, 1F);
        builder.define(FROM, 0F);
        builder.define(START, 0L);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        course = null;
        path = null;
    }

    private EvacuationSlide.Path path() {
        if (path == null) {
            path = new EvacuationSlide.Plan(entityData.get(ANGLE), entityData.get(TOE_Y), entityData.get(TOE)).path();
        }
        return path;
    }

    private float[] course() {
        if (course == null) {
            EvacuationSlide.Path slide = path();
            List<Float> along = new ArrayList<>();
            float s = entityData.get(FROM);
            float speed = SET_OFF;
            along.add(s);
            while (s < slide.rideLength()) {
                s = Math.min(slide.rideLength(), s + speed);
                speed = s < slide.toeAlong() ? Math.min(TOP_SPEED, speed + SPEED_UP) : Math.max(LEAST_SPEED, speed - SLOW_DOWN);
                along.add(s);
            }
            course = new float[along.size()];
            for (int i = 0; i < course.length; i++) {
                course[i] = along.get(i);
            }
        }
        return course;
    }

    private Vec3 seatAt(float s) {
        EvacuationSlide.Path slide = path();
        EvacuationSlide.Point start = slide.at(entityData.get(FROM));
        EvacuationSlide.Point at = slide.at(s);
        return seatAt(at.u() - start.u(), at.y() - start.y());
    }

    private Vec3 seatAt(float out, float up) {
        Vector3f offset = entityData.get(OFFSET);
        Vec3 origin = Vec3.atLowerCornerOf(entityData.get(ANCHOR)).add(offset.x, offset.y, offset.z);
        return origin.add(new Vec3(entityData.get(OUT)).scale(out)).add(new Vec3(entityData.get(UP)).scale(up));
    }

    @Override
    public void tick() {
        super.tick();
        float[] along = course();
        if (level().isClientSide) {
            ownTicks++;
        }
        long ticks = Math.max(0, level().isClientSide ? ownTicks : level().getGameTime() - entityData.get(START));
        int step = (int) Math.min(ticks, along.length - 1);
        Vec3 seat = seatAt(along[step]);
        setPos(seat.x, seat.y, seat.z);
        if (level().isClientSide) {
            return;
        }
        if (!isVehicle() && ticks > 1) {
            discard();
        } else if (ticks >= along.length - 1) {
            setDown();
        }
    }

    private void setDown() {
        arrived = true;
        Vec3 out = new Vec3(entityData.get(OUT)).multiply(1, 0, 1).normalize();
        for (Entity rider : List.copyOf(getPassengers())) {
            rider.stopRiding();
            rider.resetFallDistance();
            rider.setDeltaMovement(out.scale(PUSH_ON));
            rider.hurtMarked = true;
        }
        discard();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        EvacuationSlide.Path slide = path();
        EvacuationSlide.Point start = slide.at(entityData.get(FROM));
        return seatAt(slide.rideEnd() + (float) SET_DOWN - start.u(), slide.groundY() - start.y());
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        return Vec3.ZERO;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction callback) {
        super.positionRider(passenger, callback);
        passenger.resetFallDistance();
        faceDown(passenger);
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        faceDown(passenger);
    }

    private void faceDown(Entity passenger) {
        passenger.setYBodyRot(getYRot());
        float turned = Mth.wrapDegrees(passenger.getYRot() - getYRot());
        float kept = Mth.clamp(turned, -LOOK_ROUND, LOOK_ROUND);
        passenger.yRotO += kept - turned;
        passenger.setYRot(passenger.getYRot() + kept - turned);
        passenger.setYHeadRot(passenger.getYRot());
    }

    public static void onMount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof SlideRide ride && !ride.arrived && ride.isAlive()
            && !event.getLevel().isClientSide && event.getEntityMounting().isAlive() && event.getEntityMounting().isShiftKeyDown()) {
            event.setCanceled(true);
        }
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
    protected boolean canAddPassenger(Entity passenger) {
        return !isVehicle();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(ANCHOR, NbtUtils.readBlockPos(tag, "Anchor").orElse(blockPosition()));
        entityData.set(OFFSET, vector(tag, "Offset"));
        entityData.set(OUT, vector(tag, "Out"));
        entityData.set(UP, vector(tag, "Up"));
        entityData.set(ANGLE, tag.getFloat("Angle"));
        entityData.set(TOE_Y, tag.getFloat("ToeY"));
        entityData.set(TOE, tag.getFloat("Toe"));
        entityData.set(FROM, tag.getFloat("From"));
        entityData.set(START, tag.getLong("Start"));
        course = null;
        path = null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Anchor", NbtUtils.writeBlockPos(entityData.get(ANCHOR)));
        tag.put("Offset", vector(entityData.get(OFFSET)));
        tag.put("Out", vector(entityData.get(OUT)));
        tag.put("Up", vector(entityData.get(UP)));
        tag.putFloat("Angle", entityData.get(ANGLE));
        tag.putFloat("ToeY", entityData.get(TOE_Y));
        tag.putFloat("Toe", entityData.get(TOE));
        tag.putFloat("From", entityData.get(FROM));
        tag.putLong("Start", entityData.get(START));
    }

    private static CompoundTag vector(Vector3f vector) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("X", vector.x);
        tag.putFloat("Y", vector.y);
        tag.putFloat("Z", vector.z);
        return tag;
    }

    private static Vector3f vector(CompoundTag tag, String key) {
        CompoundTag vector = tag.getCompound(key);
        return new Vector3f(vector.getFloat("X"), vector.getFloat("Y"), vector.getFloat("Z"));
    }
}
