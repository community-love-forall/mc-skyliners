package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PlugDoorBlock extends BaseEntityBlock {
    private static final MapCodec<PlugDoorBlock> CODEC = simpleCodec(PlugDoorBlock::new);
    public static final int COLUMNS = 2;
    public static final int MOST_ROWS = 3;
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Hinge> HINGE = EnumProperty.create("hinge", Hinge.class);
    public static final IntegerProperty COLUMN = IntegerProperty.create("column", 0, COLUMNS - 1);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, MOST_ROWS - 1);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final int THICKNESS = 4;
    public static final int LINING = 7;
    public static final int DEPTH = THICKNESS + LINING;
    private static final int OPEN_FACE = 1;
    private static final Map<Direction, VoxelShape> SHUT = shapes(DEPTH);
    private static final Map<Direction, VoxelShape> CLEAR = shapes(OPEN_FACE);

    public enum Hinge implements StringRepresentable {
        LEFT("left"),
        RIGHT("right"),
        TOP("top");

        private final String name;

        Hinge(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        Hinge mirrored() {
            return this == LEFT ? RIGHT : this == RIGHT ? LEFT : TOP;
        }
    }

    public PlugDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH).setValue(HINGE, Hinge.LEFT).setValue(COLUMN, 0).setValue(ROW, 0).setValue(OPEN, false));
    }

    private static Map<Direction, VoxelShape> shapes(int thick) {
        return Map.of(
            Direction.NORTH, Block.box(0, 0, 0, 16, 16, thick),
            Direction.SOUTH, Block.box(0, 0, 16 - thick, 16, 16, 16),
            Direction.WEST, Block.box(0, 0, 0, thick, 16, 16),
            Direction.EAST, Block.box(16 - thick, 0, 0, 16, 16, 16)
        );
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HINGE, COLUMN, ROW, OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(OPEN) ? CLEAR : SHUT).get(state.getValue(FACING));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return !state.getValue(OPEN);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(OPEN) ? Shapes.empty() : SHUT.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : SHUT.get(state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && state.getValue(OPEN);
    }

    @Override
    @Nullable
    public PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return state.getValue(OPEN) ? null : PathType.DOOR_WOOD_CLOSED;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        PlugDoorBlockEntity door = PlugDoorBlockEntity.of(level, pos);
        if (door == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            door.use();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        PlugDoorBlockEntity door = level.isClientSide ? null : PlugDoorBlockEntity.of(level, pos);
        if (door != null) {
            door.signal();
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        PlugDoorBlockEntity door = PlugDoorBlockEntity.of(level, pos);
        if (door != null) {
            door.unpark();
        }
        if (!level.isClientSide) {
            for (BlockPos part : parts(level, controller(state, pos))) {
                if (!part.equals(pos)) {
                    level.setBlock(part, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)))
            .setValue(COLUMN, COLUMNS - 1 - state.getValue(COLUMN))
            .setValue(HINGE, state.getValue(HINGE).mirrored());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isController(state) ? new PlugDoorBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, SkylinersRegistry.PLUG_DOOR_ENTITY.get(),
            level.isClientSide ? PlugDoorBlockEntity::clientTick : PlugDoorBlockEntity::serverTick);
    }

    public static boolean isDoor(BlockState state) {
        return state.getBlock() instanceof PlugDoorBlock;
    }

    public static boolean isController(BlockState state) {
        return isDoor(state) && state.getValue(COLUMN) == 0 && state.getValue(ROW) == 0;
    }

    public static boolean isSill(BlockState state) {
        return isDoor(state) && state.getValue(ROW) == 0;
    }

    public static Direction right(BlockState state) {
        return state.getValue(FACING).getCounterClockWise();
    }

    public static BlockPos controller(BlockState part, BlockPos pos) {
        return pos.relative(right(part), -part.getValue(COLUMN)).below(part.getValue(ROW));
    }

    public static int rows(BlockGetter level, BlockPos controller) {
        BlockState bottom = level.getBlockState(controller);
        int rows = 0;
        while (rows < MOST_ROWS && isPart(level.getBlockState(controller.above(rows)), bottom, 0, rows)) {
            rows++;
        }
        return rows;
    }

    public static List<BlockPos> parts(BlockGetter level, BlockPos controller) {
        BlockState bottom = level.getBlockState(controller);
        List<BlockPos> parts = new ArrayList<>();
        if (!isController(bottom)) {
            return parts;
        }
        Direction right = right(bottom);
        for (int row = 0; row < MOST_ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                BlockPos at = controller.relative(right, column).above(row);
                if (isPart(level.getBlockState(at), bottom, column, row)) {
                    parts.add(at);
                }
            }
        }
        return parts;
    }

    private static boolean isPart(BlockState state, BlockState bottom, int column, int row) {
        return isDoor(state) && state.getValue(FACING) == bottom.getValue(FACING) && state.getValue(HINGE) == bottom.getValue(HINGE)
            && state.getValue(COLUMN) == column && state.getValue(ROW) == row;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SkylinersRegistry.AIRLINER_DOOR_ITEM.get());
    }
}
