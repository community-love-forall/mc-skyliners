package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WindSockBlockEntity extends BlockEntity {
    public WindSockBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.WIND_SOCK_ENTITY.get(), pos, state);
    }
}
