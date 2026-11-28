package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.List;
import net.minecraft.SharedConstants;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class IrrigationValveBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<IrrigationValveBlock> CODEC = simpleCodec(IrrigationValveBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final int SPRAY = 8 * SharedConstants.TICKS_PER_SECOND;
    private static final int REACH = 24;
    private static final int ROWS = 2;
    private static final int MOST = 64;
    private static final int HEARD = 4;
    private static final float VALVE_VOLUME = 0.9F;
    private static final float SPRAY_VOLUME = 0.7F;
    private static final float PITCH_STRAY = 0.08F;
    private static final float SHUT_PITCH = 0.85F;
    private static final float KNOCK_VOLUME = 0.5F;
    private static final float KNOCK_PITCH = 0.7F;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 14, 14);

    public IrrigationValveBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(OPEN) && server.getBlockTicks().hasScheduledTick(pos, this)) {
            server.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, KNOCK_VOLUME, KNOCK_PITCH);
        } else {
            open(server, pos, state);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(OPEN);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        LostTicks.rearm(level, pos, this, 1);
    }

    private void open(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(OPEN, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, SPRAY);
        level.playSound(null, pos, SkylinersRegistry.IRRIGATION_VALVE_SOUND.get(), SoundSource.BLOCKS, VALVE_VOLUME, 1);
        List<SprinklerBlockEntity> heads = SprinklerBlockEntity.near(level, pos, REACH, ROWS);
        int count = Math.min(heads.size(), MOST);
        int heardEvery = Math.max(1, (count + HEARD - 1) / HEARD);
        long until = level.getGameTime() + SPRAY;
        for (int i = 0; i < count; i++) {
            SprinklerBlockEntity head = heads.get(i);
            head.spray(level, until);
            if (i % heardEvery == 0) {
                level.playSound(null, head.getBlockPos(), SkylinersRegistry.SPRINKLER_SPRAY.get(), SoundSource.BLOCKS, SPRAY_VOLUME, stray(level.getRandom()));
            }
        }
    }

    private static float stray(RandomSource random) {
        return 1 + PITCH_STRAY * (2 * random.nextFloat() - 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN)) {
            level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SkylinersRegistry.IRRIGATION_VALVE_SOUND.get(), SoundSource.BLOCKS, VALVE_VOLUME, SHUT_PITCH);
        }
    }
}
