package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class SprinklerBlockEntity extends BlockEntity {
    private static final Loaded<SprinklerBlockEntity> LOADED = new Loaded<>(SprinklerBlockEntity.class);
    private static final int REACH = 4;
    private static final int UP = 1;
    private static final int WATER_EVERY = 20;
    private static final int GROW_ONE_IN = 5;
    private static final int SPARKLES = 4;
    private static final double SPARKLE_SPREAD = 0.3;
    private static final double THROW = 3.5;
    private static final double ARC = 1.1;
    public static final double HEAD = 1.25;
    public static final double NOZZLE_REACH = 0.38;
    public static final double LAUNCH = Math.atan(4 * ARC / THROW);
    private static final double SWEEP = 2 * Math.PI / 80;
    private static final int DROPS = 3;
    private static final double SPIT = 0.18;
    private static final double OUT_OF_STEP = 1.3;

    private long until;
    private long sweptTicks;

    public SprinklerBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SPRINKLER_ENTITY.get(), pos, state);
    }

    public static List<SprinklerBlockEntity> near(Level level, BlockPos at, int reach, int rows) {
        return LOADED.in(level).stream()
            .filter(sprinkler -> within(sprinkler.getBlockPos(), at, reach, rows))
            .sorted(Comparator.comparingDouble(sprinkler -> sprinkler.getBlockPos().distSqr(at)))
            .toList();
    }

    private static boolean within(BlockPos pos, BlockPos at, int reach, int rows) {
        return Math.abs(pos.getX() - at.getX()) <= reach && Math.abs(pos.getZ() - at.getZ()) <= reach && Math.abs(pos.getY() - at.getY()) <= rows;
    }

    public void spray(ServerLevel level, long until) {
        this.until = until;
        setChanged();
        if (!getBlockState().getValue(SprinklerBlock.SPRAYING)) {
            level.setBlock(worldPosition, getBlockState().setValue(SprinklerBlock.SPRAYING, true), Block.UPDATE_CLIENTS);
        }
    }

    void serverTick(ServerLevel level, BlockState state) {
        if (!state.getValue(SprinklerBlock.SPRAYING)) {
            return;
        }
        long left = until - level.getGameTime();
        if (left <= 0) {
            level.setBlock(worldPosition, state.setValue(SprinklerBlock.SPRAYING, false), Block.UPDATE_CLIENTS);
        } else if (left % WATER_EVERY == 0) {
            water(level);
        }
    }

    private void water(ServerLevel level) {
        BlockPos from = worldPosition.offset(-REACH, 0, -REACH);
        BlockPos to = worldPosition.offset(REACH, UP, REACH);
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            waterAt(level, at.immutable());
        }
    }

    private static void waterAt(ServerLevel level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        if (state.getBlock() instanceof FarmBlock && state.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE) {
            level.setBlock(at, state.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            return;
        }
        BlockState grown = grown(state);
        if (grown != null && level.getRandom().nextInt(GROW_ONE_IN) == 0) {
            level.setBlock(at, grown, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, SPARKLES, SPARKLE_SPREAD,
                SPARKLE_SPREAD, SPARKLE_SPREAD, 0);
        }
    }

    @Nullable
    private static BlockState grown(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state) ? null : crop.getStateForAge(crop.getAge(state) + 1);
        }
        if (state.getBlock() instanceof StemBlock) {
            int age = state.getValue(StemBlock.AGE);
            return age < StemBlock.MAX_AGE ? state.setValue(StemBlock.AGE, age + 1) : null;
        }
        if (state.getBlock() instanceof SweetBerryBushBlock) {
            int age = state.getValue(SweetBerryBushBlock.AGE);
            return age < SweetBerryBushBlock.MAX_AGE ? state.setValue(SweetBerryBushBlock.AGE, age + 1) : null;
        }
        return null;
    }

    void clientTick(Level level, BlockState state) {
        if (!state.getValue(SprinklerBlock.SPRAYING)) {
            return;
        }
        sweptTicks++;
        RandomSource random = level.getRandom();
        double angle = jetAngle(0);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double tip = NOZZLE_REACH * Math.cos(LAUNCH);
        double x = worldPosition.getX() + 0.5 + cos * tip;
        double y = worldPosition.getY() + HEAD + NOZZLE_REACH * Math.sin(LAUNCH);
        double z = worldPosition.getZ() + 0.5 + sin * tip;
        for (int i = 0; i < DROPS; i++) {
            double out = THROW * random.nextDouble();
            double rise = 4 * ARC * (out / THROW) * (1 - out / THROW);
            level.addParticle(ParticleTypes.FALLING_WATER, x + cos * out, y + rise, z + sin * out, 0, 0, 0);
        }
        level.addParticle(ParticleTypes.SPLASH, x, y, z, cos * SPIT, 0, sin * SPIT);
    }

    public double jetAngle(float partialTick) {
        return ((sweptTicks + partialTick) * SWEEP + (worldPosition.getX() + 2 * worldPosition.getZ()) * OUT_OF_STEP) % (2 * Math.PI);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("SprayUntil", until);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        until = tag.contains("SprayUntil") ? tag.getLong("SprayUntil") : 0;
    }
}
