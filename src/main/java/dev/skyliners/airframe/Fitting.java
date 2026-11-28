package dev.skyliners.airframe;

import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;

@FunctionalInterface
public interface Fitting {
    void fit(BlockEntity blockEntity, Rotation rotation);
}
