package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class RoverPanelBlockEntity extends BlockEntity {
    public RoverPanelBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ROVER_PANEL_ENTITY.get(), pos, state);
    }
}
