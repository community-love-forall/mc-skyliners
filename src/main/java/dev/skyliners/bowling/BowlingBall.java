package dev.skyliners.bowling;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class BowlingBall extends Entity implements ItemSupplier {
    private static final double BOWL = 0.55;
    private static final double GENTLE_BOWL = 0.35;
    private static final double LET_GO_AHEAD = 0.7;
    private static final double LET_GO_UP = 0.1;
    private static final double GRAVITY = 0.06;
    private static final double ROLLING = 0.995;
    private static final double AIR_DRAG = 0.98;
    private static final double WALL_BOUNCE = 0.2;
    private static final double ROLLING_SPENT = 0.8;
    private static final double PIN_DRAG = 0.94;
    private static final double SWEEP_STEP = 0.1;
    private static final float STEP = 0.25F;
    private static final double SHORT = 1e-4;
    private static final double STOPPED = 0.02;
    private static final int RETURN_AFTER = 30;
    private static final int LONGEST_ROLL = 400;
    private static final int LOOK_AGAIN = 100;
    private static final int LONGEST_LOOSE = 6000;
    private static final int RETURN_REACH = 32;
    private static final int RETURN_REACH_UP = 3;
    private static final int RETURN_PUFFS = 6;
    private static final float RETURN_VOLUME = 0.6F;
    private static final float RETURN_PITCH = 1.3F;
    private static final float PICKUP_VOLUME = 0.4F;
    private static final float PICKUP_PITCH = 0.8F;
    private static final double PUFFS_ACROSS = 0.15;
    private static final double PUFFS_UP = 0.1;
    private static final double PUFFS_SPEED = 0.02;
    private static final int PICKUP_DELAY = 20;

    private int pickupDelay;
    private int stoppedTicks;
    private boolean spent;

    public BowlingBall(EntityType<? extends BowlingBall> type, Level level) {
        super(type, level);
    }

    public static BowlingBall bowled(Level level, Player player) {
        BowlingBall ball = new BowlingBall(SkylinersRegistry.BOWLING_BALL.get(), level);
        Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
        ball.setPos(player.getX() + look.x * LET_GO_AHEAD, player.getY() + LET_GO_UP, player.getZ() + look.z * LET_GO_AHEAD);
        ball.setDeltaMovement(look.scale(player.isShiftKeyDown() ? GENTLE_BOWL : BOWL));
        ball.pickupDelay = PICKUP_DELAY;
        SableFlight.takeAboard(ball);
        return ball;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public float maxUpStep() {
        return STEP;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            SableFlight.keepWithCabin(this);
        }
        pickupDelay = Math.max(0, pickupDelay - 1);
        Vec3 velocity = getDeltaMovement().add(0, -GRAVITY, 0);
        Vec3 from = position();
        move(MoverType.SELF, velocity);
        Vec3 moved = position().subtract(from);
        boolean blockedX = Math.abs(moved.x - velocity.x) > SHORT;
        boolean blockedZ = Math.abs(moved.z - velocity.z) > SHORT;
        spent |= blockedX || blockedZ;
        double x = blockedX ? -velocity.x * WALL_BOUNCE : velocity.x;
        double z = blockedZ ? -velocity.z * WALL_BOUNCE : velocity.z;
        double y = onGround() ? 0 : velocity.y;
        double keep = onGround() ? (spent ? ROLLING_SPENT : ROLLING) : AIR_DRAG;
        setDeltaMovement(new Vec3(x * keep, y, z * keep));
        if (level() instanceof ServerLevel server) {
            knockPins(server, from);
            goBackWhenDone(server);
        }
    }

    private void knockPins(ServerLevel level, Vec3 from) {
        Vec3 way = position().subtract(from);
        int steps = Math.max(1, (int) Math.ceil(way.length() / SWEEP_STEP));
        for (int step = 1; step <= steps; step++) {
            knockPinsTouching(level, getBoundingBox().move(way.scale((double) step / steps - 1)));
        }
    }

    private void knockPinsTouching(ServerLevel level, AABB box) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BowlingPinBlock && BowlingPinBlock.touches(state, pos, box)) {
                BowlingPinBlock.knock(level, pos.immutable(), state);
                setDeltaMovement(getDeltaMovement().multiply(PIN_DRAG, 1, PIN_DRAG));
            }
        }
    }

    private void goBackWhenDone(ServerLevel level) {
        boolean stopped = onGround() && getDeltaMovement().horizontalDistance() < STOPPED;
        stoppedTicks = stopped ? stoppedTicks + 1 : 0;
        if (tickCount >= LONGEST_LOOSE) {
            spawnAtLocation(getItem());
            discard();
            return;
        }
        boolean firstLook = stoppedTicks == RETURN_AFTER || tickCount == LONGEST_ROLL;
        if (!firstLook && (tickCount < LONGEST_ROLL || tickCount % LOOK_AGAIN != 0)) {
            return;
        }
        BlockPos ballReturn = nearestReturn(level);
        if (ballReturn == null) {
            return;
        }
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + getBbHeight() / 2, getZ(), RETURN_PUFFS, PUFFS_ACROSS, PUFFS_UP, PUFFS_ACROSS,
            PUFFS_SPEED);
        level.playSound(null, ballReturn, SkylinersRegistry.BOWLING_ROLL.get(), SoundSource.BLOCKS, RETURN_VOLUME, RETURN_PITCH);
        discard();
    }

    @Nullable
    private BlockPos nearestReturn(ServerLevel level) {
        BlockPos centre = blockPosition();
        BlockPos nearest = null;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RETURN_REACH, -RETURN_REACH_UP, -RETURN_REACH),
            centre.offset(RETURN_REACH, RETURN_REACH_UP, RETURN_REACH))) {
            if (level.getBlockState(pos).getBlock() instanceof BallReturnBlock && (nearest == null || pos.distSqr(centre) < nearest.distSqr(centre))) {
                nearest = pos.immutable();
            }
        }
        return nearest;
    }

    @Override
    public void playerTouch(Player player) {
        if (!level().isClientSide && pickupDelay == 0) {
            pickUp(player);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!level().isClientSide) {
            pickUp(player);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void pickUp(Player player) {
        if (isAlive() && player.getInventory().add(getItem())) {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, PICKUP_VOLUME, PICKUP_PITCH);
            discard();
        }
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(SkylinersRegistry.BOWLING_BALL_ITEM.get());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("PickupDelay", pickupDelay);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        pickupDelay = tag.getInt("PickupDelay");
    }

    @Override
    public ItemStack getPickResult() {
        return getItem();
    }
}
