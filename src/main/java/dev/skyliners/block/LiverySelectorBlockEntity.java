package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LiverySelectorBlockEntity extends BlockEntity {
    public LiverySelectorBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LIVERY_SELECTOR_ENTITY.get(), pos, state);
    }
}
