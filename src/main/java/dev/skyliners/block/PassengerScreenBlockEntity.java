package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class PassengerScreenBlockEntity extends BlockEntity {
    public static Consumer<PassengerScreenBlockEntity> clientUse = screen -> { };

    public PassengerScreenBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.PASSENGER_SCREEN_ENTITY.get(), pos, state);
    }
}
