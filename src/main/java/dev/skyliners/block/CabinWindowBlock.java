package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class CabinWindowBlock extends TransparentBlock {
    private static final MapCodec<CabinWindowBlock> CODEC = simpleCodec(CabinWindowBlock::new);
    public static final BooleanProperty SHADED = BooleanProperty.create("shaded");
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    private static final int MOST_PANES = 64;

    public CabinWindowBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHADED, false).setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    protected MapCodec<? extends TransparentBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHADED, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return defaultBlockState().setValue(UP, goesOn(level, pos, Direction.UP)).setValue(DOWN, goesOn(level, pos, Direction.DOWN));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return join(state, direction, level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            pullShade(level, pos, state);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return !state.getValue(SHADED);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(SHADED) ? level.getMaxLightLevel() : super.getLightBlock(state, level, pos);
    }

    public static boolean isPane(BlockState state) {
        return state.getBlock() instanceof CabinWindowBlock || state.getBlock() instanceof CabinWindowShellBlock;
    }

    static BlockState join(BlockState state, Direction direction, BlockGetter level, BlockPos pos) {
        if (direction.getAxis().isVertical()) {
            return state.setValue(direction == Direction.UP ? UP : DOWN, goesOn(level, pos, direction));
        }
        return state;
    }

    private static boolean goesOn(BlockGetter level, BlockPos pos, Direction way) {
        return goesOn(level::getBlockState, pos, way);
    }

    public static boolean goesOn(Function<BlockPos, BlockState> blocks, BlockPos pos, Direction way) {
        BlockPos row = pos.relative(way);
        if (isPane(blocks.apply(row))) {
            return true;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (isPane(blocks.apply(row.relative(side)))) {
                return true;
            }
        }
        return false;
    }

    static void pullShade(Level level, BlockPos pos, BlockState state) {
        boolean shaded = !state.getValue(SHADED);
        for (BlockPos at : JoinedBlocks.from(level, pos, MOST_PANES, CabinWindowBlock::carriesOn)) {
            level.setBlock(at, level.getBlockState(at).setValue(SHADED, shaded), Block.UPDATE_ALL);
        }
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.6F, shaded ? 0.9F : 1.2F);
    }

    private static boolean carriesOn(BlockState pane, Direction way, BlockState neighbor) {
        return isPane(neighbor) && (way == Direction.UP && pane.getValue(UP) || way == Direction.DOWN && pane.getValue(DOWN));
    }
}
