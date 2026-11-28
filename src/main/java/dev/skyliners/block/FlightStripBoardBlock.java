package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FlightStripBoardBlock extends WideScreenBlock {
    private static final MapCodec<FlightStripBoardBlock> CODEC = simpleCodec(FlightStripBoardBlock::new);

    public FlightStripBoardBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntity newScreen(BlockPos pos, BlockState state) {
        return new FlightStripBoardBlockEntity(pos, state);
    }
}
