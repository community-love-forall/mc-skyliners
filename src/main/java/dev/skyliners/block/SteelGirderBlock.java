package dev.skyliners.block;

import com.google.common.collect.Maps;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SteelGirderBlock extends RotatedPillarBlock {
    private static final MapCodec<SteelGirderBlock> CODEC = simpleCodec(SteelGirderBlock::new);
    public static final EnumProperty<Joint> NORTH = EnumProperty.create("north", Joint.class);
    public static final EnumProperty<Joint> EAST = EnumProperty.create("east", Joint.class);
    public static final EnumProperty<Joint> SOUTH = EnumProperty.create("south", Joint.class);
    public static final EnumProperty<Joint> WEST = EnumProperty.create("west", Joint.class);
    public static final EnumProperty<Joint> UP = EnumProperty.create("up", Joint.class);
    public static final EnumProperty<Joint> DOWN = EnumProperty.create("down", Joint.class);
    public static final Map<Direction, EnumProperty<Joint>> JOINTS = Maps.immutableEnumMap(Map.of(
        Direction.NORTH, NORTH,
        Direction.EAST, EAST,
        Direction.SOUTH, SOUTH,
        Direction.WEST, WEST,
        Direction.UP, UP,
        Direction.DOWN, DOWN));
    private static final double INSET = 1;
    private static final double FOOTING = 4.5;

    private final Map<BlockState, VoxelShape> shapes;

    public SteelGirderBlock(Properties properties) {
        super(properties);
        BlockState unjoined = defaultBlockState();
        for (EnumProperty<Joint> joint : JOINTS.values()) {
            unjoined = unjoined.setValue(joint, Joint.NONE);
        }
        registerDefaultState(unjoined);
        shapes = getShapeForEachState(SteelGirderBlock::shapeOf);
    }

    @Override
    public MapCodec<? extends RotatedPillarBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    public enum Joint implements StringRepresentable {
        NONE("none"),
        GIRDER("girder"),
        FIXED("fixed");

        private final String name;

        Joint(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placed = super.getStateForPlacement(context);
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return placed == null ? null : joined(placed, way -> level.getBlockState(pos.relative(way)), level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        return withJoint(state, direction, neighbour, level, neighbourPos);
    }

    public static BlockState joined(BlockState state, Function<Direction, BlockState> beside) {
        return joined(state, beside, EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private static BlockState joined(BlockState state, Function<Direction, BlockState> beside, BlockGetter level,
                                     BlockPos pos) {
        BlockState joined = state;
        for (Direction way : Direction.values()) {
            joined = withJoint(joined, way, beside.apply(way), level, pos.relative(way));
        }
        return joined;
    }

    private static BlockState withJoint(BlockState state, Direction way, BlockState beside, BlockGetter level,
                                        BlockPos besidePos) {
        boolean firm = beside.isFaceSturdy(level, besidePos, way.getOpposite());
        return state.setValue(JOINTS.get(way), joint(state.getValue(AXIS), way, beside, firm));
    }

    private static Joint joint(Direction.Axis axis, Direction way, BlockState beside, boolean firm) {
        boolean along = way.getAxis() == axis;
        if (beside.getBlock() instanceof SteelGirderBlock) {
            Direction.Axis besideAxis = beside.getValue(AXIS);
            boolean meets = along || besideAxis == way.getAxis() || crossing(axis, way, besideAxis);
            return meets ? Joint.GIRDER : Joint.NONE;
        }
        return along && firm ? Joint.FIXED : Joint.NONE;
    }

    private static boolean crossing(Direction.Axis axis, Direction way, Direction.Axis besideAxis) {
        return way.getAxis().isVertical() && axis.isHorizontal() && besideAxis.isHorizontal() && besideAxis != axis;
    }

    private static boolean footed(BlockState state) {
        return state.getValue(AXIS) == Direction.Axis.Y && state.getValue(DOWN) == Joint.FIXED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    private static VoxelShape shapeOf(BlockState state) {
        Direction.Axis axis = state.getValue(AXIS);
        VoxelShape shape = outline(axis, null);
        for (Direction way : Direction.values()) {
            if (way.getAxis() != axis && state.getValue(JOINTS.get(way)) == Joint.GIRDER) {
                shape = Shapes.or(shape, outline(axis, way));
            }
        }
        return footed(state) ? Shapes.or(shape, Block.box(0, 0, 0, 16, FOOTING, 16)) : shape;
    }

    private static VoxelShape outline(Direction.Axis axis, @Nullable Direction reaching) {
        double[] from = {INSET, INSET, INSET};
        double[] to = {16 - INSET, 16 - INSET, 16 - INSET};
        from[axis.ordinal()] = 0;
        to[axis.ordinal()] = 16;
        if (reaching != null) {
            int across = reaching.getAxis().ordinal();
            boolean positive = reaching.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            from[across] = positive ? 16 - INSET : 0;
            to[across] = positive ? 16 : INSET;
        }
        return Block.box(from[0], from[1], from[2], to[0], to[1], to[2]);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState beside, Direction side) {
        Direction.Axis axis = state.getValue(AXIS);
        boolean end = side.getAxis() == axis;
        boolean endToEnd = beside.getBlock() instanceof SteelGirderBlock && beside.getValue(AXIS) == axis;
        boolean covered = end && (state.getValue(JOINTS.get(side)) != Joint.NONE || endToEnd);
        return covered || super.skipRendering(state, beside, side);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = super.rotate(state, rotation);
        for (Direction way : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(JOINTS.get(rotation.rotate(way)), state.getValue(JOINTS.get(way)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Direction way : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(JOINTS.get(mirror.mirror(way)), state.getValue(JOINTS.get(way)));
        }
        return turned;
    }
}
