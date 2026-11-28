package dev.skyliners.block;

import java.util.function.Supplier;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class DimmingGlassBlock extends CockpitGlassBlock {
    public static final BooleanProperty LINED = BooleanProperty.create("lined");

    public DimmingGlassBlock(Properties properties, Supplier<? extends ItemLike> part) {
        super(properties, part);
        registerDefaultState(defaultBlockState().setValue(OvalWindowPieceBlock.DIM, 0).setValue(LINED, false));
    }

    public static boolean lined(BlockState state) {
        return state.getBlock() instanceof DimmingGlassBlock && state.getValue(LINED);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OvalWindowPieceBlock.DIM, LINED);
    }
}
