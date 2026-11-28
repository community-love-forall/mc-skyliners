package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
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

public class RampPlateBlock extends Block {
    private static final MapCodec<RampPlateBlock> CODEC = simpleCodec(RampPlateBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final int HIGHEST = 24;
    public static final int STEEPEST = 8;
    public static final IntegerProperty TOP = IntegerProperty.create("top", 1, HIGHEST);
    public static final IntegerProperty DROP = IntegerProperty.create("drop", 0, STEEPEST);
    private static final Map<Integer, Map<Direction, VoxelShape>> SHAPES = new HashMap<>();

    static {
        for (int top = 1; top <= HIGHEST; top++) {
            for (int drop = 0; drop <= STEEPEST; drop++) {
                SHAPES.put(key(top, drop), TurnedShapes.of(RampDeckBlock.slope(top, drop)));
            }
        }
    }

    public RampPlateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TOP, RampDeckBlock.FULL).setValue(DROP, 0));
    }

    @Nullable
    public static BlockState plate(BlockState base, Direction up, int top, int drop) {
        if (top < 1 || top > HIGHEST || drop < 0 || drop > STEEPEST || SHAPES.get(key(top, drop)).get(Direction.NORTH).isEmpty()) {
            return null;
        }
        return base.setValue(FACING, up).setValue(TOP, top).setValue(DROP, drop);
    }

    private static int key(int top, int drop) {
        return top * (STEEPEST + 1) + drop;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TOP, DROP);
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
        return SHAPES.get(key(state.getValue(TOP), state.getValue(DROP))).get(state.getValue(FACING));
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
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        RampDeckBlock.takeAwayIfLeftover(level, pos);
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
