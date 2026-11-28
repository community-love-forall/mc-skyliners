package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FlightDisplayBlockEntity extends BlockEntity {
    public FlightDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.FLIGHT_DISPLAY_ENTITY.get(), pos, state);
    }
}
