package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FlightStripBoardBlockEntity extends BlockEntity {
    public FlightStripBoardBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.FLIGHT_STRIP_BOARD_ENTITY.get(), pos, state);
    }
}
