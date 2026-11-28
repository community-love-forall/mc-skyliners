package dev.skyliners.block;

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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class TiledPanelBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final int COLUMNS = 3;
    public static final int ROWS = 3;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, COLUMNS * ROWS - 1);
    public static final BooleanProperty WALL = BooleanProperty.create("wall");
    public static final int DEPTH = 4;
    private static final VoxelShape UNDER_CEILING = Block.box(0, 16 - DEPTH, 0, 16, 16, 16);
    private static final Map<Direction, VoxelShape> ON_WALL = Map.of(
        Direction.NORTH, Block.box(0, 0, 0, 16, 16, DEPTH),
        Direction.SOUTH, Block.box(0, 0, 16 - DEPTH, 16, 16, 16),
        Direction.WEST, Block.box(0, 0, 0, DEPTH, 16, 16),
        Direction.EAST, Block.box(16 - DEPTH, 0, 0, 16, 16, 16)
    );
    private static final int MIDDLE = COLUMNS * ROWS / 2;

    private final boolean ceilings;

    protected TiledPanelBlock(Properties properties, boolean ceilings) {
        super(properties);
        this.ceilings = ceilings;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0).setValue(WALL, !ceilings));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, WALL);
    }

    public static Direction right(Direction facing) {
        return facing.getClockWise();
    }

    public static Direction face(BlockState state) {
        return state.getValue(WALL) ? state.getValue(FACING).getOpposite() : Direction.DOWN;
    }

    private static Direction onward(BlockState state) {
        return state.getValue(WALL) ? Direction.DOWN : state.getValue(FACING);
    }

    private static BlockPos part(BlockPos origin, BlockState state, int part) {
        return origin.relative(right(state.getValue(FACING)), part % COLUMNS).relative(onward(state), part / COLUMNS);
    }

    public static BlockPos origin(BlockState state, BlockPos pos) {
        int part = state.getValue(PART);
        return pos.relative(right(state.getValue(FACING)), -(part % COLUMNS)).relative(onward(state), -(part / COLUMNS));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        boolean wall = clicked.getAxis().isHorizontal();
        if (!wall && (clicked != Direction.DOWN || !ceilings)) {
            return null;
        }
        Direction facing = wall ? clicked.getOpposite() : context.getHorizontalDirection();
        BlockState middle = defaultBlockState().setValue(FACING, facing).setValue(PART, MIDDLE).setValue(WALL, wall);
        BlockPos origin = origin(middle, context.getClickedPos());
        Level level = context.getLevel();
        for (int part = 0; part < COLUMNS * ROWS; part++) {
            BlockPos at = part(origin, middle, part);
            if (level.isOutsideBuildHeight(at) || !level.getWorldBorder().isWithinBounds(at) || !level.getBlockState(at).canBeReplaced(context)) {
                return null;
            }
        }
        return middle;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.isClientSide) {
            return;
        }
        BlockPos origin = origin(state, pos);
        for (int part = 0; part < COLUMNS * ROWS; part++) {
            if (part != MIDDLE) {
                level.setBlock(part(origin, state, part), state.setValue(PART, part), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        BlockPos origin = origin(state, pos);
        for (int part = 0; part < COLUMNS * ROWS; part++) {
            if (part(origin, state, part).equals(neighbourPos) && !sameAs(neighbour, state, part)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    private boolean sameAs(BlockState other, BlockState state, int part) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING) && other.getValue(WALL) == state.getValue(WALL)
            && other.getValue(PART) == part;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            takeDownRest(level, pos, state);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private void takeDownRest(Level level, BlockPos pos, BlockState state) {
        BlockPos origin = origin(state, pos);
        for (int part = 0; part < COLUMNS * ROWS; part++) {
            BlockPos at = part(origin, state, part);
            if (!at.equals(pos) && level.getBlockState(at).is(this)) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(WALL) ? ON_WALL.get(state.getValue(FACING)) : UNDER_CEILING;
    }
}
