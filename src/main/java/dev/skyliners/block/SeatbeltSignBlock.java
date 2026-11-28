package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SeatbeltSignBlock extends Block implements Relays.Driven {
    private static final MapCodec<SeatbeltSignBlock> CODEC = simpleCodec(SeatbeltSignBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty PLATED = BooleanProperty.create("plated");
    public static final BooleanProperty PLAQUE = BooleanProperty.create("plaque");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final Map<Direction, VoxelShape> PLAQUE_SHAPES = TurnedShapes.of(box(1, 1, 14, 15, 15, 16));

    public SeatbeltSignBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(FACING, Direction.NORTH).setValue(PLATED, false)
            .setValue(PLAQUE, false).setValue(POWERED, false));
    }

    public static BlockState facingInto(BlockState sign, Direction cabin) {
        return sign.setValue(PLATED, true).setValue(FACING, cabin);
    }

    public static BlockState plaque(BlockState sign, Direction cabin) {
        return sign.setValue(PLAQUE, true).setValue(FACING, cabin);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, FACING, PLATED, PLAQUE, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return facingInto(defaultBlockState(), context.getHorizontalDirection().getOpposite())
            .setValue(LIT, context.getLevel().hasNeighborSignal(context.getClickedPos()));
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
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        set(level, pos, state, state.setValue(LIT, state.getValue(POWERED) || level.hasNeighborSignal(pos)));
    }

    @Override
    public void drive(Level level, BlockPos pos, BlockState state, int signal) {
        if (level instanceof ServerLevel) {
            set(level, pos, state, state.setValue(POWERED, signal > 0).setValue(LIT, signal > 0 || level.hasNeighborSignal(pos)));
        }
    }

    private static void set(Level level, BlockPos pos, BlockState before, BlockState after) {
        if (after == before) {
            return;
        }
        level.setBlock(pos, after, Block.UPDATE_CLIENTS);
        if (after.getValue(LIT) && !before.getValue(LIT)) {
            level.playSound(null, pos, SkylinersRegistry.SEATBELT_DING.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PLAQUE) ? PLAQUE_SHAPES.get(state.getValue(FACING)) : Shapes.block();
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(PLAQUE) ? 0 : level.getMaxLightLevel();
    }
}
