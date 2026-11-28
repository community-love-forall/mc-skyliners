package dev.skyliners.floorwindow;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Mount;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public class FloorWindowBlock extends BaseEntityBlock {
    private static final MapCodec<FloorWindowBlock> CODEC = simpleCodec(FloorWindowBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Mount> MOUNT = Mount.property(Mount.FLOOR, Mount.WALL, Mount.CEILING);
    public static final double RADIUS = WindowDisc.radius(WindowDisc.FULL);
    private static final List<BlockPos> FOOTPRINT = WindowDisc.blocks(BlockPos.ZERO, BlockPos.ZERO, WindowDisc.FULL, Direction.UP);
    private static final float IRIS_VOLUME = 0.8F;
    private static final float IRIS_PITCH = 0.7F;
    private static final float HATCH_PITCH = 0.6F;

    public FloorWindowBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false).setValue(FACING, Direction.NORTH).setValue(MOUNT, Mount.FLOOR));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, FACING, MOUNT);
    }

    public static Direction out(BlockState state) {
        return switch (state.getValue(MOUNT)) {
            case FLOOR -> Direction.UP;
            case CEILING -> Direction.DOWN;
            case WALL -> state.getValue(FACING);
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(OPEN) ? 0 : level.getMaxLightLevel();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(OPEN);
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FloorWindowBlockEntity(pos, state);
    }

    public static List<BlockPos> footprint() {
        return FOOTPRINT;
    }

    static List<FloorWindowBlockEntity> blocksOf(Level level, FloorWindowBlockEntity window) {
        BlockPos middle = window.middle();
        List<FloorWindowBlockEntity> found = new ArrayList<>();
        for (BlockPos at : window.disc()) {
            if (level.getBlockEntity(at) instanceof FloorWindowBlockEntity block && block.middle().equals(middle)) {
                found.add(block);
            }
        }
        return found;
    }

    static boolean isOpen(Level level, BlockPos middle) {
        BlockState state = level.getBlockState(middle);
        return state.getBlock() instanceof FloorWindowBlock && state.getValue(OPEN);
    }

    static void setOpen(ServerLevel level, BlockPos middle, boolean open) {
        if (!(level.getBlockEntity(middle) instanceof FloorWindowBlockEntity middleBlock)) {
            return;
        }
        for (FloorWindowBlockEntity window : blocksOf(level, middleBlock)) {
            BlockState state = window.getBlockState();
            if (state.getValue(OPEN) != open) {
                level.setBlock(window.getBlockPos(), state.setValue(OPEN, open), Block.UPDATE_CLIENTS);
            }
        }
        SoundEvent iris = open ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT;
        SoundEvent hatch = open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE;
        level.playSound(null, middle, iris, SoundSource.BLOCKS, IRIS_VOLUME, IRIS_PITCH);
        level.playSound(null, middle, hatch, SoundSource.BLOCKS, IRIS_VOLUME, HATCH_PITCH);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && !player.isSpectator()
            && level.getBlockEntity(pos) instanceof FloorWindowBlockEntity window) {
            BlockPos middle = window.middle();
            boolean open = !isOpen(server, middle);
            setOpen(server, middle, open);
            FloorWindowPanelBlock.showFor(server, middle, open);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof FloorWindowBlockEntity broken) {
            BlockPos middle = broken.middle();
            takeOut(server, broken, pos);
            if (!player.isCreative()) {
                popResource(server, middle.relative(out(state)), new ItemStack(SkylinersRegistry.FLOOR_WINDOW_ITEM.get()));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static void takeOut(ServerLevel level, FloorWindowBlockEntity broken, BlockPos breaking) {
        for (FloorWindowBlockEntity window : blocksOf(level, broken)) {
            BlockPos at = window.getBlockPos();
            BlockState floor = window.replaced();
            if (at.equals(breaking)) {
                putBackAfterBreak(level, at, floor);
            } else {
                level.setBlock(at, floor, Block.UPDATE_ALL);
            }
        }
    }

    private static void putBackAfterBreak(ServerLevel level, BlockPos at, BlockState floor) {
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> putBack(level, at, floor)));
    }

    private static void putBack(ServerLevel level, BlockPos at, BlockState floor) {
        if (level.getBlockState(at).isAir()) {
            level.setBlock(at, floor, Block.UPDATE_ALL);
        }
    }
}
