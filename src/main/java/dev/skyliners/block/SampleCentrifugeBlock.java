package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SampleCentrifugeBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<SampleCentrifugeBlock> CODEC = simpleCodec(SampleCentrifugeBlock::new);
    public static final BooleanProperty SPINNING = BooleanProperty.create("spinning");
    private static final int SPIN_TICKS = 80;
    public static final int SPIN_GLOW = 3;
    private static final float BEEP_VOLUME = 0.5F;
    private static final float BEEP_PITCH = 1.6F;
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Block.box(2, 0, 2, 14, 7.5, 14));

    public SampleCentrifugeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SPINNING, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SPINNING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(SPINNING)) {
            server.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, BEEP_VOLUME, BEEP_PITCH);
            LostTicks.rearm(server, pos, this, 1);
            return InteractionResult.CONSUME;
        }
        server.setBlock(pos, state.setValue(SPINNING, true), Block.UPDATE_ALL);
        server.playSound(null, pos, SkylinersRegistry.CENTRIFUGE_SPIN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        server.scheduleTick(pos, this, SPIN_TICKS);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SPINNING)) {
            level.setBlock(pos, state.setValue(SPINNING, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SkylinersRegistry.CENTRIFUGE_DING.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
