package dev.skyliners.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class LostTicks {
    private static final int EVERY = 20;

    private LostTicks() {
    }

    static void resume(Level level, BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server && server.getGameTime() % EVERY == 0) {
            rearm(server, pos, state.getBlock(), 1);
        }
    }

    static void rearm(ServerLevel level, BlockPos pos, Block block, int delay) {
        if (!level.getBlockTicks().hasScheduledTick(pos, block)) {
            level.scheduleTick(pos, block, delay);
        }
    }
}
