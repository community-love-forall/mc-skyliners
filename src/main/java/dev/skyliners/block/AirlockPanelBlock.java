package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class AirlockPanelBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<AirlockPanelBlock> CODEC = simpleCodec(AirlockPanelBlock::new);
    public static final EnumProperty<Cycle> CYCLE = EnumProperty.create("cycle", Cycle.class);
    private static final int CYCLE_TICKS = 60;
    private static final int CLEAR_TICKS = 200;
    private static final int PUFFS = 14;
    private static final double PUFF_SPREAD = 0.3;
    private static final double PUFF_SPEED = 0.03;
    private static final double VENTS_UP = 0.15;
    private static final double PUFF_RISE = 0.05;
    private static final float SEAL_VOLUME = 0.6F;
    static final float BUSY_VOLUME = 0.4F;
    private static final int SEALED_GLOW = 4;
    private static final int CYCLING_GLOW = 7;
    private static final int CLEAR_GLOW = 9;
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Block.box(3, 0, 3, 13, 15, 12));

    public enum Cycle implements StringRepresentable {
        SEALED,
        CYCLING,
        CLEAR;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public AirlockPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CYCLE, Cycle.SEALED));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CYCLE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    public static int glow(BlockState state) {
        return switch (state.getValue(CYCLE)) {
            case SEALED -> SEALED_GLOW;
            case CYCLING -> CYCLING_GLOW;
            case CLEAR -> CLEAR_GLOW;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || player.isSpectator()) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        RocketStairsBlockEntity doors = RocketStairsBlockEntity.doorsBy(server, pos);
        if (doors != null) {
            doors.workDoors(server, pos);
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(CYCLE) != Cycle.SEALED) {
            server.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, BUSY_VOLUME, 1.0F);
            if (!server.getBlockTicks().hasScheduledTick(pos, this)) {
                server.scheduleTick(pos, this, 1);
            }
            return InteractionResult.SUCCESS;
        }
        server.setBlock(pos, state.setValue(CYCLE, Cycle.CYCLING), Block.UPDATE_ALL);
        cycleEffects(server, pos);
        server.scheduleTick(pos, this, CYCLE_TICKS);
        return InteractionResult.SUCCESS;
    }

    static void cycleEffects(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SkylinersRegistry.AIRLOCK_CYCLE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + VENTS_UP, pos.getZ() + 0.5, PUFFS, PUFF_SPREAD, PUFF_RISE,
            PUFF_SPREAD, PUFF_SPEED);
    }

    static void show(ServerLevel level, BlockPos pos, Cycle cycle) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof AirlockPanelBlock && state.getValue(CYCLE) != cycle) {
            level.setBlock(pos, state.setValue(CYCLE, cycle), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        switch (state.getValue(CYCLE)) {
            case CYCLING -> {
                level.setBlock(pos, state.setValue(CYCLE, Cycle.CLEAR), Block.UPDATE_ALL);
                level.playSound(null, pos, SkylinersRegistry.AIRLOCK_CLEAR.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                level.scheduleTick(pos, this, CLEAR_TICKS);
            }
            case CLEAR -> {
                level.setBlock(pos, state.setValue(CYCLE, Cycle.SEALED), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, SEAL_VOLUME, 1.0F);
            }
            case SEALED -> {
            }
        }
    }
}
