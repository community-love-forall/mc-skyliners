package dev.skyliners.block;

import java.util.function.Supplier;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public class RocketLinedCoverBlock extends ShellBlock {
    public RocketLinedCoverBlock(Properties properties, Supplier<? extends ItemLike> part) {
        super(properties, part);
        registerDefaultState(defaultBlockState().setValue(RocketFinish.PROPERTY, RocketFinish.ENTRY));
    }

    public BlockState lined(int shape, RocketFinish finish) {
        return cut(defaultBlockState(), shape).setValue(RocketFinish.PROPERTY, finish);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RocketFinish.PROPERTY);
    }
}
