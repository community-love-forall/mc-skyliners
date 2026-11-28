package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CrossbowRackBlockEntity extends BlockEntity {
    public CrossbowRackBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.CROSSBOW_RACK_ENTITY.get(), pos, state);
    }
}
