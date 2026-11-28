package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BubbleLevelBlockEntity extends BlockEntity {
    public BubbleLevelBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.BUBBLE_LEVEL_ENTITY.get(), pos, state);
    }
}
