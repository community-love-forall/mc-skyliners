package dev.skyliners.autopilot;

import dev.skyliners.compat.SableFlight;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class Legs {
    private Legs() {
    }

    static double overGround(Level level, Vec3 foot) {
        Vec3 at = SableFlight.toWorld(level, foot);
        return at.y - level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
    }

    static double lowest(Level level, BlockPos origin, List<BlockPos> feet) {
        double lowest = Double.MAX_VALUE;
        for (BlockPos foot : feet) {
            BlockPos at = origin.offset(foot);
            lowest = Math.min(lowest, overGround(level, new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5)));
        }
        return lowest;
    }
}
