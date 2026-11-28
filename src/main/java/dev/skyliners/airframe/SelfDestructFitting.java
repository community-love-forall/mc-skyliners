package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Mount;
import dev.skyliners.block.SelfDestructButtonBlock;
import dev.skyliners.block.SelfDestructButtonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class SelfDestructFitting {
    private SelfDestructFitting() {
    }

    static BlockState button(Mount mount, Direction facing) {
        return SkylinersRegistry.SELF_DESTRUCT_BUTTON.get().defaultBlockState().setValue(SelfDestructButtonBlock.MOUNT, mount)
            .setValue(SelfDestructButtonBlock.FACING, facing);
    }

    static Fitting linkedTo(BlockPos button, BlockPos autopilot) {
        BlockPos offset = autopilot.subtract(button);
        return (blockEntity, rotation) -> link(blockEntity, offset.rotate(rotation));
    }

    private static void link(BlockEntity blockEntity, BlockPos offset) {
        if (blockEntity instanceof SelfDestructButtonBlockEntity button) {
            button.configure(offset);
        }
    }
}
