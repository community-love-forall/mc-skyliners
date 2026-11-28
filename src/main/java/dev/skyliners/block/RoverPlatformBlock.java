package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.rover.RoverRoute;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RoverPlatformBlock extends Block {
    private static final MapCodec<RoverPlatformBlock> CODEC = simpleCodec(RoverPlatformBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty TIP = BooleanProperty.create("tip");
    private static final int ROWS = (int) Math.round(RoverRoute.PLATFORM);
    private static final int CELLS = ROWS * RoverHatchBlock.COLUMNS;
    private static final VoxelShape WHOLE = box(0, 0, 0, 16, RoverHatchBlock.DECK, 16);
    private static final Map<Direction, VoxelShape> TIP_PLATE = Map.of(
        Direction.NORTH, box(0, 0, 8, 16, RoverHatchBlock.DECK, 16),
        Direction.SOUTH, box(0, 0, 0, 16, RoverHatchBlock.DECK, 8),
        Direction.EAST, box(0, 0, 0, 8, RoverHatchBlock.DECK, 16),
        Direction.WEST, box(8, 0, 0, 16, RoverHatchBlock.DECK, 16)
    );

    public RoverPlatformBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TIP, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TIP);
    }

    private static BlockPos cell(BlockPos bay, Direction out, int cell) {
        int row = 1 + cell / RoverHatchBlock.COLUMNS;
        int column = cell % RoverHatchBlock.COLUMNS;
        return bay.relative(out, row).relative(out.getClockWise(), RoverHatchBlock.COLUMNS / 2 - column);
    }

    static void lay(ServerLevel level, BlockPos bay, Direction out) {
        BlockState plate = SkylinersRegistry.ROVER_PLATFORM.get().defaultBlockState().setValue(FACING, out);
        for (int cell = 0; cell < CELLS; cell++) {
            BlockPos at = cell(bay, out, cell);
            BlockState there = level.getBlockState(at);
            if (!(there.getBlock() instanceof RoverPlatformBlock) && (there.isAir() || there.canBeReplaced())) {
                level.setBlock(at, plate.setValue(TIP, cell >= CELLS - RoverHatchBlock.COLUMNS), Block.UPDATE_ALL);
            }
        }
    }

    static void takeUp(ServerLevel level, BlockPos bay, Direction out) {
        for (int cell = 0; cell < CELLS; cell++) {
            BlockPos at = cell(bay, out, cell);
            takeUp(level, at);
            BlockPos world = BlockPos.containing(SableFlight.toWorld(level, Vec3.atCenterOf(at)));
            if (!world.equals(at) && level.isLoaded(world)) {
                takeUp(level, world);
            }
        }
    }

    private static void takeUp(ServerLevel level, BlockPos at) {
        if (level.getBlockState(at).getBlock() instanceof RoverPlatformBlock) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    static boolean holds(BlockPos bay, Direction out, BlockPos pos) {
        for (int cell = 0; cell < CELLS; cell++) {
            if (cell(bay, out, cell).equals(pos)) {
                return true;
            }
        }
        return false;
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
        return state.getValue(TIP) ? TIP_PLATE.get(state.getValue(FACING)) : WHOLE;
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
        int reach = ROWS + 1;
        for (int corner = 0; corner < 4; corner++) {
            if (!level.isLoaded(pos.offset((corner & 1) == 0 ? -reach : reach, 0, (corner & 2) == 0 ? -reach : reach))) {
                return;
            }
        }
        for (RoverBayBlockEntity bay : RoverBayBlockEntity.LOADED.in(level)) {
            if (bay.holdsPlatform(pos)) {
                return;
            }
        }
        level.removeBlock(pos, false);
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
