package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class AirstairStepBlock extends Block {
    private static final MapCodec<AirstairStepBlock> CODEC = simpleCodec(AirstairStepBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final EnumProperty<Edge> EDGE = EnumProperty.create("edge", Edge.class);
    private static final int RAIL = 2;
    private static final Map<Direction, VoxelShape> STEP = TurnedShapes.of(Shapes.or(box(0, 0, 0, 16, 8, 16), box(0, 8, 0, 16, 16, 8)));
    private static final Map<Direction, VoxelShape> LEFT_RAIL = TurnedShapes.of(box(0, 0, 0, RAIL, 16, 16));
    private static final Map<Direction, VoxelShape> RIGHT_RAIL = TurnedShapes.of(box(16 - RAIL, 0, 0, 16, 16, 16));
    private static final VoxelShape FOOT = box(0, 15.5, 0, 16, 16, 16);
    private static final int LONGEST_FLIGHT = 64;
    private static final int CONTROLLER_REACH = 4;

    public enum Part implements StringRepresentable {
        STEP, GUARD, FOOT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase();
        }
    }

    public enum Edge implements StringRepresentable {
        NONE, LEFT, RIGHT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase();
        }

        Edge mirrored() {
            return this == LEFT ? RIGHT : this == RIGHT ? LEFT : NONE;
        }
    }

    public AirstairStepBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.STEP).setValue(EDGE, Edge.NONE));
    }

    public static BlockState step(BlockState base, Direction up) {
        return base.setValue(FACING, up).setValue(PART, Part.STEP).setValue(EDGE, Edge.NONE);
    }

    public static BlockState foot(BlockState base, Direction up) {
        return base.setValue(FACING, up).setValue(PART, Part.FOOT).setValue(EDGE, Edge.NONE);
    }

    public static BlockState guard(BlockState base, Direction up, Edge edge) {
        return base.setValue(FACING, up).setValue(PART, Part.GUARD).setValue(EDGE, edge);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, EDGE);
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
        Direction facing = state.getValue(FACING);
        if (state.getValue(PART) == Part.STEP) {
            return STEP.get(facing);
        }
        if (state.getValue(PART) == Part.FOOT) {
            return FOOT;
        }
        return switch (state.getValue(EDGE)) {
            case LEFT -> LEFT_RAIL.get(facing);
            case RIGHT -> RIGHT_RAIL.get(facing);
            case NONE -> Shapes.empty();
        };
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return state.getValue(PART) == Part.GUARD && type != PathComputationType.WATER;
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
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(PART) == Part.GUARD && direction == Direction.DOWN && !isStep(neighbor)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PART) != Part.GUARD;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos top = pos;
        for (int i = 0; i < LONGEST_FLIGHT; i++) {
            BlockPos next = top.relative(state.getValue(FACING)).above();
            if (!isStep(level.getBlockState(next))) {
                break;
            }
            top = next;
        }
        BlockPos doorway = top.relative(state.getValue(FACING)).above();
        for (int corner = 0; corner < 4; corner++) {
            if (!level.isLoaded(doorway.offset((corner & 1) == 0 ? -CONTROLLER_REACH : CONTROLLER_REACH, 0,
                (corner & 2) == 0 ? -CONTROLLER_REACH : CONTROLLER_REACH))) {
                return;
            }
        }
        BlockPos from = doorway.offset(-CONTROLLER_REACH, -CONTROLLER_REACH, -CONTROLLER_REACH);
        BlockPos to = doorway.offset(CONTROLLER_REACH, CONTROLLER_REACH, CONTROLLER_REACH);
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            if (level.getBlockEntity(at) instanceof Airstairs airstairs && airstairs.holds(level, pos)) {
                return;
            }
        }
        level.removeBlock(pos, false);
    }

    public static boolean isStep(BlockState state) {
        return state.getBlock() instanceof AirstairStepBlock && state.getValue(PART) == Part.STEP;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(EDGE, state.getValue(EDGE).mirrored());
    }
}
