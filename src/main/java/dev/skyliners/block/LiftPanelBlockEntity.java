package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LiftPanelBlockEntity extends BlockEntity {
    public LiftPanelBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LIFT_PANEL_ENTITY.get(), pos, state);
    }
}
