package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class PortholeBlock extends StandingWindowBlock {
    private static final MapCodec<PortholeBlock> CODEC = simpleCodec(PortholeBlock::new);

    public PortholeBlock(Properties properties) {
        super(properties, Size.PORTHOLE);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DIM, 0));
    }

    @Override
    protected MapCodec<? extends TransparentBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DIM);
    }

    @Nullable
    @Override
    protected IntegerProperty columnProperty() {
        return null;
    }

    @Nullable
    @Override
    protected IntegerProperty rowProperty() {
        return null;
    }

    @Override
    protected FlatWindowBlock lyingFlat() {
        return SkylinersRegistry.FLAT_PORTHOLE.get();
    }

    @Override
    protected BlockState handSet(BlockState piece) {
        return piece;
    }

    @Override
    public boolean setByHand(BlockState piece) {
        return true;
    }
}
