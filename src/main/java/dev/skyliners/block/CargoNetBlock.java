package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CargoNetBlock extends CrossCollisionBlock {
    private static final MapCodec<CargoNetBlock> CODEC = simpleCodec(CargoNetBlock::new);
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    private static final float WEBBING = 1.0F;
    private static final float HEIGHT = 16.0F;
    private static final Map<Direction, VoxelShape> TRACK = TurnedShapes.of(Block.box(7.25, 15, 0, 8.75, 16, 8));
    private static final Map<Direction, VoxelShape> FOOT = TurnedShapes.of(Block.box(6.5, 0, 0, 9.5, 1.5, 8));
    private static final VoxelShape EDGE_STRAP = Block.box(6.75, 0, 6.75, 9.25, 16, 9.25);
    private final Map<BlockState, VoxelShape> fittings;

    public CargoNetBlock(Properties properties) {
        super(WEBBING, WEBBING, HEIGHT, HEIGHT, HEIGHT, properties);
        registerDefaultState(stateDefinition.any()
            .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
            .setValue(UP, false).setValue(DOWN, false).setValue(WATERLOGGED, false));
        Map<BlockState, VoxelShape> shapes = new HashMap<>();
        for (BlockState state : stateDefinition.getPossibleStates()) {
            shapes.put(state, fittingsOf(state));
        }
        fittings = Map.copyOf(shapes);
    }

    @Override
    protected MapCodec<? extends CrossCollisionBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, WATERLOGGED);
    }

    public static boolean isNet(BlockState state) {
        return state.getBlock() instanceof CargoNetBlock;
    }

    public static boolean joins(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        BlockState beside = level.getBlockState(next);
        if (isNet(beside)) {
            return true;
        }
        return !isExceptionForConnection(beside) && beside.isFaceSturdy(level, next, side.getOpposite())
            && isNet(level.getBlockState(pos.relative(side.getOpposite())));
    }

    public BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(level, pos, side));
        }
        return state.setValue(UP, isNet(level.getBlockState(pos.above()))).setValue(DOWN, isNet(level.getBlockState(pos.below())));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        return joined(defaultBlockState(), context.getLevel(), pos)
            .setValue(WATERLOGGED, context.getLevel().getFluidState(pos).getType() == Fluids.WATER);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (side.getAxis().isVertical()) {
            return state.setValue(side == Direction.UP ? UP : DOWN, isNet(neighbour));
        }
        return state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(level, pos, side))
            .setValue(PROPERTY_BY_DIRECTION.get(side.getOpposite()), joins(level, pos, side.getOpposite()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context.isHoldingItem(asItem()) || context.isDescending()) {
            return super.getShape(state, level, pos, context);
        }
        return fittings.get(state);
    }

    private static VoxelShape fittingsOf(BlockState state) {
        VoxelShape shape = edgeStrap(state) ? EDGE_STRAP : Shapes.empty();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(PROPERTY_BY_DIRECTION.get(side))) {
                if (!state.getValue(UP)) {
                    shape = Shapes.or(shape, TRACK.get(side));
                }
                if (!state.getValue(DOWN)) {
                    shape = Shapes.or(shape, FOOT.get(side));
                }
            }
        }
        return shape;
    }

    private static boolean edgeStrap(BlockState state) {
        return !(state.getValue(NORTH) && state.getValue(SOUTH)) && !(state.getValue(EAST) && state.getValue(WEST));
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbour, Direction side) {
        if (neighbour.is(this) && (side.getAxis().isVertical()
            || state.getValue(PROPERTY_BY_DIRECTION.get(side)) && neighbour.getValue(PROPERTY_BY_DIRECTION.get(side.getOpposite())))) {
            return true;
        }
        return super.skipRendering(state, neighbour, side);
    }
}
