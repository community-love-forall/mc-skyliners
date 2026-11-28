package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.compat.SableFlight;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RampDeckBlock extends Block {
    private static final MapCodec<RampDeckBlock> CODEC = simpleCodec(RampDeckBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Half> HALF = EnumProperty.create("half", Half.class);
    private static final int PANEL_REACH = 24;
    static final int FULL = 16;
    private static final int HALF_FALL = FULL / 2;
    private static final int STEPS = 4;
    private static final int STEP_RUN = FULL / STEPS;
    private static final Map<Half, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(Half.class);

    static {
        for (Half half : Half.values()) {
            SHAPES.put(half, TurnedShapes.of(slope(half)));
        }
    }

    public enum Half implements StringRepresentable {
        UPPER, LOWER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public RampDeckBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.UPPER));
    }

    public static BlockState deck(BlockState base, Direction up, Half half) {
        return base.setValue(FACING, up).setValue(HALF, half);
    }

    private static VoxelShape slope(Half half) {
        return slope(half == Half.UPPER ? FULL : HALF_FALL, HALF_FALL);
    }

    static boolean dipsOut(int top, int drop) {
        return top - drop * (STEPS - 0.5) / STEPS <= 0;
    }

    static VoxelShape slope(int top, int drop) {
        VoxelShape shape = Shapes.empty();
        for (int step = 0; step < STEPS; step++) {
            double height = Math.min(FULL, top - (double) drop * (step + 0.5) / STEPS);
            if (height > 0) {
                shape = Shapes.or(shape, box(0, 0, step * STEP_RUN, FULL, height, (step + 1) * STEP_RUN));
            }
        }
        return shape;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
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
        return SHAPES.get(state.getValue(HALF)).get(state.getValue(FACING));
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
        takeAwayIfLeftover(level, pos);
    }

    static void takeAwayIfLeftover(ServerLevel level, BlockPos pos) {
        if (!BlockPos.containing(SableFlight.toWorld(level, Vec3.atCenterOf(pos))).equals(pos) || !aroundLoaded(level, pos)) {
            return;
        }
        if (!RampPanelBlockEntity.anyHolds(level, pos)) {
            level.removeBlock(pos, false);
        }
    }

    private static boolean aroundLoaded(ServerLevel level, BlockPos pos) {
        for (int corner = 0; corner < 4; corner++) {
            int x = (corner & 1) == 0 ? -PANEL_REACH : PANEL_REACH;
            int z = (corner & 2) == 0 ? -PANEL_REACH : PANEL_REACH;
            if (!level.isLoaded(pos.offset(x, 0, z))) {
                return false;
            }
        }
        return true;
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
