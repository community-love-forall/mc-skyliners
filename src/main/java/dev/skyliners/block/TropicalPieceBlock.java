package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TropicalPieceBlock extends HorizontalDirectionalBlock {
    public static final VoxelShape PALM = Shapes.or(Block.box(4.5, 0, 4.5, 11.5, 5.5, 11.5), Block.box(7, 5.5, 7, 9, 16, 9));
    public static final VoxelShape PARASOL = Shapes.or(Block.box(5, 0, 5, 11, 1, 11), Block.box(7.5, 1, 7.5, 8.5, 16, 8.5));
    private final Map<Direction, VoxelShape> shapes;
    private final MapCodec<TropicalPieceBlock> codec;

    public TropicalPieceBlock(Properties properties, VoxelShape shape) {
        super(properties);
        this.shapes = TurnedShapes.of(shape);
        this.codec = simpleCodec(made -> new TropicalPieceBlock(made, shape));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }
}
