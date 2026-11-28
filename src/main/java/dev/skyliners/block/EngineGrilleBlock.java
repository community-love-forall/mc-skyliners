package dev.skyliners.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class EngineGrilleBlock extends Block {
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 2);
    public static final BooleanProperty BY_HAND = BooleanProperty.create("by_hand");
    private static final int IDLE_LIGHT = 10;
    private static final int FULL_LIGHT = 15;
    private static final int FULL_FROM = 8;

    public EngineGrilleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GLOW, 0).setValue(BY_HAND, false));
    }

    public static int light(BlockState state) {
        return switch (state.getValue(GLOW)) {
            case 1 -> IDLE_LIGHT;
            case 2 -> FULL_LIGHT;
            default -> 0;
        };
    }

    private static int glowFor(int signal) {
        if (signal <= 0) {
            return 0;
        }
        return signal >= FULL_FROM ? 2 : 1;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BY_HAND, true)
            .setValue(GLOW, glowFor(context.getLevel().getBestNeighborSignal(context.getClickedPos())));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moved) {
        if (level.isClientSide || !state.getValue(BY_HAND)) {
            return;
        }
        int glow = glowFor(level.getBestNeighborSignal(pos));
        if (glow != state.getValue(GLOW)) {
            level.setBlock(pos, state.setValue(GLOW, glow), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GLOW, BY_HAND);
    }
}
