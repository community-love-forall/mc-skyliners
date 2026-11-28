package dev.skyliners.club;

import com.mojang.serialization.MapCodec;
import dev.skyliners.block.TurnedShapes;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BandstandBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<BandstandBlock> CODEC = simpleCodec(BandstandBlock::new);
    public static final int FOOTLIGHTS = 9;
    private static final VoxelShape NORTH = Shapes.or(Block.box(-16, 0, 0, 32, 3, 16), Block.box(4, 3, 4, 12, 14, 12),
        Block.box(-11.2, 3, 4, -3.2, 14, 12), Block.box(19.2, 3, 4, 27.2, 14, 12));
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(NORTH);

    public BandstandBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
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
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BandstandBlockEntity(pos, state);
    }
}
