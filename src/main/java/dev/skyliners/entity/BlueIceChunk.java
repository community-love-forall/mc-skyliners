package dev.skyliners.entity;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class BlueIceChunk extends Entity {
    private static final double GRAVITY = 0.04;
    private static final double AIR_DRAG = 0.98;
    private static final int LONGEST_FALL = 60 * 20;
    private static final double SEEN_FROM = 128;
    private static final int GLINT = 2;
    private static final int SHARDS = 24;
    private static final int FLAKES = 12;
    private static final double SHARD_SPREAD = 0.25;
    private static final double SHARD_SPEED = 0.15;
    private static final float CRACK_VOLUME = 1.5F;

    public BlueIceChunk(EntityType<? extends BlueIceChunk> type, Level level) {
        super(type, level);
    }

    public static BlueIceChunk of(Level level, Vec3 at, Vec3 velocity) {
        BlueIceChunk chunk = new BlueIceChunk(SkylinersRegistry.BLUE_ICE_CHUNK.get(), level);
        chunk.setPos(at.subtract(0, chunk.getBbHeight() / 2, 0));
        chunk.setDeltaMovement(velocity);
        return chunk;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 velocity = getDeltaMovement().add(0, -GRAVITY, 0).scale(AIR_DRAG);
        if (level() instanceof ServerLevel level && bonk(level, velocity)) {
            return;
        }
        move(MoverType.SELF, velocity);
        setDeltaMovement(velocity);
        if (level().isClientSide) {
            if (random.nextInt(GLINT) == 0) {
                level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() / 2, getZ(), 0, 0, 0);
            }
        } else if (onGround() || horizontalCollision || isInWater() || isInLava() || tickCount > LONGEST_FALL) {
            land((ServerLevel) level());
        }
    }

    private boolean bonk(ServerLevel level, Vec3 velocity) {
        for (Entity hit : level.getEntities(this, getBoundingBox().expandTowards(velocity), entity -> entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator())) {
            level.playSound(null, hit.getX(), hit.getEyeY(), hit.getZ(), SkylinersRegistry.BLUE_ICE_BONK.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
            if (hit instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("message.skyliners.blue_ice.bonk"), true);
            }
            shatter(level);
            return true;
        }
        return false;
    }

    private void land(ServerLevel level) {
        BlockPos at = blockPosition();
        BlockState lump = SkylinersRegistry.LAV_ICE.get().defaultBlockState();
        if (onGround() && !isInWater() && level.getBlockState(at).isAir() && lump.canSurvive(level, at)) {
            level.setBlock(at, lump, Block.UPDATE_ALL);
        }
        shatter(level);
    }

    private void shatter(ServerLevel level) {
        Vec3 middle = getBoundingBox().getCenter();
        level.playSound(null, middle.x, middle.y, middle.z, SkylinersRegistry.BLUE_ICE_CRACK.get(), SoundSource.NEUTRAL, CRACK_VOLUME, 0.9F + random.nextFloat() * 0.2F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, SkylinersRegistry.LAV_ICE.get().defaultBlockState()),
            middle.x, middle.y, middle.z, SHARDS, SHARD_SPREAD, SHARD_SPREAD, SHARD_SPREAD, SHARD_SPEED);
        level.sendParticles(ParticleTypes.SNOWFLAKE, middle.x, middle.y, middle.z, FLAKES, SHARD_SPREAD, SHARD_SPREAD, SHARD_SPREAD, SHARD_SPEED / 2);
        discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double range = SEEN_FROM * getViewScale();
        return distance < range * range;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }
}
