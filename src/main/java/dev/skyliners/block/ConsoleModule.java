package dev.skyliners.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class ConsoleModule {
    static final int HEIGHT = 6;
    static final VoxelShape SLAB = Block.box(0, 0, 0, 16, HEIGHT, 16);
    static final double BEHIND_PLATE = 11.25;

    private ConsoleModule() {
    }

    static VoxelShape with(double halfWidth, double height) {
        return Shapes.or(SLAB, Block.box(8 - halfWidth, HEIGHT, 8 - halfWidth, 8 + halfWidth, HEIGHT + height, 8 + halfWidth));
    }

    static VoxelShape behindPlate(double halfWidth, double height) {
        return Shapes.or(SLAB, Block.box(8 - halfWidth, HEIGHT, BEHIND_PLATE - halfWidth, 8 + halfWidth, HEIGHT + height, BEHIND_PLATE + halfWidth));
    }
}
