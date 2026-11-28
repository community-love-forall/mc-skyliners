package dev.skyliners.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public interface TouchPanelBlock {
    int tileAt(BlockGetter level, BlockState state, BlockPos pos, BlockHitResult hit, Vec3 look);

    default BlockPos panelOrigin(BlockState state, BlockPos pos) {
        return pos;
    }
}
