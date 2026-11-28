package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.RocketSilhouette;
import dev.skyliners.compat.SableFlight;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class RocketScorch {
    private static final double SCORCH_UNDER = 12;
    private static final int TRIES = 8;
    private static final double SPREAD = 1.5;
    private static final double CHARRED = 0.6;
    private static final Set<Block> GRASSY = Set.of(Blocks.GRASS_BLOCK, Blocks.MYCELIUM, Blocks.PODZOL, Blocks.MOSS_BLOCK, Blocks.DIRT_PATH);

    private RocketScorch() {
    }

    static void tick(ServerLevel level, SableFlight.State flight, double radio, int footBelow, double thrust) {
        if (!SkylinersConfig.ROCKET_SCORCH.get() || thrust <= 0 || radio >= SCORCH_UNDER) {
            return;
        }
        Vec3 middle = flight.position();
        double reach = RocketSilhouette.body(RocketSilhouette.height() / 2) * RocketSilhouette.scaleOf(footBelow) * SPREAD;
        for (int spot = 0; spot < TRIES; spot++) {
            double way = level.getRandom().nextDouble() * Mth.TWO_PI;
            double out = reach * Math.sqrt(level.getRandom().nextDouble());
            int x = Mth.floor(middle.x + Math.cos(way) * out);
            int z = Mth.floor(middle.z + Math.sin(way) * out);
            scorch(level, new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z), out < reach * CHARRED);
        }
    }

    private static void scorch(ServerLevel level, BlockPos over, boolean charred) {
        BlockState on = level.getBlockState(over);
        if (on.getBlock() instanceof BushBlock || on.getBlock() instanceof SnowLayerBlock) {
            level.setBlock(over, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos ground = over.below();
        if (!GRASSY.contains(level.getBlockState(ground).getBlock())) {
            return;
        }
        level.setBlock(ground, (charred ? Blocks.COARSE_DIRT : Blocks.DIRT).defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, ground.getX() + 0.5, ground.getY() + 1.1, ground.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0.02);
    }
}
