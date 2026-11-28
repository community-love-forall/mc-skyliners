package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class UldContainerBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<UldContainerBlock> CODEC = simpleCodec(UldContainerBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty FRONT = BooleanProperty.create("front");
    public static final BooleanProperty CONTOUR = BooleanProperty.create("contour");
    public static final IntegerProperty NUMBER = IntegerProperty.create("number", 0, 3);
    private static final Map<Direction, VoxelShape> CONTOUR_BASE = TurnedShapes.of(Shapes.or(
        Block.box(6, 0, 0, 16, 4, 16),
        Block.box(4, 4, 0, 16, 9, 16),
        Block.box(2, 9, 0, 16, 14, 16),
        Block.box(0, 14, 0, 16, 16, 16)
    ));

    public UldContainerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER)
            .setValue(FRONT, true).setValue(CONTOUR, false).setValue(NUMBER, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, FRONT, CONTOUR, NUMBER);
    }

    public static boolean isOrigin(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER && state.getValue(FRONT) && !state.getValue(CONTOUR);
    }

    public static Map<BlockPos, BlockState> corners(BlockPos origin, BlockState state) {
        Direction facing = state.getValue(FACING);
        BlockState base = state.setValue(HALF, DoubleBlockHalf.LOWER).setValue(FRONT, true).setValue(CONTOUR, false);
        Map<BlockPos, BlockState> corners = new LinkedHashMap<>();
        for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
            for (boolean front : List.of(true, false)) {
                for (boolean contour : List.of(false, true)) {
                    BlockState corner = base.setValue(HALF, half).setValue(FRONT, front).setValue(CONTOUR, contour);
                    corners.put(origin.offset(offset(corner, facing)), corner);
                }
            }
        }
        return corners;
    }

    private static BlockPos offset(BlockState corner, Direction facing) {
        BlockPos at = BlockPos.ZERO;
        if (corner.getValue(HALF) == DoubleBlockHalf.UPPER) {
            at = at.above();
        }
        if (!corner.getValue(FRONT)) {
            at = at.relative(facing.getOpposite());
        }
        if (corner.getValue(CONTOUR)) {
            at = at.relative(facing.getCounterClockWise());
        }
        return at;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(NUMBER, context.getLevel().getRandom().nextInt(NUMBER.getPossibleValues().size()));
        Level level = context.getLevel();
        for (BlockPos pos : corners(context.getClickedPos(), state).keySet()) {
            if (pos.getY() >= level.getMaxBuildHeight() || !level.getBlockState(pos).canBeReplaced(context)) {
                return null;
            }
        }
        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        corners(pos, state).forEach((at, corner) -> {
            if (!at.equals(pos)) {
                level.setBlock(at, corner, Block.UPDATE_ALL);
            }
        });
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        Direction facing = state.getValue(FACING);
        BlockState expected = null;
        if (direction == (state.getValue(HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)) {
            expected = state.setValue(HALF, state.getValue(HALF) == DoubleBlockHalf.LOWER ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
        } else if (direction == (state.getValue(FRONT) ? facing.getOpposite() : facing)) {
            expected = state.setValue(FRONT, !state.getValue(FRONT));
        } else if (direction == (state.getValue(CONTOUR) ? facing.getClockWise() : facing.getCounterClockWise())) {
            expected = state.setValue(CONTOUR, !state.getValue(CONTOUR));
        }
        if (expected != null && !neighbour.equals(expected)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && !isOrigin(state)) {
            BlockPos origin = pos.subtract(offset(state, state.getValue(FACING)));
            if (level.getBlockState(origin).is(this)) {
                level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean slanted = state.getValue(HALF) == DoubleBlockHalf.LOWER && state.getValue(CONTOUR);
        return slanted ? CONTOUR_BASE.get(state.getValue(FACING)) : Shapes.block();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
