package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CockpitDoorBlock extends BaseEntityBlock {
    private static final MapCodec<CockpitDoorBlock> CODEC = simpleCodec(CockpitDoorBlock::new);
    public static final int COLUMNS = 3;
    public static final int PANEL_WIDTH = 2;
    public static final int MOST_ROWS = 4;
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Hinge> HINGE = EnumProperty.create("hinge", Hinge.class);
    public static final IntegerProperty COLUMN = IntegerProperty.create("column", 0, COLUMNS - 1);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, MOST_ROWS - 1);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty FRAMED = BooleanProperty.create("framed");
    public static final int THICKNESS = 3;
    private static final int OPEN_FACE = 1;
    private static final int FRAME = 8;
    private static final Map<Direction, PartShapes[]> SHAPES = shapes();

    private record PartShapes(VoxelShape shut, VoxelShape open, VoxelShape clear) {
    }

    public enum Hinge implements StringRepresentable {
        LEFT("left"),
        RIGHT("right");

        private final String name;

        Hinge(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        Hinge mirrored() {
            return this == LEFT ? RIGHT : LEFT;
        }
    }

    public CockpitDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH).setValue(HINGE, Hinge.LEFT).setValue(COLUMN, 0).setValue(ROW, 0).setValue(OPEN, false)
            .setValue(FRAMED, false));
    }

    private static Map<Direction, PartShapes[]> shapes() {
        Map<Direction, PartShapes[]> shapes = new EnumMap<>(Direction.class);
        for (Direction out : Direction.Plane.HORIZONTAL) {
            shapes.put(out, new PartShapes[]{
                partShapes(out, 0, 16, Shapes.empty()),
                partShapes(out, FRAME, 16, box(out, 0, 0, FRAME, 16)),
                partShapes(out, 0, 16 - FRAME, box(out, 16 - FRAME, 0, 16, 16))
            });
        }
        return shapes;
    }

    private static PartShapes partShapes(Direction out, int x0, int x1, VoxelShape frame) {
        return new PartShapes(
            Shapes.or(frame, box(out, x0, 16 - THICKNESS, x1, 16)),
            Shapes.or(frame, box(out, x0, 16 - OPEN_FACE, x1, 16)),
            frame);
    }

    private static VoxelShape box(Direction out, int x0, int z0, int x1, int z1) {
        Direction right = out.getCounterClockWise();
        int ax = 8 + (x0 - 8) * right.getStepX() + (z0 - 8) * out.getStepX();
        int az = 8 + (x0 - 8) * right.getStepZ() + (z0 - 8) * out.getStepZ();
        int bx = 8 + (x1 - 8) * right.getStepX() + (z1 - 8) * out.getStepX();
        int bz = 8 + (x1 - 8) * right.getStepZ() + (z1 - 8) * out.getStepZ();
        return Block.box(Math.min(ax, bx), 0, Math.min(az, bz), Math.max(ax, bx), 16, Math.max(az, bz));
    }

    private static PartShapes partShapes(BlockState state) {
        int column = state.getValue(COLUMN);
        int kind = 0;
        if (state.getValue(FRAMED) && column == 0) {
            kind = 1;
        } else if (state.getValue(FRAMED) && column == COLUMNS - 1) {
            kind = 2;
        }
        return SHAPES.get(state.getValue(FACING))[kind];
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HINGE, COLUMN, ROW, OPEN, FRAMED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        PartShapes shapes = partShapes(state);
        return state.getValue(OPEN) ? shapes.open() : shapes.shut();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        PartShapes shapes = partShapes(state);
        return state.getValue(OPEN) ? shapes.clear() : shapes.shut();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && state.getValue(OPEN);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        CockpitDoorBlockEntity door = CockpitDoorBlockEntity.of(level, pos);
        if (door == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            press(door, state, player, hit);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void press(CockpitDoorBlockEntity door, BlockState state, Player player, BlockHitResult hit) {
        boolean inside = fromFlightDeck(state, hit);
        if (inside && player.isShiftKeyDown()) {
            door.toggleLock(player);
        } else if (door.locked() && !inside && !door.opening()) {
            door.rattle(player);
        } else {
            door.use();
        }
    }

    private static boolean fromFlightDeck(BlockState state, BlockHitResult hit) {
        return hit.getDirection() == state.getValue(FACING).getOpposite();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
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
            .setValue(COLUMN, columns(state) - 1 - state.getValue(COLUMN))
            .setValue(HINGE, state.getValue(HINGE).mirrored());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isController(state) ? new CockpitDoorBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, SkylinersRegistry.COCKPIT_DOOR_ENTITY.get(),
            level.isClientSide ? CockpitDoorBlockEntity::clientTick : CockpitDoorBlockEntity::serverTick);
    }

    public static boolean isDoor(BlockState state) {
        return state.getBlock() instanceof CockpitDoorBlock;
    }

    public static boolean isController(BlockState state) {
        return isDoor(state) && state.getValue(COLUMN) == 0 && state.getValue(ROW) == 0;
    }

    public static int columns(BlockState state) {
        return state.getValue(FRAMED) ? COLUMNS : PANEL_WIDTH;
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
            for (int column = 0; column < columns(bottom); column++) {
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
            && state.getValue(FRAMED) == bottom.getValue(FRAMED) && state.getValue(COLUMN) == column && state.getValue(ROW) == row;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SkylinersRegistry.AIRLINER_DOOR_ITEM.get());
    }
}
