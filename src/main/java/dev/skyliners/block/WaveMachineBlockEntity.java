package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WaveMachineBlockEntity extends BlockEntity {
    private static final int REACH = 24;
    private static final int SPOTS = 6;
    private static final int SPLASHES = 3;
    private static final double JUMP = 0.12;
    private static final double SPREAD = 0.08;
    private static final int WAKE_EVERY = 3;

    @Nullable
    private List<BlockPos> water;

    public WaveMachineBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.WAVE_MACHINE_ENTITY.get(), pos, state);
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, WaveMachineBlockEntity machine) {
        if (!state.getValue(WaveMachineBlock.RUNNING)) {
            machine.water = null;
            return;
        }
        if (machine.water == null) {
            machine.water = openWater(level, pos);
        }
        RandomSource random = level.getRandom();
        for (int spot = 0; spot < SPOTS && !machine.water.isEmpty(); spot++) {
            splash(level, machine.water.get(random.nextInt(machine.water.size())), random);
        }
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, WaveMachineBlockEntity machine) {
        if (state.getValue(WaveMachineBlock.RUNNING)) {
            LostTicks.resume(level, pos, state);
        }
    }

    private static List<BlockPos> openWater(Level level, BlockPos pos) {
        List<BlockPos> water = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-REACH, -1, -REACH), pos.offset(REACH, -1, REACH))) {
            if (level.getFluidState(at).is(FluidTags.WATER) && level.getBlockState(at.above()).isAir()) {
                water.add(at.immutable());
            }
        }
        return water;
    }

    private static void splash(Level level, BlockPos water, RandomSource random) {
        double x = water.getX() + random.nextDouble();
        double z = water.getZ() + random.nextDouble();
        double surface = water.getY() + 0.9;
        for (int splash = 0; splash < SPLASHES; splash++) {
            level.addParticle(ParticleTypes.SPLASH, x, surface, z, random.triangle(0, SPREAD), JUMP * random.nextDouble(), random.triangle(0, SPREAD));
        }
        level.addParticle(ParticleTypes.BUBBLE, x, water.getY() + 0.4, z, 0, JUMP, 0);
        if (random.nextInt(WAKE_EVERY) == 0) {
            level.addParticle(ParticleTypes.FISHING, x, surface, z, random.triangle(0, SPREAD), 0, random.triangle(0, SPREAD));
        }
    }
}
