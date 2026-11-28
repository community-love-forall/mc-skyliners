package dev.skyliners.block;

import com.google.common.collect.ImmutableMap;
import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LedStripLineBlock extends Block {
    public static final IntegerProperty PATH = IntegerProperty.create("path", 0, StripPath.ALL.size() - 1);
    public static final BooleanProperty WRAP_FIRST = BooleanProperty.create("wrap_first");
    public static final BooleanProperty WRAP_SECOND = BooleanProperty.create("wrap_second");
    public static final int BAR = LedStripBlock.BAR;
    private static final float STEEP = 45;

    private static final List<VoxelShape> BARS = StripPath.ALL.stream().map(LedStripLineBlock::bars).toList();

    private final ImmutableMap<BlockState, VoxelShape> shapes;

    public LedStripLineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PATH, StripPath.straightFrom(new StripPath.End(Direction.DOWN, Direction.NORTH),
            Direction.DOWN).index()).setValue(LedStripBlock.BRIGHTNESS, LedStripBlock.BRIGHTEST).setValue(WRAP_FIRST, false)
            .setValue(WRAP_SECOND, false));
        shapes = getShapeForEachState(state -> BARS.get(state.getValue(PATH)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PATH, LedStripBlock.BRIGHTNESS, WRAP_FIRST, WRAP_SECOND);
    }

    public static StripPath path(BlockState state) {
        return StripPath.of(state.getValue(PATH));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace().getOpposite();
        if (!held(level, pos, face)) {
            return null;
        }
        List<StripPath.Joint> waiting = new ArrayList<>();
        List<StripPath.Joint> turnable = new ArrayList<>();
        for (StripPath.End end : endsAt(level, pos, face)) {
            for (StripPath.Joint joint : end.joints(pos)) {
                sortJoint(level, joint, waiting, turnable);
            }
        }
        List<StripPath.Joint> joins = new ArrayList<>(waiting);
        joins.addAll(turnable);
        StripPath path = chosen(joins, face, context);
        return withWraps(defaultBlockState().setValue(PATH, path.index()), path, level, pos)
            .setValue(LedStripBlock.BRIGHTNESS, brightnessBeside(level, pos));
    }

    private void sortJoint(Level level, StripPath.Joint joint, List<StripPath.Joint> waiting, List<StripPath.Joint> turnable) {
        BlockState there = level.getBlockState(joint.at());
        if (!there.is(this)) {
            return;
        }
        if (path(there).has(joint.end())) {
            waiting.add(joint);
        } else if (turnedToward(level, joint.at(), there, joint.end()) != null) {
            turnable.add(joint);
        }
    }

    private static List<StripPath.End> endsAt(LevelReader level, BlockPos pos, Direction face) {
        List<StripPath.End> ends = new ArrayList<>();
        for (Direction on : Direction.values()) {
            boolean lies = on == face || on.getAxis() != face.getAxis() && held(level, pos, on);
            if (lies) {
                StripPath.endsOf(on).stream().filter(end -> on == face || end.edge() != face).forEach(ends::add);
            }
        }
        return ends;
    }

    private static StripPath chosen(List<StripPath.Joint> joins, Direction face, BlockPlaceContext context) {
        for (int one = 0; one < joins.size(); one++) {
            StripPath pair = firstPairWith(joins, one, face);
            if (pair != null) {
                return pair;
            }
        }
        for (StripPath.Joint joint : joins) {
            StripPath straight = StripPath.straightFrom(meeting(joint), face);
            if (straight != null) {
                return straight;
            }
        }
        return StripPath.straightFrom(new StripPath.End(face, lookedAlong(face, context)), face);
    }

    @Nullable
    private static StripPath firstPairWith(List<StripPath.Joint> joins, int one, Direction face) {
        for (int other = one + 1; other < joins.size(); other++) {
            StripPath path = StripPath.between(meeting(joins.get(one)), meeting(joins.get(other)));
            if (path != null && path.faces().contains(face)) {
                return path;
            }
        }
        return null;
    }

    private static StripPath.End meeting(StripPath.Joint joint) {
        StripPath.End there = joint.end();
        return joint.round() ? new StripPath.End(there.edge().getOpposite(), there.face().getOpposite())
            : new StripPath.End(there.face(), there.edge().getOpposite());
    }

    private static Direction lookedAlong(Direction face, BlockPlaceContext context) {
        if (face.getAxis() == Direction.Axis.Y) {
            return context.getHorizontalDirection();
        }
        Player player = context.getPlayer();
        boolean steep = player != null && Math.abs(player.getXRot()) > STEEP;
        return steep ? Direction.UP : face.getClockWise();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.isClientSide) {
            return;
        }
        for (StripPath.End end : path(state).ends()) {
            meetAt(level, pos, end);
        }
        BlockState laid = level.getBlockState(pos);
        if (laid.is(this)) {
            level.setBlock(pos, withWraps(laid, path(laid), level, pos), Block.UPDATE_ALL);
        }
    }

    private void meetAt(Level level, BlockPos pos, StripPath.End end) {
        StripPath.Joint met = firstToMeet(level, end.joints(pos));
        if (met != null) {
            BlockState there = level.getBlockState(met.at());
            StripPath now = path(there).has(met.end()) ? path(there) : turnedToward(level, met.at(), there, met.end());
            level.setBlock(met.at(), withWraps(there.setValue(PATH, now.index()), now, level, met.at()), Block.UPDATE_ALL);
        }
    }

    @Nullable
    private StripPath.Joint firstToMeet(LevelReader level, List<StripPath.Joint> joints) {
        for (StripPath.Joint joint : joints) {
            if (joinsAt(level, joint)) {
                return joint;
            }
        }
        return joints.stream().filter(joint -> turnable(level, joint)).findFirst().orElse(null);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level instanceof Level world && !world.isClientSide) {
            BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1)).forEach(at -> refreshCorners(world, at.immutable()));
        }
    }

    @Override
    public void wasExploded(Level level, BlockPos pos, Explosion explosion) {
        super.wasExploded(level, pos, explosion);
        destroy(level, pos, Blocks.AIR.defaultBlockState());
    }

    private void refreshCorners(Level level, BlockPos at) {
        BlockState there = level.getBlockState(at);
        if (there.is(this)) {
            BlockState now = withWraps(there, path(there), level, at);
            if (now != there) {
                level.setBlock(at, now, Block.UPDATE_ALL);
            }
        }
    }

    private boolean turnable(LevelReader level, StripPath.Joint joint) {
        BlockState there = level.getBlockState(joint.at());
        return there.is(this) && turnedToward(level, joint.at(), there, joint.end()) != null;
    }

    @Nullable
    private StripPath turnedToward(LevelReader level, BlockPos at, BlockState strip, StripPath.End end) {
        StripPath path = path(strip);
        List<StripPath.End> joined = path.ends().stream().filter(own -> joins(level, at, own)).toList();
        if (joined.size() == 2 || !held(level, at, end.face())) {
            return null;
        }
        if (joined.isEmpty()) {
            return StripPath.straightFrom(end, end.face());
        }
        return StripPath.between(joined.get(0), end);
    }

    private boolean joins(LevelReader level, BlockPos at, StripPath.End end) {
        return end.joints(at).stream().anyMatch(joint -> joinsAt(level, joint));
    }

    private boolean joinsAt(LevelReader level, StripPath.Joint joint) {
        BlockState there = level.getBlockState(joint.at());
        return there.is(this) && path(there).has(joint.end());
    }

    private BlockState withWraps(BlockState state, StripPath path, LevelReader level, BlockPos at) {
        return state.setValue(WRAP_FIRST, wraps(level, at, path.first())).setValue(WRAP_SECOND, wraps(level, at, path.second()));
    }

    private boolean wraps(LevelReader level, BlockPos at, StripPath.End end) {
        return end.joints(at).stream().anyMatch(joint -> joint.round() && joinsAt(level, joint));
    }

    private static boolean held(LevelReader level, BlockPos pos, Direction face) {
        BlockPos behind = pos.relative(face);
        return level.getBlockState(behind).isFaceSturdy(level, behind, face.getOpposite(), SupportType.CENTER);
    }

    private static int brightnessBeside(LevelReader level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockState beside = level.getBlockState(pos.relative(side));
            if (beside.getBlock() instanceof LedStripLineBlock || beside.getBlock() instanceof LedStripBlock) {
                return beside.getValue(LedStripBlock.BRIGHTNESS);
            }
        }
        return LedStripBlock.BRIGHTEST;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return path(state).faces().stream().allMatch(face -> held(level, pos, face));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos,
        BlockPos neighbourPos) {
        if (path(state).faces().contains(direction) && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    private static VoxelShape bars(StripPath path) {
        VoxelShape shape = Shapes.empty();
        for (StripPath.Arm arm : path.arms()) {
            shape = Shapes.or(shape, arm(arm.face(), arm.edge()));
        }
        return shape;
    }

    private static VoxelShape arm(Direction face, Direction edge) {
        double[] low = new double[3];
        double[] high = new double[3];
        for (Direction.Axis axis : Direction.Axis.values()) {
            int i = axis.ordinal();
            boolean out = (axis == face.getAxis() ? face : edge).getAxisDirection() == Direction.AxisDirection.POSITIVE;
            low[i] = axis == face.getAxis() ? (out ? 16 - BAR : 0) : axis == edge.getAxis() ? (out ? 8 - BAR / 2.0 : 0) : 8 - BAR / 2.0;
            high[i] = axis == face.getAxis() ? low[i] + BAR : axis == edge.getAxis() ? (out ? 16 : 8 + BAR / 2.0) : 8 + BAR / 2.0;
        }
        return Block.box(low[0], low[1], low[2], high[0], high[1], high[2]);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror::mirror);
    }

    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        StripPath path = path(state);
        StripPath now = path.turned(turn);
        boolean kept = now.first().equals(new StripPath.End(turn.apply(path.first().face()), turn.apply(path.first().edge())));
        boolean firstWraps = state.getValue(kept ? WRAP_FIRST : WRAP_SECOND);
        boolean secondWraps = state.getValue(kept ? WRAP_SECOND : WRAP_FIRST);
        return state.setValue(PATH, now.index()).setValue(WRAP_FIRST, firstWraps).setValue(WRAP_SECOND, secondWraps);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(SkylinersRegistry.LED_STRIP_ITEM.get());
    }
}
