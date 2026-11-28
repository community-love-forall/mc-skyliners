package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class NavLightBlockEntity extends BlockEntity {
    public NavLightBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.NAV_LIGHT_ENTITY.get(), pos, state);
    }
}
