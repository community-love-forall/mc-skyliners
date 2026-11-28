package dev.skyliners.entity;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.HoopBlock;
import dev.skyliners.compat.SableFlight;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class Basketball extends Entity implements ItemSupplier {
    private static final double THROW = 0.9;
    private static final double SOFT_THROW = 0.6;
    private static final double KNOCK = 0.55;
    private static final double KNOCK_LIFT = 0.25;
    private static final double GRAVITY = 0.05;
    private static final double AIR_DRAG = 0.99;
    private static final double BOUNCE = 0.75;
    private static final double WALL_BOUNCE = 0.6;
    private static final double MIN_BOUNCE = 0.1;
    private static final double ROLLING = 0.92;
    private static final int PICKUP_DELAY = 15;
    private static final int SCORED_COOLDOWN = 20;
    private static final double ASSIST_CONE = 15;
    private static final int ASSIST_RANGE = 20;
    private static final int ASSIST_REACH_UP = 10;
    private static final double ARC_RISE = 1.5;
    private static final double CEILING_ROOM = 0.3;

    @Nullable
    private UUID thrower;
    private int pickupDelay;
    private int scoredCooldown;

    public Basketball(EntityType<? extends Basketball> type, Level level) {
        super(type, level);
    }

    public static Basketball thrown(Level level, Player player) {
        Basketball ball = new Basketball(SkylinersRegistry.BASKETBALL.get(), level);
        Vec3 look = player.getLookAngle();
        ball.setPos(player.getX() + look.x * 0.5, player.getEyeY() - 0.2 + look.y * 0.5, player.getZ() + look.z * 0.5);
        Vec3 carried = player.getDeltaMovement();
        ball.setDeltaMovement(look.scale(player.isShiftKeyDown() ? SOFT_THROW : THROW).add(carried.x, player.onGround() ? 0 : carried.y, carried.z));
        ball.thrower = player.getUUID();
        ball.pickupDelay = PICKUP_DELAY;
        SableFlight.takeAboard(ball);
        if (!player.isShiftKeyDown()) {
            ball.aimForHoop();
        }
        return ball;
    }

    private void aimForHoop() {
        Vec3 middle = position().add(0, getBbHeight() / 2, 0);
        BlockPos hoop = hoopAhead(middle, getDeltaMovement());
        if (hoop == null) {
            return;
        }
        Vec3 ring = HoopBlock.ringMiddle(level(), hoop);
        double peak = Math.min(Math.max(middle.y, ring.y) + ARC_RISE, ceilingOver(middle.lerp(ring, 0.5)) - CEILING_ROOM);
        if (peak <= ring.y || peak <= middle.y) {
            return;
        }
        double up = Math.sqrt(2 * GRAVITY * (peak - middle.y));
        double b = GRAVITY / 2 - up;
        double room = b * b - 2 * GRAVITY * (ring.y - middle.y);
        if (room <= 0) {
            return;
        }
        double ticks = (-b + Math.sqrt(room)) / GRAVITY;
        Vec3 across = new Vec3(ring.x - middle.x, 0, ring.z - middle.z);
        double speed = across.length() * (1 - AIR_DRAG) / (1 - Math.pow(AIR_DRAG, ticks));
        setDeltaMovement(across.normalize().scale(speed).add(0, up, 0));
    }

    @Nullable
    private BlockPos hoopAhead(Vec3 middle, Vec3 throwing) {
        Vec3 way = new Vec3(throwing.x, 0, throwing.z);
        if (way.lengthSqr() < 1e-6) {
            return null;
        }
        double leastCos = Math.cos(Math.toRadians(ASSIST_CONE));
        BlockPos centre = BlockPos.containing(middle);
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-ASSIST_RANGE, -ASSIST_REACH_UP, -ASSIST_RANGE),
            centre.offset(ASSIST_RANGE, ASSIST_REACH_UP, ASSIST_RANGE))) {
            if (!(level().getBlockState(pos).getBlock() instanceof HoopBlock)) {
                continue;
            }
            Vec3 to = HoopBlock.ringMiddle(level(), pos).subtract(middle).multiply(1, 0, 1);
            double distance = to.length();
            if (distance <= ASSIST_RANGE && distance < bestDistance && to.normalize().dot(way.normalize()) >= leastCos) {
                best = pos.immutable();
                bestDistance = distance;
            }
        }
        return best;
    }

    private double ceilingOver(Vec3 point) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(point).mutable();
        for (int up = 0; up <= ASSIST_REACH_UP * 2; up++, pos.move(Direction.UP)) {
            if (!level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()) {
                return pos.getY();
            }
        }
        return Double.MAX_VALUE;
    }

    @Nullable
    public Player thrower() {
        return thrower == null ? null : level().getPlayerByUUID(thrower);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            SableFlight.keepWithCabin(this);
        }
        pickupDelay = Math.max(0, pickupDelay - 1);
        scoredCooldown = Math.max(0, scoredCooldown - 1);
        Vec3 velocity = getDeltaMovement().add(0, -GRAVITY, 0);
        Vec3 from = position();
        move(MoverType.SELF, velocity);
        Vec3 moved = position().subtract(from);
        double x = Math.abs(moved.x - velocity.x) > 1e-4 ? -velocity.x * WALL_BOUNCE : velocity.x;
        double z = Math.abs(moved.z - velocity.z) > 1e-4 ? -velocity.z * WALL_BOUNCE : velocity.z;
        double y = velocity.y;
        if (Math.abs(moved.y - velocity.y) > 1e-4) {
            y = Math.abs(velocity.y) > MIN_BOUNCE ? -velocity.y * BOUNCE : 0;
            if (y != 0 && !level().isClientSide) {
                level().playSound(null, getX(), getY(), getZ(), SkylinersRegistry.BALL_BOUNCE.get(), SoundSource.NEUTRAL,
                    (float) Math.min(1, Math.abs(velocity.y) * 2), 0.9F + random.nextFloat() * 0.2F);
            }
        }
        double keep = onGround() && y == 0 ? ROLLING : AIR_DRAG;
        setDeltaMovement(new Vec3(x * keep, y, z * keep));
        if (level() instanceof ServerLevel server && scoredCooldown == 0 && position().y < from.y) {
            Vec3 middle = new Vec3(0, getBbHeight() / 2, 0);
            dropThrough(server, from.add(middle), position().add(middle));
        }
    }

    private void dropThrough(ServerLevel level, Vec3 from, Vec3 to) {
        for (Vec3 point : new Vec3[]{to, from}) {
            BlockPos hoop = SableFlight.find(level, point, state -> state.getBlock() instanceof HoopBlock);
            if (hoop != null && HoopBlock.dropsThrough(level, hoop, SableFlight.toPlot(level, hoop, from, true), SableFlight.toPlot(level, hoop, to, false))) {
                scoredCooldown = SCORED_COOLDOWN;
                HoopBlock.score(level, hoop, thrower());
                return;
            }
        }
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
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.2F);
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || !(source.getEntity() instanceof Player player)) {
            return false;
        }
        setDeltaMovement(SableFlight.turnToPlot(level(), blockPosition(), player.getLookAngle()).scale(KNOCK).add(0, KNOCK_LIFT, 0));
        hurtMarked = true;
        thrower = player.getUUID();
        level().playSound(null, getX(), getY(), getZ(), SkylinersRegistry.BALL_BOUNCE.get(), SoundSource.NEUTRAL, 0.8F, 1.1F);
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(SkylinersRegistry.BASKETBALL_ITEM.get());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (thrower != null) {
            tag.putUUID("Thrower", thrower);
        }
        tag.putInt("PickupDelay", pickupDelay);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        thrower = tag.hasUUID("Thrower") ? tag.getUUID("Thrower") : null;
        pickupDelay = tag.getInt("PickupDelay");
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(SkylinersRegistry.BASKETBALL_ITEM.get());
    }
}
