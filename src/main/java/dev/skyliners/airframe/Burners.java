package dev.skyliners.airframe;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

final class Burners {
    private Burners() {
    }

    static Fitting turnedDown(int gas) {
        return (blockEntity, rotation) -> set(blockEntity, gas);
    }

    private static void set(BlockEntity blockEntity, int gas) {
        if (blockEntity.getLevel() == null) {
            return;
        }
        HolderLookup.Provider registries = blockEntity.getLevel().registryAccess();
        CompoundTag data = blockEntity.saveWithoutMetadata(registries);
        data.putInt("ScrollValue", gas);
        blockEntity.loadWithComponents(data, registries);
    }
}
