package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SlideStepBlock extends Block {
    private static final MapCodec<SlideStepBlock> CODEC = simpleCodec(SlideStepBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 1, 8);
    private static final VoxelShape[] SHAPES = new VoxelShape[9];
    private static final int LONGEST_SLIDE = 96;
    private static final int CONTROL_REACH = 3;

    static {
        for (int eighths = 1; eighths <= 8; eighths++) {
            SHAPES[eighths] = box(0, 0, 0, 16, 2 * eighths, 16);
        }
    }

    public SlideStepBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HEIGHT, 8));
    }

    public static BlockState step(BlockState base, Direction up, int eighths) {
        return base.setValue(FACING, up).setValue(HEIGHT, eighths);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HEIGHT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(HEIGHT)];
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        entity.resetFallDistance();
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Direction up = state.getValue(FACING);
        BlockPos top = pos;
        for (int i = 0; i < LONGEST_SLIDE; i++) {
            BlockPos next = top.relative(up);
            if (isStep(level.getBlockState(next))) {
                top = next;
            } else if (isStep(level.getBlockState(next.above()))) {
                top = next.above();
            } else {
                break;
            }
        }
        BlockPos doorway = top.relative(up).above();
        for (int corner = 0; corner < 4; corner++) {
            if (!level.isLoaded(doorway.offset((corner & 1) == 0 ? -CONTROL_REACH : CONTROL_REACH, 0,
                (corner & 2) == 0 ? -CONTROL_REACH : CONTROL_REACH))) {
                return;
            }
        }
        BlockPos from = doorway.offset(-CONTROL_REACH, -CONTROL_REACH, -CONTROL_REACH);
        BlockPos to = doorway.offset(CONTROL_REACH, CONTROL_REACH, CONTROL_REACH);
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            if (level.getBlockEntity(at) instanceof SlideControlBlockEntity slide && slide.holds(level, pos)) {
                return;
            }
        }
        level.removeBlock(pos, false);
    }

    public static boolean isStep(BlockState state) {
        return state.getBlock() instanceof SlideStepBlock;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
