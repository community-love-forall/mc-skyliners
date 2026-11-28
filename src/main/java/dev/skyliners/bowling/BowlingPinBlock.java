package dev.skyliners.bowling;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Mount;
import dev.skyliners.block.Mounting;
import dev.skyliners.block.TurnedShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BowlingPinBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<BowlingPinBlock> CODEC = simpleCodec(BowlingPinBlock::new);
    public static final BooleanProperty ON_LANE = BooleanProperty.create("on_lane");
    public static final BooleanProperty SHIFTED = BooleanProperty.create("shifted");
    public static final EnumProperty<Pose> POSE = EnumProperty.create("pose", Pose.class);
    private static final List<Mount> MOUNTS = List.of(Mount.FLOOR);
    private static final VoxelShape STANDING = Block.box(6, 0, 6, 10, 13, 10);
    private static final VoxelShape LYING = Block.box(6, 0, 3, 10, 4, 16);
    private static final double SHIFT = 0.5;
    private static final VoxelShape BOARD = Block.box(0, 0, 0, 16, 1, 16);
    private static final int SHAPE_KINDS = 8;
    private static final List<Map<Direction, VoxelShape>> SHAPES = shapes();
    private static final int WOBBLE_TICKS = 3;
    private static final int RESET_TICKS = 100;
    private static final float TOPPLE_CHANCE = 0.8F;
    private static final double TOPPLE_ACROSS = 0.75;
    private static final int RACK_REACH = 4;
    private static final int STRIKE_LEAST = 6;
    private static final float CLONK_VOLUME = 0.9F;
    private static final float CLONK_SPREAD = 0.15F;
    private static final float RESET_VOLUME = 0.6F;
    private static final float RESET_PITCH = 1.3F;
    private static final float NUDGE_VOLUME = 0.8F;
    private static final float NUDGE_PITCH = 1.4F;
    private static final int STRIKE_SPARKS = 40;
    private static final double SPARKS_ACROSS = 1.0;
    private static final double SPARKS_UP = 0.5;
    private static final double SPARKS_SPEED = 0.1;
    private static final float FANFARE_VOLUME = 1.0F;
    private static final int BEHIND_REACH = 1;

    public enum Pose implements StringRepresentable {
        STANDING,
        WOBBLING,
        FALLEN;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public BowlingPinBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHIFTED, false).setValue(POSE, Pose.STANDING)
            .setValue(ON_LANE, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHIFTED, POSE, ON_LANE);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (Mounting.support(context, MOUNTS) == null) {
            return null;
        }
        boolean onLane = context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof BowlingLaneBlock;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(ON_LANE, onLane);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }

    private static VoxelShape shape(BlockState state) {
        boolean lying = state.getValue(POSE) == Pose.FALLEN;
        return SHAPES.get(shapeIndex(state.getValue(SHIFTED), lying, state.getValue(ON_LANE))).get(state.getValue(FACING));
    }

    private static int shapeIndex(boolean shifted, boolean lying, boolean onLane) {
        return (shifted ? 1 : 0) + (lying ? 2 : 0) + (onLane ? 4 : 0);
    }

    private static List<Map<Direction, VoxelShape>> shapes() {
        List<Map<Direction, VoxelShape>> shapes = new ArrayList<>();
        for (int index = 0; index < SHAPE_KINDS; index++) {
            VoxelShape pin = ((index & 2) != 0 ? LYING : STANDING).move((index & 1) != 0 ? -SHIFT : 0, 0, 0);
            shapes.add(TurnedShapes.of((index & 4) != 0 ? Shapes.or(BOARD, pin.move(0, BOARD.max(Direction.Axis.Y), 0)) : pin));
        }
        return List.copyOf(shapes);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean ball = context instanceof EntityCollisionContext rolling && rolling.getEntity() instanceof BowlingBall;
        return ball ? Shapes.empty() : shape(state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && state.getValue(POSE) != Pose.STANDING) {
            settle(server, pos, state);
        } else if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.cycle(SHIFTED));
            level.playSound(null, pos, SoundEvents.BAMBOO_WOOD_HIT, SoundSource.BLOCKS, NUDGE_VOLUME, NUDGE_PITCH);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel server && state.getValue(POSE) != Pose.FALLEN) {
            knock(server, pos, state);
        }
    }

    public static double[] middle(BlockState state, BlockPos pos) {
        Direction right = state.getValue(FACING).getCounterClockWise();
        double shift = state.getValue(SHIFTED) ? SHIFT : 0;
        return new double[]{pos.getX() + 0.5 + right.getStepX() * shift, pos.getZ() + 0.5 + right.getStepZ() * shift};
    }

    public static boolean touches(BlockState state, BlockPos pos, AABB box) {
        boolean onLane = state.getValue(ON_LANE);
        VoxelShape pin = SHAPES.get(shapeIndex(state.getValue(SHIFTED), false, false)).get(state.getValue(FACING));
        return state.getValue(POSE) == Pose.STANDING && pin.bounds().move(pos).move(0, onLane ? BOARD.max(Direction.Axis.Y) : 0, 0).intersects(box);
    }

    public static void knock(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state.setValue(POSE, Pose.FALLEN));
        level.scheduleTick(pos, state.getBlock(), RESET_TICKS);
        level.playSound(null, pos, SkylinersRegistry.BOWLING_PIN_CLONK.get(), SoundSource.BLOCKS, CLONK_VOLUME,
            1 + (level.random.nextFloat() * 2 - 1) * CLONK_SPREAD);
        wobbleBehind(level, pos, state);
        if (rackDown(level, pos, state)) {
            strike(level, pos);
        }
    }

    private static void wobbleBehind(ServerLevel level, BlockPos pos, BlockState state) {
        Direction away = state.getValue(FACING).getOpposite();
        Direction side = away.getClockWise();
        double[] from = middle(state, pos);
        for (int step = -BEHIND_REACH; step <= BEHIND_REACH; step++) {
            BlockPos behind = pos.relative(away).relative(side, step);
            BlockState pin = level.getBlockState(behind);
            if (!(pin.getBlock() instanceof BowlingPinBlock) || pin.getValue(POSE) != Pose.STANDING || level.random.nextFloat() >= TOPPLE_CHANCE) {
                continue;
            }
            double[] to = middle(pin, behind);
            double across = (to[0] - from[0]) * side.getStepX() + (to[1] - from[1]) * side.getStepZ();
            if (Math.abs(across) <= TOPPLE_ACROSS) {
                level.setBlockAndUpdate(behind, pin.setValue(POSE, Pose.WOBBLING));
                level.scheduleTick(behind, pin.getBlock(), WOBBLE_TICKS);
            }
        }
    }

    private static boolean rackDown(ServerLevel level, BlockPos pos, BlockState state) {
        int pins = 0;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-RACK_REACH, 0, -RACK_REACH), pos.offset(RACK_REACH, 0, RACK_REACH))) {
            BlockState pin = level.getBlockState(at);
            if (!(pin.getBlock() instanceof BowlingPinBlock)) {
                continue;
            }
            if (pin.getValue(POSE) != Pose.FALLEN) {
                return false;
            }
            pins++;
        }
        return pins >= STRIKE_LEAST;
    }

    private static void strike(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SkylinersRegistry.BOWLING_STRIKE.get(), SoundSource.BLOCKS, FANFARE_VOLUME, 1.0F);
        level.sendParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, STRIKE_SPARKS,
            SPARKS_ACROSS, SPARKS_UP, SPARKS_ACROSS, SPARKS_SPEED);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        settle(level, pos, state);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(POSE) != Pose.STANDING;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        settle(level, pos, state);
    }

    private static void settle(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getValue(POSE) == Pose.WOBBLING) {
            knock(level, pos, state);
        } else if (state.getValue(POSE) == Pose.FALLEN) {
            standUp(level, pos, state);
        }
    }

    private static void standUp(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state.setValue(POSE, Pose.STANDING));
        level.playSound(null, pos, SoundEvents.BAMBOO_WOOD_PLACE, SoundSource.BLOCKS, RESET_VOLUME, RESET_PITCH);
    }
}
