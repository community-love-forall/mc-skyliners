package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TillerBlock extends HorizontalDirectionalBlock implements EntityBlock, LinkedControlBlockEntity.Driver {
    private static final MapCodec<TillerBlock> CODEC = simpleCodec(TillerBlock::new);
    public static final IntegerProperty STEER = IntegerProperty.create("steer", 0, 4);
    public static final String LEFT = "left";
    public static final String RIGHT = "right";
    public static final int CENTRE = 2;
    private static final int SIGNAL_PER_NOTCH = 7;
    private static final float CLICK_VOLUME = 0.4F;
    private static final float CLICK_PITCH = 0.9F;
    private static final float CLUNK_VOLUME = 0.5F;
    private static final float CLUNK_PITCH = 0.8F;
    private static final float THUD_VOLUME = 0.6F;
    private static final float THUD_PITCH = 0.6F;
    private static final VoxelShape SHAPE = ConsoleModule.with(3, 4.5);

    public TillerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STEER, CENTRE));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STEER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public int signal(BlockState state, String group) {
        int steer = state.getValue(STEER) - CENTRE;
        return group.equals(RIGHT) ? Math.max(0, steer) * SIGNAL_PER_NOTCH : Math.max(0, -steer) * SIGNAL_PER_NOTCH;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Direction right = state.getValue(FACING).getClockWise();
        Vec3 touch = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        if (!level.isClientSide) {
            steer(level, pos, player, touch.x * right.getStepX() + touch.z * right.getStepZ() > 0);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void steer(Level level, BlockPos pos, Player player, boolean toRight) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TillerBlock) {
            steerTo(level, pos, player, Math.clamp(state.getValue(STEER) + (toRight ? 1 : -1), 0, 4));
        }
    }

    public static void steerTo(Level level, BlockPos pos, Player player, int steer) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TillerBlock) || steer < 0 || steer > 4) {
            return;
        }
        if (steer == state.getValue(STEER)) {
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, THUD_VOLUME, THUD_PITCH);
            return;
        }
        level.setBlock(pos, state.setValue(STEER, steer), Block.UPDATE_ALL);
        if (steer == CENTRE) {
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, CLUNK_VOLUME, CLUNK_PITCH);
        } else {
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, CLICK_VOLUME, CLICK_PITCH);
        }
        if (level.getBlockEntity(pos) instanceof Control control) {
            control.resync();
        }
        String way = steer == CENTRE ? "centre" : steer < CENTRE ? "left" : "right";
        player.displayClientMessage(Component.translatable("message.skyliners.tiller." + way), true);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LinkedControlBlockEntity(pos, state);
    }
}
