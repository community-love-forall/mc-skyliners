package dev.skyliners.floorwindow;

import com.mojang.serialization.MapCodec;
import dev.skyliners.block.Mount;
import dev.skyliners.block.Mounting;
import dev.skyliners.block.TurnedShapes;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FloorWindowPanelBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<FloorWindowPanelBlock> CODEC = simpleCodec(FloorWindowPanelBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final EnumProperty<Mount> MOUNT = Mount.property(Mount.WALL, Mount.FLOOR);
    private static final int REACH = 12;
    private static final int REACH_DOWN = 4;
    private static final int REACH_UP = 2;
    private static final int WINDOW_OUT = 5;
    private static final float CLICK_VOLUME = 0.5F;
    private static final float THUD_VOLUME = 0.8F;
    private static final float THUD_PITCH = 0.5F;
    private static final VoxelShape STANDING = Block.box(3.5, 0, 3.5, 12.5, 14, 12.5);
    private static final Map<Direction, VoxelShape> ON_A_WALL = TurnedShapes.of(Block.box(3, 3, 14.5, 13, 13, 16));

    public FloorWindowPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(POWERED, false)
            .setValue(MOUNT, Mount.FLOOR));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, POWERED, MOUNT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(MOUNT) == Mount.WALL ? ON_A_WALL.get(state.getValue(FACING)) : STANDING;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction toward = Mounting.support(context, MOUNT.getPossibleValues());
        if (toward == null) {
            return null;
        }
        Mount mount = Mount.against(toward);
        Direction facing = mount == Mount.WALL ? toward.getOpposite() : context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockPos middle = nearestWindow(level, pos);
        return defaultBlockState().setValue(MOUNT, mount).setValue(FACING, facing)
            .setValue(OPEN, middle != null && FloorWindowBlock.isOpen(level, middle)).setValue(POWERED, level.hasNeighborSignal(pos));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && !player.isSpectator()) {
            press(server, pos, state);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos from, boolean moved) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean powered = server.hasNeighborSignal(pos);
        if (powered == state.getValue(POWERED)) {
            return;
        }
        BlockState now = state.setValue(POWERED, powered);
        server.setBlock(pos, now, Block.UPDATE_CLIENTS);
        if (powered) {
            press(server, pos, now);
        }
    }

    private static void press(ServerLevel level, BlockPos pos, BlockState state) {
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, CLICK_VOLUME, 1.0F);
        BlockPos middle = nearestWindow(level, pos);
        if (middle == null) {
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, THUD_VOLUME, THUD_PITCH);
            return;
        }
        boolean open = !FloorWindowBlock.isOpen(level, middle);
        FloorWindowBlock.setOpen(level, middle, open);
        level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS);
        showFor(level, middle, open);
    }

    static void showFor(ServerLevel level, BlockPos middle, boolean open) {
        int across = REACH + WINDOW_OUT;
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-across, -REACH_UP, -across), middle.offset(across, REACH_DOWN, across))) {
            BlockState panel = level.isLoaded(at) ? level.getBlockState(at) : null;
            if (panel != null && panel.getBlock() instanceof FloorWindowPanelBlock && panel.getValue(OPEN) != open
                && middle.equals(nearestWindow(level, at))) {
                level.setBlock(at, panel.setValue(OPEN, open), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Nullable
    private static BlockPos nearestWindow(Level level, BlockPos pos) {
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-REACH, -REACH_DOWN, -REACH), pos.offset(REACH, REACH_UP, REACH))) {
            double distance = at.distSqr(pos);
            if (distance < nearestDistance && level.getBlockEntity(at) instanceof FloorWindowBlockEntity window) {
                nearest = window.middle();
                nearestDistance = distance;
            }
        }
        return nearest;
    }
}
