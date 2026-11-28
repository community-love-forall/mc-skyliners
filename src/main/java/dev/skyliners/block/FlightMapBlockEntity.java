package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FlightMapBlockEntity extends BlockEntity {
    public FlightMapBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.FLIGHT_MAP_ENTITY.get(), pos, state);
    }
}
