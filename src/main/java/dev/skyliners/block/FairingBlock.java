package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FairingBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<FairingBlock> CODEC = simpleCodec(FairingBlock::new);
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;
    public static final EnumProperty<StairsShape> SHAPE = BlockStateProperties.STAIRS_SHAPE;
    private final Map<BlockState, VoxelShape> steps;

    public FairingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.TOP).setValue(SHAPE, StairsShape.STRAIGHT));
        steps = getShapeForEachState(FairingBlock::stepsUnder);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, SHAPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        boolean upperHalf = context.getClickLocation().y - context.getClickedPos().getY() > 0.5;
        boolean hangs = clicked == Direction.DOWN || clicked != Direction.UP && upperHalf;
        BlockState placed = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(HALF, hangs ? Half.BOTTOM : Half.TOP);
        return placed.setValue(SHAPE, shapeAt(placed, context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return direction.getAxis().isHorizontal()
            ? state.setValue(SHAPE, shapeAt(state, level, pos))
            : super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    private static StairsShape shapeAt(BlockState state, BlockGetter level, BlockPos pos) {
        Direction cut = state.getValue(FACING);
        BlockState behind = level.getBlockState(pos.relative(cut.getOpposite()));
        if (cutAcross(state, behind) && !sameRun(state, level.getBlockState(pos.relative(behind.getValue(FACING))))) {
            return behind.getValue(FACING) == cut.getCounterClockWise() ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
        }
        BlockState ahead = level.getBlockState(pos.relative(cut));
        if (cutAcross(state, ahead) && !sameRun(state, level.getBlockState(pos.relative(ahead.getValue(FACING).getOpposite())))) {
            return ahead.getValue(FACING) == cut.getCounterClockWise() ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT;
        }
        return StairsShape.STRAIGHT;
    }

    private static boolean cutAcross(BlockState state, BlockState other) {
        return other.getBlock() instanceof FairingBlock && other.getValue(HALF) == state.getValue(HALF)
            && other.getValue(FACING).getAxis() != state.getValue(FACING).getAxis();
    }

    private static boolean sameRun(BlockState state, BlockState other) {
        return other.getBlock() instanceof FairingBlock && other.getValue(HALF) == state.getValue(HALF) && other.getValue(FACING) == state.getValue(FACING);
    }

    private static Direction secondCut(BlockState state) {
        Direction cut = state.getValue(FACING);
        return switch (state.getValue(SHAPE)) {
            case INNER_LEFT, OUTER_LEFT -> cut.getCounterClockWise();
            default -> cut.getClockWise();
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? mirrored : mirrored.setValue(SHAPE, otherHand(state.getValue(SHAPE)));
    }

    private static StairsShape otherHand(StairsShape shape) {
        return switch (shape) {
            case INNER_LEFT -> StairsShape.INNER_RIGHT;
            case INNER_RIGHT -> StairsShape.INNER_LEFT;
            case OUTER_LEFT -> StairsShape.OUTER_RIGHT;
            case OUTER_RIGHT -> StairsShape.OUTER_LEFT;
            case STRAIGHT -> StairsShape.STRAIGHT;
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return steps.get(state);
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    private static VoxelShape stepsUnder(BlockState state) {
        boolean hangs = state.getValue(HALF) == Half.BOTTOM;
        VoxelShape shape = Shapes.empty();
        for (int k = 0; k < 4; k++) {
            double reach = 14 - 4 * k;
            double y0 = hangs ? 12 - 4 * k : 4 * k;
            VoxelShape step = step(state.getValue(FACING), reach, y0);
            shape = Shapes.or(shape, switch (state.getValue(SHAPE)) {
                case STRAIGHT -> step;
                case INNER_LEFT, INNER_RIGHT -> Shapes.or(step, step(secondCut(state), reach, y0));
                case OUTER_LEFT, OUTER_RIGHT -> Shapes.join(step, step(secondCut(state), reach, y0), BooleanOp.AND);
            });
        }
        return shape.optimize();
    }

    private static VoxelShape step(Direction cut, double reach, double y0) {
        return switch (cut) {
            case EAST -> Block.box(0, y0, 0, reach, y0 + 4, 16);
            case WEST -> Block.box(16 - reach, y0, 0, 16, y0 + 4, 16);
            case SOUTH -> Block.box(0, y0, 0, 16, y0 + 4, reach);
            default -> Block.box(0, y0, 16 - reach, 16, y0 + 4, 16);
        };
    }
}
