package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SelfDestructButtonBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<SelfDestructButtonBlock> CODEC = simpleCodec(SelfDestructButtonBlock::new);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final BooleanProperty ARMED = BooleanProperty.create("armed");
    public static final EnumProperty<Mount> MOUNT = Mount.property(Mount.WALL, Mount.FLOOR);
    private static final int DEPTH = 8;
    private static final int MARGIN = 2;
    private static final Map<Direction, VoxelShape> SHAPES = Map.of(
        Direction.NORTH, Block.box(MARGIN, MARGIN, 0, 16 - MARGIN, 16 - MARGIN, DEPTH),
        Direction.SOUTH, Block.box(MARGIN, MARGIN, 16 - DEPTH, 16 - MARGIN, 16 - MARGIN, 16),
        Direction.WEST, Block.box(0, MARGIN, MARGIN, DEPTH, 16 - MARGIN, 16 - MARGIN),
        Direction.EAST, Block.box(16 - DEPTH, MARGIN, MARGIN, 16, 16 - MARGIN, 16 - MARGIN)
    );
    private static final Map<Direction, VoxelShape> PEDESTAL = TurnedShapes.of(Shapes.or(
        Block.box(2.5, 0, 3, 13.5, 1.5, 13), Block.box(4, 1.5, 5, 12, 7.75, 11),
        Block.box(1.5, 7.5, 1, 14.5, 13.25, 5), Block.box(1.5, 5.5, 5, 14.5, 12.5, 10),
        Block.box(1.5, 4.25, 10, 14.5, 10.5, 14), Block.box(4.5, 11, 5, 11.5, 16, 9.5), Block.box(4.5, 9.5, 9.5, 11.5, 15, 13.5)
    ));
    private static final Vec3 WALL_FLARE = new Vec3(8, 8, 5);
    private static final Vec3 PEDESTAL_FLARE = new Vec3(8, 14.1, 9.9);

    public SelfDestructButtonBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(ARMED, false)
            .setValue(MOUNT, Mount.WALL));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, ARMED, MOUNT);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction toward = Mounting.support(context, MOUNT.getPossibleValues());
        if (toward == null) {
            return null;
        }
        Mount mount = Mount.against(toward);
        Direction facing = mount == Mount.WALL ? toward : context.getHorizontalDirection();
        return defaultBlockState().setValue(MOUNT, mount).setValue(FACING, facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(MOUNT) == Mount.FLOOR ? PEDESTAL : SHAPES).get(state.getValue(FACING));
    }

    public static Vec3 flare(BlockState state) {
        Vec3 at = state.getValue(MOUNT) == Mount.FLOOR ? PEDESTAL_FLARE : WALL_FLARE;
        Vec3 across = TurnedShapes.point(state.getValue(FACING), at.x, at.z);
        return new Vec3(across.x, at.y / 16, across.z);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof SelfDestructButtonBlockEntity button) {
            button.press(serverLevel, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SelfDestructButtonBlockEntity button) {
            button.taken();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SelfDestructButtonBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != SkylinersRegistry.SELF_DESTRUCT_BUTTON_ENTITY.get() ? null : SelfDestructButtonBlock::tick;
    }

    private static <T extends BlockEntity> void tick(Level level, BlockPos pos, BlockState state, T blockEntity) {
        if (blockEntity instanceof SelfDestructButtonBlockEntity button) {
            button.tick();
        }
    }
}
