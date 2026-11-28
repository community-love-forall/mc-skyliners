package dev.skyliners.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public interface Airstairs {
    record Frame(BlockPos at, Direction out, Direction right) {
    }

    @Nullable
    Frame frame();

    @Nullable
    AirstairFlight.Motion motion(float partialTick);

    boolean holds(Level level, BlockPos pos);
}
