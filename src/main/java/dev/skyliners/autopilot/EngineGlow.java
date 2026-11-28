package dev.skyliners.autopilot;

import dev.skyliners.block.EngineGrilleBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class EngineGlow {
    private static final double FULL_FROM = 0.1;
    private static final double IDLE_UNDER = 0.05;
    private static final int HOLD = 40;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private int glow = -1;
    private long changedAt = NEVER;

    void tick(ServerLevel level, BlockPos origin, List<BlockPos> grille, float lift, float mains, long now) {
        int wanted = wanted(lift, mains);
        boolean held = glow >= 0 && wanted != 0 && now - changedAt < HOLD;
        if (wanted == glow || held) {
            return;
        }
        glow = wanted;
        changedAt = now;
        for (BlockPos offset : grille) {
            light(level, origin.offset(offset));
        }
    }

    private int wanted(float lift, float mains) {
        if (lift <= 0) {
            return 0;
        }
        boolean full = mains >= FULL_FROM || glow == 2 && mains >= IDLE_UNDER;
        return full ? 2 : 1;
    }

    private void light(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        boolean hers = state.getBlock() instanceof EngineGrilleBlock && !state.getValue(EngineGrilleBlock.BY_HAND);
        if (hers && state.getValue(EngineGrilleBlock.GLOW) != glow) {
            level.setBlock(pos, state.setValue(EngineGrilleBlock.GLOW, glow), Block.UPDATE_CLIENTS);
        }
    }
}
