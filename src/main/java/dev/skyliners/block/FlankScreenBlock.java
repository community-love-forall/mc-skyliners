package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FlankScreenBlock extends Block {
    private static final MapCodec<FlankScreenBlock> CODEC = simpleCodec(FlankScreenBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final double TILT_STEP = 5;
    private static final int TILTS = 18;
    public static final IntegerProperty TILT = IntegerProperty.create("tilt", 0, TILTS);
    private static final double DEPTH_STEP = 1 / 16.0;
    private static final int DEPTHS = 36;
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 0, DEPTHS);
    private static final double THICKNESS = 1.5;
    private static final int SLICES = 8;
    private static final VoxelShape[] SHAPES = new VoxelShape[4 * (TILTS + 1) * (DEPTHS + 1)];

    public FlankScreenBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TILT, 0).setValue(DEPTH, 0));
    }

    @Nullable
    public static BlockState under(BlockState base, Direction out, double tilt, double radius, double inner, double bottom) {
        int steps = Mth.clamp((int) Math.round(Math.toDegrees(tilt) / TILT_STEP), 0, TILTS);
        double down = Math.toRadians(steps * TILT_STEP);
        double outward = Math.cos(down);
        double downward = Math.sin(down);
        double surface = radius - inner * outward + bottom * downward;
        double innermost = steps * TILT_STEP <= 45 ? -outward - downward : -2 * downward;
        if (surface <= innermost) {
            return null;
        }
        int depth = Math.max(0, (int) Math.round((outward - surface) / DEPTH_STEP));
        return depth > DEPTHS ? null : base.setValue(FACING, out).setValue(TILT, steps).setValue(DEPTH, depth);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TILT, DEPTH);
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
        int index = (state.getValue(FACING).get2DDataValue() * (TILTS + 1) + state.getValue(TILT)) * (DEPTHS + 1) + state.getValue(DEPTH);
        VoxelShape shape = SHAPES[index];
        if (shape == null) {
            shape = solid(state);
            SHAPES[index] = shape;
        }
        return shape;
    }

    private static VoxelShape solid(BlockState state) {
        double down = Math.toRadians(state.getValue(TILT) * TILT_STEP);
        double outward = Math.cos(down);
        double downward = Math.sin(down);
        double surface = outward - state.getValue(DEPTH) * DEPTH_STEP;
        boolean facesOut = facesOut(state);
        Direction facing = state.getValue(FACING);
        VoxelShape shape = Shapes.empty();
        for (int slice = 0; slice < SLICES; slice++) {
            double from = (double) slice / SLICES;
            double to = (double) (slice + 1) / SLICES;
            double middle = (from + to) / 2;
            AABB box = facesOut
                ? across(facing, true, (surface - THICKNESS + middle * downward) / outward, (surface + middle * downward) / outward, from, to)
                : across(facing, false, from, to, (middle * outward - surface) / downward, (middle * outward - surface + THICKNESS) / downward);
            if (box != null) {
                shape = Shapes.or(shape, Shapes.create(box));
            }
        }
        return shape;
    }

    private static boolean facesOut(BlockState state) {
        return state.getValue(TILT) * TILT_STEP <= 45;
    }

    @Nullable
    private static AABB across(Direction facing, boolean facesOut, double outFrom, double outTo, double upFrom, double upTo) {
        double low = Math.max(outFrom, facesOut ? -1 : 0);
        double high = Math.min(outTo, 1);
        double bottom = Math.max(upFrom, 0);
        double top = Math.min(upTo, facesOut ? 1 : 2);
        if (high <= low || top <= bottom) {
            return null;
        }
        return switch (facing) {
            case WEST -> new AABB(1 - high, bottom, 0, 1 - low, top, 1);
            case SOUTH -> new AABB(0, bottom, low, 1, top, high);
            case NORTH -> new AABB(0, bottom, 1 - high, 1, top, 1 - low);
            default -> new AABB(low, bottom, 0, high, top, 1);
        };
    }

    private static Direction inward(BlockState state) {
        return facesOut(state) ? state.getValue(FACING).getOpposite() : Direction.UP;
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
        if (direction == inward(state) && neighbor.isAir()) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    public static void clear(Level level, AABB around) {
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(around.minX), Mth.floor(around.minY), Mth.floor(around.minZ),
            Mth.floor(around.maxX), Mth.floor(around.maxY), Mth.floor(around.maxZ))) {
            if (level.getBlockState(pos).getBlock() instanceof FlankScreenBlock) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
