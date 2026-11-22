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

/**
 * What a zeppelin's flank screens are solid with (see {@link dev.skyliners.airframe.FlankScreen}): the screens are only
 * drawn, a little off the cover, so these blocks are laid with the zeppelin in the air between the cover and the
 * screens, each solid from the screen's surface down into the cover, and whoever walks or flies into a screen is
 * stopped at its picture instead of passing through it. A hull this big curves too little across a block to tell, so
 * the surface crosses each block flat: FACING is the way out of the flank, TILT how far the surface faces down from
 * level, and DEPTH how far in from the block's outermost corner it lies. A block is solid in the block inward of it
 * too, the one beside it toward the hull where the screen faces more out than down and the one over it where it faces
 * more down, as a cover block cut back from the curve would leave a gap under the screen. Drawn by nothing and cannot
 * be aimed at, mined or blown up, and drops nothing; nothing can be built against a screen either, as a click on it
 * lands on the hull behind and the place in front of that is taken. Once the block it reaches into is gone, it goes
 * too, so none stays behind when the hull is taken apart, and they go with the board that draws the screens.
 */
public class FlankScreenBlock extends Block {
    private static final MapCodec<FlankScreenBlock> CODEC = simpleCodec(FlankScreenBlock::new);
    /** The way out of the flank, level. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /**
     * How many degrees each step of TILT is, and how many steps it has: from 0, facing straight out, to 18, facing
     * straight down, ninety degrees on.
     */
    private static final double TILT_STEP = 5;
    private static final int TILTS = 18;
    /** How far the screen's surface faces down from level, in steps of {@link #TILT_STEP} degrees. */
    public static final IntegerProperty TILT = IntegerProperty.create("tilt", 0, TILTS);
    /**
     * How long each step of DEPTH is, in blocks, and how many steps it has: 36 sixteenths, two blocks and a quarter, as
     * far in as the surface can lie and still pass through the block or the one inward of it, at the tilt that reaches
     * furthest; less far at the others (see {@link #under}).
     */
    private static final double DEPTH_STEP = 1 / 16.0;
    private static final int DEPTHS = 36;
    /** How far in from the block's outermost corner the screen's surface lies, in steps of {@link #DEPTH_STEP}. */
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 0, DEPTHS);
    /** How deep under the screen's surface a block is solid, in blocks: down into the cover however it is cut. */
    private static final double THICKNESS = 1.5;
    /** How many slices a block's solid part is built of, across the way the surface slopes through it. */
    private static final int SLICES = 8;
    /**
     * Each state's shape, worked out the first time it is asked for, on the server or a client: two working it out at
     * once only work it out twice, as a shape never changes once made.
     */
    private static final VoxelShape[] SHAPES = new VoxelShape[4 * (TILTS + 1) * (DEPTHS + 1)];

    public FlankScreenBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TILT, 0).setValue(DEPTH, 0));
    }

    /**
     * The block for a place under a screen, or null where the screen's surface passes through neither it nor the block
     * inward of it: the way out of the flank there, how far the surface faces down from level, in radians, how far it
     * lies out from the hull's axis, and how far out from the axis the block's inner side is and how high over it the
     * block's bottom, in blocks.
     */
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
        // Where the surface lies past the block's outermost corner, it is taken through it: the block is solid all
        // through, as its slab is deeper than the block is across.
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

    /** Nothing to aim at: clicks go through to the hull behind, as they would past the drawn screen. */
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

    /**
     * What of the block and the one inward of it lies under the screen's surface and within {@link #THICKNESS} of it,
     * in slices across the way the surface slopes, each as deep as the surface is over its middle. Worked out across
     * the block as though it faced east, out being up the x axis.
     */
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

    /** Whether the screen's surface faces more out than down through the block, so it reaches toward the hull. */
    private static boolean facesOut(BlockState state) {
        return state.getValue(TILT) * TILT_STEP <= 45;
    }

    /**
     * A box from so far out to so far out and from so high to so high, in the block's own frame facing east, turned to
     * face the way the block does: out runs from the block inward of it to its outer side where the surface faces more
     * out than down, up from its bottom to the top of the block over it where more down. Null where nothing is left.
     */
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

    /** The way to the block it reaches into: toward the hull where the screen faces more out than down, else up. */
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

    /** Goes with the hull: once the block it reaches into is gone, whether the cover's or another of these. */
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

    /** Takes away every one of these in a box: the screens' own, once the board that draws them is gone. */
    public static void clear(Level level, AABB around) {
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(around.minX), Mth.floor(around.minY), Mth.floor(around.minZ),
            Mth.floor(around.maxX), Mth.floor(around.maxY), Mth.floor(around.maxZ))) {
            if (level.getBlockState(pos).getBlock() instanceof FlankScreenBlock) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
