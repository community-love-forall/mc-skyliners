package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class LiftBoardBlockEntity extends LiftStopBlockEntity {
    public LiftBoardBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LIFT_BOARD_ENTITY.get(), pos, state);
    }
}
