package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.RocketSilhouette;
import dev.skyliners.compat.SableFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class RocketGroundFire {
    private static final double FIRE_UNDER = 10;
    private static final int TRIES = 3;
    private static final double SPREAD = 1.3;

    private RocketGroundFire() {
    }

    static void tick(ServerLevel level, SableFlight.State flight, double radio, int footBelow, double thrust) {
        if (!SkylinersConfig.ROCKET_GROUND_FIRE.get() || thrust <= 0 || radio >= FIRE_UNDER
            || !level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) {
            return;
        }
        Vec3 middle = flight.position();
        double reach = RocketSilhouette.body(RocketSilhouette.height() / 2) * RocketSilhouette.scaleOf(footBelow) * SPREAD;
        for (int spot = 0; spot < TRIES; spot++) {
            double way = level.getRandom().nextDouble() * Mth.TWO_PI;
            double out = reach * Math.sqrt(level.getRandom().nextDouble());
            int x = Mth.floor(middle.x + Math.cos(way) * out);
            int z = Mth.floor(middle.z + Math.sin(way) * out);
            ignite(level, new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z));
        }
    }

    private static void ignite(ServerLevel level, BlockPos at) {
        BlockState there = level.getBlockState(at);
        if (!there.canBeReplaced() || !level.getFluidState(at).isEmpty()) {
            return;
        }
        BlockState fire = BaseFireBlock.getState(level, at);
        if (fire.canSurvive(level, at)) {
            level.setBlock(at, fire, Block.UPDATE_ALL);
        }
    }
}
