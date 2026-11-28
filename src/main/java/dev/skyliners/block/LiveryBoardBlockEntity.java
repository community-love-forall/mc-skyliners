package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LiveryBoardBlockEntity extends BlockEntity {
    public LiveryBoardBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LIVERY_BOARD_ENTITY.get(), pos, state);
    }
}
