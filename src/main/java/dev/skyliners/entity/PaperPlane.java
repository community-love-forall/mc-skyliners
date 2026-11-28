package dev.skyliners.entity;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import dev.skyliners.block.LandingTargetBlockEntity;
import dev.skyliners.compat.SableFlight;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class PaperPlane extends Entity {
    private static final double THROW = 0.7;
    private static final double SOFT_THROW = 0.45;
    private static final double GRAVITY = 0.03;
    private static final double LIFT = 0.07;
    private static final double MOST_LIFT = 0.036;
    private static final double GLIDE = 0.15;
    private static final double DRAG = 0.01;
    private static final double DRAG_PER_SPEED = 0.03;
    private static final double WAVER = 0.6;
    private static final double WAVER_RATE = 0.2;
    private static final double MOST_DRIFT = 0.15;
    private static final float BANK = 25;
    private static final int CATCH_DELAY = 10;
    private static final int LONGEST_FLIGHT = 3 * 60 * 20;
    private static final double IN_FLIGHT = 10;
    private static final double AIR_MAIL = 100;
    private static final TicketType<Integer> GLIDING = TicketType.create(Skyliners.MOD_ID + ":paper_plane", Integer::compare, 30);
    private static final int GLIDING_REACH = 3;
    private static final int GLIDING_RENEWAL = 10;
    private static final double EASING = 0.1;
    private static final double PUT_THERE = 4;
    private static final double TAKE_VELOCITY = 0.25;

    @Nullable
    private UUID thrower;
    private int catchDelay;
    private Vec3 origin = Vec3.ZERO;
    private boolean thrownInFlight;
    private Vec3 offServer = Vec3.ZERO;
    @Nullable
    private Vec3 serverAt;
    private float serverYRot;
    private float serverXRot;
    @Nullable
    private Vec3 serverVelocity;
    private Vec3 velocityOffServer = Vec3.ZERO;

    public PaperPlane(EntityType<? extends PaperPlane> type, Level level) {
        super(type, level);
    }

    public static PaperPlane thrown(Level level, Player player) {
        PaperPlane plane = new PaperPlane(SkylinersRegistry.PAPER_PLANE.get(), level);
        Vec3 look = player.getLookAngle();
        plane.setPos(player.getX() + look.x * 0.5, player.getEyeY() - 0.2 + look.y * 0.5, player.getZ() + look.z * 0.5);
        plane.setRot(player.getYRot(), player.getXRot());
        Vec3 carried = player.getDeltaMovement();
        plane.setDeltaMovement(look.scale(player.isShiftKeyDown() ? SOFT_THROW : THROW).add(carried.x, player.onGround() ? 0 : carried.y, carried.z));
        plane.thrower = player.getUUID();
        plane.catchDelay = CATCH_DELAY;
        plane.origin = player.position();
        SableFlight.takeAboard(plane);
        plane.thrownInFlight = SableFlight.velocity(level, plane.position()).length() >= IN_FLIGHT;
        return plane;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            easeToServer();
        } else {
            SableFlight.keepWithCabin(this);
            keepLandGoing();
        }
        catchDelay = Math.max(0, catchDelay - 1);
        Vec3 velocity = glide(getDeltaMovement());
        Vec3 from = position();
        move(MoverType.SELF, velocity);
        Vec3 moved = position().subtract(from);
        boolean blocked = Math.abs(moved.x - velocity.x) > 1e-4 || Math.abs(moved.y - velocity.y) > 1e-4 || Math.abs(moved.z - velocity.z) > 1e-4;
        boolean down = blocked || isInWater() || isInLava();
        if (down || tickCount > LONGEST_FLIGHT) {
            setDeltaMovement(Vec3.ZERO);
            if (!level().isClientSide) {
                scoreAtTarget(down);
                land();
            }
            return;
        }
        setDeltaMovement(velocity);
    }

    private Vec3 glide(Vec3 velocity) {
        double turn = Math.toRadians(turn(tickCount));
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double x = velocity.x * cos - velocity.z * sin;
        double z = velocity.x * sin + velocity.z * cos;
        double speed = Math.hypot(x, z);
        double y = velocity.y - GRAVITY + Math.min(LIFT * speed * speed, MOST_LIFT);
        double yaw = speed > 1e-4 ? Math.atan2(-x, z) : Math.toRadians(getYRot()) + turn;
        if (y < 0) {
            double forward = -y * GLIDE;
            y += forward;
            x -= Math.sin(yaw) * forward;
            z += Math.cos(yaw) * forward;
        }
        Vec3 next = new Vec3(x, y, z);
        next = next.scale(Math.max(0, 1 - DRAG - DRAG_PER_SPEED * next.length()));
        setYRot(getYRot() + Mth.wrapDegrees((float) Math.toDegrees(yaw) - getYRot()));
        setXRot((float) Math.toDegrees(Math.atan2(-next.y, next.horizontalDistance())));
        return next;
    }

    private double turn(float age) {
        long folds = getUUID().getLeastSignificantBits();
        double phase = (folds & 0xFFFF) / 65536.0 * Mth.TWO_PI;
        double drift = (((folds >>> 16) & 0xFFFF) / 65536.0 * 2 - 1) * MOST_DRIFT;
        return WAVER * Math.sin(age * WAVER_RATE + phase) + drift;
    }

    public float roll(float partialTick) {
        return (float) turn(tickCount + partialTick) * BANK;
    }

    private void land() {
        if (isRemoved()) {
            return;
        }
        boolean outside = !SableFlight.inPlot(this);
        if (thrownInFlight && outside && Math.hypot(getX() - origin.x, getZ() - origin.z) >= AIR_MAIL && thrower() instanceof ServerPlayer player) {
            FirstFlight.AIR_MAIL.award(player);
        }
        ItemEntity dropped = new ItemEntity(level(), getX(), getY(), getZ(), getItem(), 0, 0, 0);
        dropped.setDefaultPickUpDelay();
        SableFlight.sendOut(dropped);
        level().addFreshEntity(dropped);
        discard();
    }

    private void keepLandGoing() {
        if (tickCount % GLIDING_RENEWAL == 0 && level() instanceof ServerLevel server && !SableFlight.inPlot(this)) {
            server.getChunkSource().addRegionTicket(GLIDING, chunkPosition(), GLIDING_REACH, getId());
        }
    }

    private void scoreAtTarget(boolean down) {
        if (down && !isRemoved() && !SableFlight.inPlot(this) && thrower() instanceof ServerPlayer player) {
            LandingTargetBlockEntity.scorePlane(player, position());
        }
    }

    private void easeToServer() {
        takeServerPosition();
        takeServerVelocity();
        Vec3 step = offServer.scale(EASING);
        offServer = offServer.subtract(step);
        setPos(position().add(step));
        Vec3 speedUp = velocityOffServer.scale(EASING);
        velocityOffServer = velocityOffServer.subtract(speedUp);
        setDeltaMovement(getDeltaMovement().add(speedUp));
    }

    private void takeServerPosition() {
        if (serverAt != null && serverAt.distanceToSqr(position()) > PUT_THERE * PUT_THERE) {
            super.lerpTo(serverAt.x, serverAt.y, serverAt.z, serverYRot, serverXRot, 0);
            setOldPosAndRot();
            offServer = Vec3.ZERO;
        } else if (serverAt != null) {
            offServer = serverAt.subtract(position());
        }
        serverAt = null;
    }

    private void takeServerVelocity() {
        if (serverVelocity != null && serverVelocity.distanceToSqr(getDeltaMovement()) > TAKE_VELOCITY * TAKE_VELOCITY) {
            super.lerpMotion(serverVelocity.x, serverVelocity.y, serverVelocity.z);
            velocityOffServer = Vec3.ZERO;
        } else if (serverVelocity != null) {
            velocityOffServer = serverVelocity.subtract(getDeltaMovement());
        }
        serverVelocity = null;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        serverAt = new Vec3(x, y, z);
        serverYRot = yRot;
        serverXRot = xRot;
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
        serverVelocity = new Vec3(x, y, z);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
        return new ClientboundAddEntityPacket(this, serverEntity, tickCount);
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        tickCount = packet.getData();
    }

    @Nullable
    private Player thrower() {
        return thrower == null ? null : level().getPlayerByUUID(thrower);
    }

    @Override
    public void playerTouch(Player player) {
        if (!level().isClientSide && catchDelay == 0) {
            caught(player);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!level().isClientSide) {
            caught(player);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || !(source.getEntity() instanceof Player)) {
            return false;
        }
        land();
        return true;
    }

    private void caught(Player player) {
        if (isAlive() && player.getInventory().add(getItem())) {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 1.6F);
            discard();
        }
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public ItemStack getPickResult() {
        return getItem();
    }

    private ItemStack getItem() {
        return new ItemStack(SkylinersRegistry.PAPER_PLANE_ITEM.get());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (thrower != null) {
            tag.putUUID("Thrower", thrower);
        }
        tag.putInt("CatchDelay", catchDelay);
        tag.putDouble("OriginX", origin.x);
        tag.putDouble("OriginY", origin.y);
        tag.putDouble("OriginZ", origin.z);
        tag.putBoolean("ThrownInFlight", thrownInFlight);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        thrower = tag.hasUUID("Thrower") ? tag.getUUID("Thrower") : null;
        catchDelay = tag.getInt("CatchDelay");
        origin = new Vec3(tag.getDouble("OriginX"), tag.getDouble("OriginY"), tag.getDouble("OriginZ"));
        thrownInFlight = tag.getBoolean("ThrownInFlight");
    }
}
